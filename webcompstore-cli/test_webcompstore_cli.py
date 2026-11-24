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
    def __init__(self, admin_list, public_list, admin_status):
        self.requests = []
        self.admin_list = admin_list
        self.public_list = public_list
        self.admin_status = admin_status
        outer = self

        class Handler(BaseHTTPRequestHandler):
            def _handle(self):
                length = int(self.headers.get("Content-Length") or 0)
                raw = self.rfile.read(length) if length else b""
                body = json.loads(raw) if raw else None
                outer.requests.append((self.command, self.path, self.headers.get("Authorization"), body))

                status = 200
                if self.command == "GET" and self.path.startswith("/admin/webcomponent"):
                    status = outer.admin_status
                    payload = {"content": outer.admin_list}
                elif self.command == "GET":
                    payload = {"content": outer.public_list}
                elif self.command == "POST" and self.path == "/admin/webcomponent":
                    payload = {"uuid": "new-uuid"}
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

    def serve(self, admin_list=None, public_list=None, admin_status=200):
        server = RecordingServer(admin_list or [], public_list or [], admin_status)
        self.addCleanup(server.close)
        return server

    def run_cli(self, server, *args, manifest=None):
        if manifest is not None:
            (self.workdir / "wcs-manifest.json").write_text(json.dumps(manifest))
        env = dict(os.environ)
        env.update({
            "PYTHONPATH": str(self.stubs),
            "API_URL_TEST": server.url,
            "WC_PATH": str(self.workdir),
        })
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

    def test_hide_and_unhide_are_mutually_exclusive(self):
        server = self.serve()

        result = self.run_cli(server, "--hide", "a", "--unhide", "b")

        self.assertEqual(result.returncode, 2)
        self.assertEqual(server.requests, [])

    def test_push_sends_hidden_from_manifest_when_creating(self):
        server = self.serve()

        result = self.run_cli(server, "--push", "abcdef123456", manifest={**MANIFEST, "hidden": True})

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        created = server.calls("POST")[0]
        self.assertEqual(created[1], "/admin/webcomponent")
        self.assertIs(created[3]["hidden"], True)

    def test_push_without_hidden_in_manifest_leaves_the_default_to_the_api(self):
        server = self.serve()

        result = self.run_cli(server, "--push", "abcdef123456", manifest=MANIFEST)

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertNotIn("hidden", server.calls("POST")[0][3])

    def test_push_finds_hidden_webcomponent_instead_of_registering_a_duplicate(self):
        existing = {"uuid": "existing-uuid", "repositoryUrl": MANIFEST["repositoryUrl"], "hidden": True}
        server = self.serve(admin_list=[existing])

        result = self.run_cli(server, "--push", "abcdef123456", manifest={**MANIFEST, "hidden": True})

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(server.calls("POST"), [])
        updated = [r[1] for r in server.calls("PUT")]
        self.assertIn("/admin/webcomponent/existing-uuid", updated)
        self.assertIn("/admin/webcomponent/existing-uuid/abcdef12", updated)
        lookups = server.calls("GET")
        self.assertEqual([r[2] for r in lookups], ["Bearer test-token"])
        self.assertTrue(lookups[0][1].startswith("/admin/webcomponent?"))

    def test_push_looks_up_the_repository_instead_of_listing_everything(self):
        server = self.serve()

        self.run_cli(server, "--push", "abcdef123456", manifest=MANIFEST)

        query = parse_qs(urlparse(server.calls("GET")[0][1]).query)
        self.assertEqual(query["searchTerm"], [MANIFEST["repositoryUrl"]])
        self.assertLessEqual(int(query["pageSize"][0]), 1000)

    def test_push_falls_back_to_the_public_list_when_the_backend_has_no_admin_list(self):
        for status in (404, 405):
            with self.subTest(status=status):
                existing = {"uuid": "existing-uuid", "repositoryUrl": MANIFEST["repositoryUrl"]}
                server = self.serve(public_list=[existing], admin_status=status)

                result = self.run_cli(server, "--push", "abcdef123456", manifest=MANIFEST)

                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertEqual(server.calls("POST"), [])
                self.assertIn("/admin/webcomponent/existing-uuid", [r[1] for r in server.calls("PUT")])

    def test_push_stops_with_a_message_when_the_admin_list_is_refused(self):
        for status in (401, 403, 500):
            with self.subTest(status=status):
                server = self.serve(admin_status=status)

                result = self.run_cli(server, "--push", "abcdef123456", manifest=MANIFEST)

                self.assertEqual(result.returncode, 8)
                self.assertNotIn("Traceback", result.stderr)
                self.assertIn("Could not list webcomponents", result.stdout)
                self.assertIn(str(status), result.stdout)
                self.assertEqual(server.calls("POST") + server.calls("PUT"), [])


if __name__ == "__main__":
    unittest.main()
