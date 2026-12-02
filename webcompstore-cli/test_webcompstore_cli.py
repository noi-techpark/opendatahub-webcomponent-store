# SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
#
# SPDX-License-Identifier: AGPL-3.0-or-later

"""Runs the cli as a subprocess against a local recording server.

A stand-in `keycloak` module is put on the PYTHONPATH, so no identity provider
and no python-keycloak installation is needed.
"""

import json
import os
import subprocess
import sys
import tempfile
import threading
import time
import unittest
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

CLI = Path(__file__).parent / "webcompstore-cli.py"

FAKE_KEYCLOAK = """
class KeycloakOpenID:
    def __init__(self, **kwargs):
        pass

    def token(self, *args):
        return {"access_token": "test-token"}
"""

SHA = "abcdef1234567890abcdef1234567890abcdef12"

MANIFEST = {
    "title": "Hidden widget",
    "shortName": "hidden-widget",
    "description": "d",
    "descriptionAbstract": "a",
    "license": "AGPL-3.0-or-later",
    "repositoryUrl": "https://github.com/example/hidden-widget.git",
    "copyrightHolders": [],
    "authors": [],
    "image": "wcs-logo.png",
    "searchTags": [],
    "dist": {"basePath": "dist", "files": ["widget.js"]},
    "configuration": {"tagName": "hidden-widget", "options": []},
}


class RecordingServer:
    def __init__(self, admin_list, public_list, admin_status, version_status=200, delay_seconds=0):
        self.requests = []
        self.delay_seconds = delay_seconds
        self.admin_list = admin_list
        self.public_list = public_list
        self.admin_status = admin_status
        self.version_status = version_status
        outer = self

        class Handler(BaseHTTPRequestHandler):
            def _handle(self):
                length = int(self.headers.get("Content-Length") or 0)
                raw = self.rfile.read(length) if length else b""
                body = json.loads(raw) if raw else None
                outer.requests.append((self.command, self.path, self.headers.get("Authorization"), body))
                if outer.delay_seconds:
                    time.sleep(outer.delay_seconds)

                status = 200
                if self.command == "GET" and self.path.startswith("/admin/webcomponent"):
                    status = outer.admin_status
                    payload = {"content": outer.admin_list}
                elif self.command == "GET":
                    payload = {"content": outer.public_list}
                elif self.command == "POST" and self.path == "/admin/webcomponent":
                    payload = {"uuid": "new-uuid"}
                elif self.command in ("POST", "PUT") and outer.is_version_path(self.command, self.path):
                    status = outer.version_status
                    payload = {"message": "version is already published"} if status == 409 else {}
                else:
                    payload = {}

                data = json.dumps(payload).encode()
                self.send_response(status)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)

            do_GET = do_POST = do_PUT = do_PATCH = do_DELETE = _handle

            def log_message(self, *args):
                pass

        self.httpd = HTTPServer(("127.0.0.1", 0), Handler)
        self.url = "http://127.0.0.1:%d/" % self.httpd.server_address[1]
        threading.Thread(target=self.httpd.serve_forever, daemon=True).start()

    @staticmethod
    def is_version_path(method, path):
        segments = path.strip("/").split("/")
        return segments[:2] == ["admin", "webcomponent"] and len(segments) == (3 if method == "POST" else 4)

    def close(self):
        self.httpd.shutdown()
        self.httpd.server_close()

    def calls(self, method):
        return [r for r in self.requests if r[0] == method]


class CliTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.stubs = Path(self.tmp.name) / "stubs"
        self.stubs.mkdir()
        (self.stubs / "keycloak.py").write_text(FAKE_KEYCLOAK)
        self.workdir = Path(self.tmp.name) / "wc"
        (self.workdir / "dist").mkdir(parents=True)
        (self.workdir / "dist" / "widget.js").write_text("console.log(1)")
        (self.workdir / "wcs-logo.png").write_bytes(b"\x89PNG")

    def serve(self, admin_list=None, public_list=None, admin_status=200, version_status=200, delay_seconds=0):
        server = RecordingServer(admin_list or [], public_list or [], admin_status, version_status, delay_seconds)
        self.addCleanup(server.close)
        return server

    def run_cli(self, server, *args, manifest=None, env_extra=None):
        if manifest is not None:
            (self.workdir / "wcs-manifest.json").write_text(json.dumps(manifest))
        env = dict(os.environ)
        env.update({
            "PYTHONPATH": str(self.stubs),
            "API_URL_TEST": server.url,
            "WC_PATH": str(self.workdir),
        })
        env.update(env_extra or {})
        env.pop("PRODUCTION", None)
        return subprocess.run([sys.executable, str(CLI), *args], env=env, capture_output=True, text=True, timeout=60)

    def test_hide_patches_hidden_true(self):
        server = self.serve()

        result = self.run_cli(server, "--hide", "my-widget")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(server.requests, [
            ("PATCH", "/admin/webcomponent/my-widget/hidden", "Bearer test-token", {"hidden": True}),
        ])

    def test_unhide_patches_hidden_false(self):
        server = self.serve()

        result = self.run_cli(server, "--unhide", "my-widget")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(server.requests, [
            ("PATCH", "/admin/webcomponent/my-widget/hidden", "Bearer test-token", {"hidden": False}),
        ])

    def test_integrity_asks_the_store_to_backfill_the_hashes(self):
        server = self.serve()

        result = self.run_cli(server, "--integrity")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(server.requests, [
            ("PATCH", "/admin/webcomponent/recalculate-integrity", "Bearer test-token", None),
        ])

    def test_integrity_gives_up_after_its_timeout_with_a_message(self):
        server = self.serve(delay_seconds=3)

        result = self.run_cli(server, "--integrity", env_extra={"WCS_INTEGRITY_TIMEOUT": "0.5"})

        self.assertEqual(result.returncode, 11, result.stdout + result.stderr)
        self.assertIn("no answer within 0.5 seconds", result.stdout)

    def test_push_sends_no_integrity_the_store_computes_it(self):
        server = self.serve()

        result = self.run_cli(server, "--push", SHA, manifest=MANIFEST)

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        version = [r for r in server.calls("POST") if r[1] != "/admin/webcomponent"][0]
        self.assertNotIn("integrity", version[3]["dist"])
        self.assertNotIn("integrity", json.dumps(version[3]["distFiles"]))

    def test_hide_and_unhide_are_mutually_exclusive(self):
        server = self.serve()

        result = self.run_cli(server, "--hide", "a", "--unhide", "b")

        self.assertEqual(result.returncode, 2)
        self.assertEqual(server.requests, [])

    def test_push_sends_hidden_from_manifest_when_creating(self):
        server = self.serve()

        result = self.run_cli(server, "--push", SHA, manifest={**MANIFEST, "hidden": True})

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        created = server.calls("POST")[0]
        self.assertEqual(created[1], "/admin/webcomponent")
        self.assertIs(created[3]["hidden"], True)

    def test_push_without_hidden_in_manifest_leaves_the_default_to_the_api(self):
        server = self.serve()

        result = self.run_cli(server, "--push", SHA, manifest=MANIFEST)

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertNotIn("hidden", server.calls("POST")[0][3])

    def test_push_finds_hidden_webcomponent_instead_of_registering_a_duplicate(self):
        existing = {"uuid": "existing-uuid", "repositoryUrl": MANIFEST["repositoryUrl"], "hidden": True}
        server = self.serve(admin_list=[existing])

        result = self.run_cli(server, "--push", SHA, manifest={**MANIFEST, "hidden": True})

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(server.calls("POST"), [])
        updated = [r[1] for r in server.calls("PUT")]
        self.assertIn("/admin/webcomponent/existing-uuid", updated)
        self.assertIn("/admin/webcomponent/existing-uuid/abcdef12", updated)
        lookups = server.calls("GET")
        self.assertTrue(lookups[0][1].startswith("/webcomponent?"))
        self.assertTrue(lookups[1][1].startswith("/admin/webcomponent?"))
        self.assertEqual(lookups[1][2], "Bearer test-token")

    def test_push_finds_a_listed_webcomponent_without_asking_the_admin_list(self):
        existing = {"uuid": "existing-uuid", "repositoryUrl": MANIFEST["repositoryUrl"]}
        server = self.serve(public_list=[existing], admin_status=500)

        result = self.run_cli(server, "--push", SHA, manifest=MANIFEST)

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual([r[1] for r in server.calls("GET")], ["/webcomponent?pageSize=1000000"])
        self.assertIn("/admin/webcomponent/existing-uuid", [r[1] for r in server.calls("PUT")])

    def test_push_looks_up_the_repository_in_the_admin_list_instead_of_listing_everything(self):
        server = self.serve()

        self.run_cli(server, "--push", SHA, manifest=MANIFEST)

        admin = [r for r in server.calls("GET") if r[1].startswith("/admin/webcomponent?")][0]
        query = parse_qs(urlparse(admin[1]).query)
        self.assertEqual(query["searchTerm"], [MANIFEST["repositoryUrl"]])
        self.assertLessEqual(int(query["pageSize"][0]), 1000)

    def test_push_registers_a_new_webcomponent_on_a_backend_without_admin_list(self):
        for status in (400, 404, 405):
            with self.subTest(status=status):
                server = self.serve(admin_status=status)

                result = self.run_cli(server, "--push", SHA, manifest=MANIFEST)

                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertEqual(server.calls("POST")[0][1], "/admin/webcomponent")

    def test_push_stops_with_a_message_when_the_admin_list_is_refused(self):
        for status in (401, 403, 500):
            with self.subTest(status=status):
                server = self.serve(admin_status=status)

                result = self.run_cli(server, "--push", SHA, manifest=MANIFEST)

                self.assertEqual(result.returncode, 8)
                self.assertNotIn("Traceback", result.stderr)
                self.assertIn("Could not list webcomponents", result.stdout)
                self.assertIn(str(status), result.stdout)
                self.assertEqual(server.calls("POST") + server.calls("PUT"), [])

    def test_push_keeps_a_release_version_and_shortens_a_git_sha(self):
        for pushed, expected in (
            ("1.4.0", "1.4.0"),
            ("2025.11.1", "2025.11.1"),
            ("20251125", "20251125"),
            ("202511251230", "202511251230"),
            ("abcdef123456", "abcdef123456"),
            (SHA, "abcdef12"),
            ("a" * 64, "aaaaaaaa"),
            ("A" * 32, "A" * 32),
        ):
            with self.subTest(pushed=pushed):
                server = self.serve()

                result = self.run_cli(server, "--push", pushed, manifest=MANIFEST)

                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertEqual(server.calls("POST")[1][1], "/admin/webcomponent/new-uuid")
                self.assertEqual(server.calls("POST")[1][3]["versionTag"], expected)

    def test_push_prints_the_dist_path_the_console_pins(self):
        server = self.serve()

        result = self.run_cli(server, "--push", "1.4.0", manifest=MANIFEST)

        self.assertIn("dist path: /dist/new-uuid/1.4.0/widget.js", result.stdout)

    def test_push_refuses_a_version_tag_that_cannot_be_a_url_segment(self):
        for tag in ("../x", "a/b", "latest", "LATEST", ".x", "a b", "a" * 33, "1" * 41 + "z"):
            with self.subTest(tag=tag):
                server = self.serve()

                result = self.run_cli(server, "--push", tag, manifest=MANIFEST)

                self.assertEqual(result.returncode, 9)
                self.assertEqual(server.requests, [])

    def test_push_explains_a_version_that_is_already_published(self):
        existing = {"uuid": "existing-uuid", "repositoryUrl": MANIFEST["repositoryUrl"]}
        server = self.serve(admin_list=[existing], version_status=409)

        result = self.run_cli(server, "--push", "1.4.0", manifest=MANIFEST)

        self.assertEqual(result.returncode, 3)
        self.assertIn("immutable", result.stdout)
        self.assertIn("push a new version tag", result.stdout)

    def test_first_push_explains_a_version_that_is_already_published(self):
        server = self.serve(version_status=409)

        result = self.run_cli(server, "--push", "1.4.0", manifest=MANIFEST)

        self.assertEqual(result.returncode, 2)
        self.assertIn("immutable", result.stdout)


if __name__ == "__main__":
    unittest.main()
