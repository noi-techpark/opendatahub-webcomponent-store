<!--
SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>

SPDX-License-Identifier: CC0-1.0
-->

# Open Data Hub: Web Component Store

This repository contains the source code of the Open Data Hub Web Component
Store. It is a store to collect and preview our web components. 

[![REUSE Compliance](https://github.com/noi-techpark/opendatahub-webcomponent-store/actions/workflows/reuse.yml/badge.svg)](https://github.com/noi-techpark/opendatahub-docs/wiki/REUSE)

[![CI/CD data-service (api)](https://github.com/noi-techpark/opendatahub-webcomponent-store/actions/workflows/data-service.yml/badge.svg)](https://github.com/noi-techpark/opendatahub-webcomponent-store/actions/workflows/data-service.yml)
[![CI/CD delivery-service (cdn)](https://github.com/noi-techpark/opendatahub-webcomponent-store/actions/workflows/delivery-service.yml/badge.svg)](https://github.com/noi-techpark/opendatahub-webcomponent-store/actions/workflows/delivery-service.yml)
[![CI/CD frontend](https://github.com/noi-techpark/opendatahub-webcomponent-store/actions/workflows/frontend.yml/badge.svg)](https://github.com/noi-techpark/opendatahub-webcomponent-store/actions/workflows/frontend.yml)

Functionalities are as follows: 
  - Search 
  - Filter
  - Configure and preview
  - Copy a code snippet to be integrated in your web page 

In addition, it connects the source code of each web component to the actual
representation. 

This repository is divided into two sub-projects, namely:
  - [frontend](frontend/README.md)
  - [backend](backend/README.md)

## Local webcomponent development
To test your webcomponent locally you can start an instance of the store on your local machine and deploy your created webcomponent to it.  

To start it follow these steps:
- `cp .env.example .env`
- Adjust .env with your values for WC_PATH (the absolute path of you webcomponent)
- Adjust ports in .env if they have conflicts with services already running on your machine
- `docker-compose up -d`
- Wait until the containers are running. You can check the current state with  
  `docker-compose logs --tail 400 -f`  
  (or simply wait until your computer fan gets silent again ;-) )
- Access the store on `localhost:8999` (or the port you defined) and you'll see your webcomponent

To publish a new version of your webcomponent:
- Increase version number WC_VERSION in your .env file
- `docker-compose up wcstore-cli` 

To stop and delete everything:
- `docker-compose stop`
- in case you want to delete your test do `[sudo] rm -f workspace` and `docker-compose rm -f -v`

## Local store in the Open Data Hub local ecosystem

`opendatahub-platform` runs the store's data service and delivery service next to Keycloak, IAM and
the apps, on a database of their own, at `http://webcomponents.localhost:8800` (its `docker-compose.yml`
builds `backend/` with `data-service/infrastructure/docker/Dockerfile-local-wcs` and
`delivery-service/infrastructure/docker/Dockerfile-local-wcs`). The API validates the tokens of the realm
`noi` served as `http://auth.localhost:8800/auth/` (`KEYCLOAK_URL`, `KEYCLOAK_REALM`) and `/dist` is
open to any origin. A hidden widget is pushed with the CLI image built from `webcompstore-cli/docker/Dockerfile`
on the same Docker network (`API_URL_TEST=http://wcstore-api:5001/`, a client credentials client of the
realm as `KEYCLOAK_CLIENT_ID_TEST`); a version tag derived from the file's hash lets the same build be
pushed once and found again, since a published version never changes. The platform's `make map-element`
does all of it and reads the widget's id from `GET /webcomponent/<short name>`, which also serves hidden
widgets.

## Add to console (experimental)

The configurator can hand a configured webcomponent over to the Open Data Hub console. It is a risky
feature: the console would run a third-party script from the store, so it is off unless an operator
turns it on, and the console confirms every hand-off before anything is added.

### The store switch

Build-time settings of the frontend (the static build bakes them in, see
[frontend/.env.example](frontend/.env.example)):

| Variable | Default | Meaning |
|---|---|---|
| `WCS_ADD_TO_CONSOLE` | `off` | `off` or `on`; anything else fails the build. With `off` the button does not exist on the page. |
| `WCS_CONSOLE_URL` | empty | Origin of the console the button opens, for example `https://console.opendatahub.testingmachine.eu`, optionally with a path prefix but without a query or fragment. It must be `https` in a production build (`BUILD_ENVIRONMENT=production`). Required when the switch is `on`, ignored when `off`. |

The deployment sets the switch in `.github/workflows/frontend.yml`: `on` for test, `off` for production.

### The link to the console

The button is a plain link that opens the console in a new tab. It carries the widget, the version and
the option values, and nothing else: no script address, no hash, no title.

```
<WCS_CONSOLE_URL>/add?v=1&source=store&id=<uuid>&version=<versionTag>&options=<options>
```

| Parameter | Value |
|---|---|
| `v` | Version of this link format, `1`. |
| `source` | `store`. |
| `id` | The uuid of the webcomponent (never the short name). |
| `version` | The concrete version tag the person configured. `latest` is resolved to the newest tag, so the console pins the version it was configured with. |
| `options` | base64url without padding of the UTF-8 JSON of an object that maps each option to its value. |

The option names are the `key` of the options in `wcs-manifest.json`, the values are strings exactly
as the embed code writes them as attributes: a multiselect is its values joined by `,`, a boolean is
`"true"` or `"false"`, a `null` option that is switched on is present with the value `""`. An option
that is not in the embed code is not in the object, and neither is any other attribute of the element:
only attributes that match an option `key` (ignoring case, since HTML lowercases attribute names) are
carried, under that key. For example `{"title":"Carsharing","language":"it","zoom":"12"}`. A lone UTF-16
surrogate, which has no UTF-8 form, is dropped from names and values. A link longer than 8000 characters
is not built: the button stays disabled and says that the configuration is too long.

With `latest` selected the link carries the newest version: the latest release timestamp, and of
versions released at the same instant the greatest version tag (compared character by character), the
same version the store API answers for `latest`.

The console looks the script address and the integrity hash up itself, in the store API (next section).

### The descriptor of a version

`GET /webcomponent/{uuid or shortName}/descriptor/{versionTag}` (and `/descriptor` for the newest
version, answered with that version's own tag) is public and also serves hidden webcomponents. It
carries everything a host page needs to load one version. A descriptor of the test store, with its
options shortened:

```json
{
  "uuid": "9355c9a2-0087-4153-9493-ddc516a4ad8b",
  "shortName": "odh-search",
  "title": "Open Data Hub search",
  "hidden": true,
  "authors": [{"name": "NOI", "email": "digital@noi.bz.it", "organization": "NOI S.p.A", "organizationUrl": "https://noi.bz.it"}],
  "versionTag": "3cfd13f0",
  "releaseTimestamp": "2026-12-01T23:05:47.000Z",
  "distSizeTotalKb": 219,
  "tagName": "odh-search",
  "scripts": [
    {
      "file": "odh-search.js",
      "url": "https://cdn.webcomponents.opendatahub.testingmachine.eu/dist/9355c9a2-0087-4153-9493-ddc516a4ad8b/3cfd13f0/odh-search.js",
      "integrity": "sha384-zb/Xaun9IeVoFPcceLo5wF4ERaTQ7r6NLYgnuvrJ3VcBpe3L91X4wRJ3xRcAQzHT",
      "parameter": "type='module'"
    }
  ],
  "options": [
    {"key": "lang", "type": "select", "label": "Language", "required": false, "options": {"values": ["en", "it", "de"], "default": "en"}}
  ]
}
```

`scripts` are the files the embed code includes (the `dist.scripts` of the manifest, or else its
`dist.files`), in order, at the URL of this very version (a published version never changes, so URL and
hash stay valid). Each path segment of the URL is percent-encoded, `file` is the name as published.
`integrity` is `sha384-` and the base64 of the SHA-384 digest of the file, ready for the `integrity`
attribute; it is `null` if the file is missing in the store, is not a regular file, is larger than the
store's limit (`INTEGRITY_MAX_FILE_SIZE`, 50 MB by default) or has a name that leaves the version's
`dist` directory. `parameter` holds attributes the store adds to the script tag verbatim (for example
`type="module"`) or is `null`. `options` is the option list of `wcs-manifest.json`. The script is served
by the delivery service for any origin (`Access-Control-Allow-Origin: *`, `crossorigin="anonymous"`
works).

The store computes the integrity of every pushed file from the pushed bytes and stores it with the
version, never from a value sent by the client. A push whose `dist.files` or `dist.scripts[].file` names
a file that is not among its pushed files is refused (`400`). Versions pushed before integrity existed
get the values of their scripts computed on the first read of their descriptor, which stores them, so
each version is hashed once; `webcompstore-cli.py --integrity` (`PATCH
/admin/webcomponent/recalculate-integrity`) stores the values of all their dist files at once. Stored
values are never replaced or removed.

The version configuration (`GET /webcomponent/{uuid}/config/{versionTag}`) carries the stored values in
`dist.integrity`, a map from file name to integrity; existing fields are unchanged. It never computes
anything: for a version pushed before integrity existed the map is empty (`{}`) until its descriptor was
read or the backfill ran, and then holds the files those stored.

`Cache-Control` of the descriptor: `public, max-age=86400, immutable` for `/descriptor/{versionTag}` once
every script has its integrity (a day, not a year like the dist files, because an admin can still edit a
version's options and the webcomponent's title); `public, max-age=300, must-revalidate` for `/descriptor`,
which moves with every push, and for a version with a script without integrity.

## REUSE

This project is [REUSE](https://reuse.software) compliant, more information about the usage of REUSE in NOI Techpark repositories can be found [here](https://github.com/noi-techpark/opendatahub-docs/wiki/Guidelines-for-developers-and-licenses).

Since the CI for this project checks for REUSE compliance you might find it useful to use a pre-commit hook checking for REUSE compliance locally. The [pre-commit-config](.pre-commit-config.yaml) file in the repository root is already configured to check for REUSE compliance with help of the [pre-commit](https://pre-commit.com) tool.

Install the tool by running:
```bash
pip install pre-commit
```
Then install the pre-commit hook via the config file by running:
```bash
pre-commit install
```
