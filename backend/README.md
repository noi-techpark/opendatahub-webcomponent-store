<!--
SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>

SPDX-License-Identifier: CC0-1.0
-->

# ODH: Webcomponents

Web component store for Open Data Hub.

- [ODH: Webcomponents](#odh-webcomponents)
  - [Getting started](#getting-started)
    - [Prerequisites](#prerequisites)
    - [Source code](#source-code)
    - [Project Structure](#project-structure)
  - [Building and Testing](#building-and-testing)
    - [Build](#build)
    - [Running tests](#running-tests)
  - [Configuration](#configuration)
  - [Deployment](#deployment)
  - [API & swagger](#api--swagger)
    - [data-service](#data-service)
    - [delivery-service](#delivery-service)
  - [General Usage](#general-usage)
    - [Adding a webcomponent](#adding-a-webcomponent)
    - [wcs-manifest.json](#wcs-manifestjson)
    - [Publishing a hidden curated widget](#publishing-a-hidden-curated-widget)
  - [Docker environment](#docker-environment)
    - [Installation](#installation)
    - [Start and stop the containers](#start-and-stop-the-containers)
    - [Keycloak](#keycloak)
  - [Information](#information)
    - [Support](#support)
    - [Contributing](#contributing)
    - [Documentation](#documentation)
    - [License](#license)

## Getting started

These instructions will get you a copy of the project up and running
on your local machine for development and testing purposes.

### Prerequisites

To build the project, the following prerequisites must be met:

- Java JDK 21 or higher (e.g. [OpenJDK](https://openjdk.java.net/))
- [Maven](https://maven.apache.org/) 3.x

To run the project, the following prerequisites must be met:

- Java JDK 21 or higher (e.g. [OpenJDK](https://openjdk.java.net/))
- Tomcat webserver OR local IDE (eg. [IntelliJ](https://www.jetbrains.com/))
- PostgreSQL 9.6+
- SMTP Server

### Source code

Get a copy of the repository:

```bash
git clone https://github.com/noi-techpark/it.bz.opendatahub.webcomponents
```

Change directory:

```bash
cd it.bz.opendatahub.webcomponents/backend/
```

### Project Structure

The backend system is divided in four modules.

The 'common' module holds code that is shared between all parts of the application.

'crawler-service', 'data-service' and 'delivery-service' are distinct spring boot applications.

NB: The crawler is deprecated, and not developed further for now.

## Building and Testing

### Build

Build the project:

```bash
mvn clean install
```

### Running tests

The unit tests can be executed with the following command:

```bash
mvn clean test
```

## Configuration

Each service application comes with one or more profiles that can be configured.

> src/main/resources/application[-profile].properties

It is recommended to make a copy of ***application-dev.properties*** and name it
***application-local.properties*** as this file is already ignored by git. Run
the application with profile name "**local**".

**NOTE:** never change the deployment profile configuration unless you know what
you are doing!

You will have to configure the 'datasource' property for each application.

There are some specific settings in the 'application' section of the
configuration that might need customization: Please refer to each file and its
commands for further information. 

```
application.swaggerBaseUrl
```
set the base url for the Swagger API documentation

```
errorHandling.verboseException
```
true or false -> will enable or disable stacktrackes in the error responses of the API

application.swaggerBaseUrl
```
set the base url for the Swagger API documentation

```

```
errorHandling.verboseException
```
true or false -> will enable or disable stacktrackes in the error responses of the API
## Deployment

The project requires a Tomcat server as well as a PostgreSQL 9.6+ database server.

Build the project

```bash
mvn clean package
```

If you want to indivually build each module, you have to make sure that the common module is built first. eg:
```bash
cd common
mvn clean install
cd data-service
mvn clean package
```

There are three services that need to be deployed.

You will find the .war files to deploy in the 'target' folder of each service.

For an initial setup deploy 'data-service' first to have the database populated with tables.

## API & swagger

### data-service

data-service will expose the main api for webcomponents. it will also expose a
swagger-ui (/swagger-ui.html)

**NOTE**: admin routes require authentication with a bearer token. please
contact your administrator on how to obtain these

`GET /webcomponent/{uuid or shortName}/descriptor/{versionTag}` returns the element, the script URLs with
their `sha384-` integrity and the option schema of one version, `/descriptor` the newest one; see the
[repository README](../README.md#the-descriptor-of-a-version). The integrity of every dist file is computed
from the pushed bytes when a version is published and stored in `dist.integrity` of the version (a jsonb
column, no migration); a push whose `dist` names a file it does not push is refused. For versions pushed
before, the first descriptor read computes and stores the integrity of the scripts, and `PATCH
/admin/webcomponent/recalculate-integrity` that of all dist files; stored values are never replaced or
removed. Both read only regular files below the workspace, skip (and log) names that leave the version's
`dist` directory, and stream at most `application.integrity.max-file-size` (`INTEGRITY_MAX_FILE_SIZE`,
default `50MB`) of a file; a larger file gets no integrity.

**Reading rows written by another build.** `main` and `feat/add-to-console` deploy their data-service to
the same test database. This branch writes the new key `integrity` into the `dist` jsonb column, and the
jsonb types are read with a plain Jackson `ObjectMapper` (`AbstractUserType`). The stored types (`Dist`,
`DistSource`, `Configuration`, `Configuration.Options`, `Author`) are therefore annotated
`@JsonIgnoreProperties(ignoreUnknown = true)` here. `main` does not have that yet: its build fails with
`UnrecognizedPropertyException` on every version row that carries `integrity`. The same annotation, at
least on `Dist`, must land on `main` before `main`'s data-service is deployed to test again after this
branch has written integrity keys, and before any rollback to a build without it.

### delivery-service

delivery-service will expose api for retrieving the dist files needed to embed
webcomponents. it will also expose a swagger-ui (/swagger-ui.html)

`GET` and `HEAD` `/dist/{uuid}/{version}/{file}` serve one file of one version.
`/dist/{uuid}/latest/{file}` and `/dist/{uuid}/{file}` serve the file of the
newest version. All `/dist/**` responses carry:

| Header | Value |
|---|---|
| `Access-Control-Allow-Origin` | `*` (decided on the decoded path, so `/dist;x=1/…` and `/%64ist/…` are covered too), and no `Access-Control-Allow-Credentials`: the files are public, `<script type="module" crossorigin="anonymous">` loads them. Every other route keeps answering with the store frontend's origin and credentials. |
| `Cache-Control` | `public, max-age=31536000, immutable` for `/{uuid}/{version}/{file}`; `public, max-age=300, must-revalidate` for `latest` and unversioned paths |
| `Content-Type` | `text/javascript; charset=utf-8` for `.js` and `.mjs`, `text/css; charset=utf-8` for `.css`, `application/json; charset=utf-8` for `.json` and `.map`, `application/wasm` for `.wasm`, `image/svg+xml` for `.svg` (extensions in any case), otherwise detected from the file name |
| `X-Content-Type-Options` | `nosniff` |
| `Cross-Origin-Resource-Policy` | `cross-origin` |
| `ETag` | weak (`W/"..."`, a SHA-256 of the file's bytes), `If-None-Match` answers `304`. Weak on purpose: Tomcat does not compress responses with a strong ETag. |

The one year `immutable` lifetime is only safe because the bytes of a published
version never change: the data-service refuses a push of an existing
`{uuid, version}` (see below).

## General Usage

### Adding a webcomponent

Webcomponents can either be managed via the admin API ~~or via the origins method
using the crawler.~~

**NOTE:** The crawler is deprecated. Use the webcompstore-cli python program to interact with the API.

### wcs-manifest.json

To register with the webcomponents hub a wcs-manifest.json file must be in your
repository's root directory. A manifest file should look like this:

```
{
  "title": "Generic Map",
  "description": "Generic Map to access the Open Data Hub Mobility API v2",
  "descriptionAbstract": "Generic Map to access the Open Data Hub Mobility",
  "license": "GPL-3.0",
  "repositoryUrl": "https://github.com/your-organization/your-webcomponent.git",
  "copyrightHolders": [
    {
      "name": "NOI",
      "email": "info@noi.bz.it",
      "organization": "NOI S.p.A",
      "organizationUrl": "https://noi.bz.it"
    }
  ],
  "authors": [
    {
      "name": "NOI",
      "email": "info@noi.bz.it",
      "organization": "NOI S.p.A",
      "organizationUrl": "https://noi.bz.it"
    }
  ],
  "image": "wcs-logo.png",
  "searchTags": ["map"],
  "dist": {
    "basePath": "dist",
    "files": [
      "map_widget.min.js"
    ]
  },
  "configuration": {
    "tagName": "map-widget",
    "options": [
      {
        "key": "domain",
        "type": "select",
        "label": "Domain",
        "options": {
          "values": ["mobility", "tourism"],
          "default": "mobility"
        }
      },
      {
        "key": "station-types",
        "type": "multiselect",
        "label": "Station Types",
        "options": {
          "values": ["CreativeIndustry","EChargingStation","EChargingPlug"],
          "default": []
        }
      }
    ]
  }
}
```

#### Hidden webcomponents

The optional boolean `hidden` (default `false`) keeps a webcomponent out of the
store's list, search, tag cloud and showcase, and out of the pre-rendered logo
thumbnails. A hidden webcomponent is still served by its URL: the detail API
(`GET /webcomponent/{uuid or shortName}`, which returns `hidden`), its version
configuration, the preview, the logo and the dist files of the delivery service
keep working, so a page can load it. The store's own detail and fullscreen
pages show nothing for it.

```
  "searchTags": ["map"],
  "hidden": true,
```

A push without `hidden` in the manifest keeps the stored value (`false` for a
new webcomponent); only an explicit `"hidden": false` makes a hidden
webcomponent visible again and `"hidden": true` hides it.
`webcompstore-cli.py --hide <uuid or shortName>` and `--unhide` change the flag
without a push through `PATCH /admin/webcomponent/{uuid}/hidden`.
`GET /admin/webcomponent` lists all webcomponents, hidden ones included, and
needs the bearer token; it accepts `searchTerm`, `tags`, `pageNumber` and
`pageSize` like the public list.

Versions are immutable. Creating a version that already exists answers `409`.
A version whose `dist` files already exist on disk (for instance a version that
was deleted and is pushed again, or a push that failed after writing its files)
is only accepted when the pushed files are byte for byte the stored ones, they
are then kept as they are; any other set or content answers `409` and nothing is
written. A fixed widget is a new version.

Pushes of one version are serialized by a PostgreSQL advisory lock
(`pg_advisory_xact_lock`, held until the transaction ends): a second push waits
and then gets the `409` of the committed version, or publishes itself if the
first one failed. The files of a new version appear in one atomic step (written
to a sibling staging directory, then moved to `dist`), so the delivery service
never serves a part of a version, and the row is flushed right after: if that
fails the files this request created are removed again, still under the lock.
The one case that leaves files without a database row is a crash in between:
pushing the very same files again works, a rebuilt artefact needs
`<workspace>/<uuid>/<version>` deleted by hand first. A duplicate key on the
version answers `409` too.

Validation on the data-service: a version tag is `[A-Za-z0-9][A-Za-z0-9._-]{0,31}`
and not `latest` (any case); a dist file name is a relative path without empty,
`.` or `..` segments, backslashes or a leading `/`; `PUT .../{versionTag}`
needs the same `versionTag` in the body; all answer `400` otherwise. The
delivery service answers `404` for `.` or `..` in any path segment.

The configuration section of the manifest is needed for the configurator to know what options to include.
```
"configuration": {
    "tagName": "map-widget",
    "options": [
      {
        "key": "singleSelect",
        "type": "select",
        "label": "a single select",
        "required": true,
        "options": {
          "values": ["optionA", "optionB"],
          "default": "optionA"
        }
      },
      {
        "key": "multiselectField",
        "type": "multiselect",
        "label": "a multiselect field",
        "required": true,
        "options": {
          "values": ["optionA","optionB","optionC"],
          "default": []
        }
      },
      {
        "key": "sample-A",
        "type": "text",
        "required": false,
        "options": {
          "default": "Test String"
        }
      },
      {
        "key": "sample-B",
        "type": "textarea",
        "required": false,
        "options": {
          "default": "A multi-\nLine Text"
        }
      },
      {
        "key": "sample-C",
        "type": "number",
        "required": false,
        "options": {
          "default": "342",
          "min": 0,
          "max": 600,
          "step": 1
        }
      },
      {
        "key": "sample-D",
        "type": "number",
        "required": false,
        "options": {
          "default": "34.2",
          "min": 0,
          "max": 60.04,
          "step": 0.01
        }
      },
      {
        "key": "nullField",
        "type": "null",
        "required": false,
        "options": {
          "label": "a field that is either present or absent, it has no value, just a key",
          "default": null
        }
      },
      {
        "key": "booleanField",
        "type": "bool",
        "required": false,
        "options": {
          "label": "a boolean field",
          "default": false
        }
      },
      {
        "key": "sample-F",
        "type": "object",
        "required": false,
        "options": {
          "default": {}
        }
      }
    ]
  }
```

### Publishing a hidden curated widget

A widget that a host application (the console) loads by URL and that should not
show up in the store:

1. In the widget repository `wcs-manifest.json` has `"hidden": true` and lists
   the built files in `dist.files` (an ES module, e.g. `widget.js`).
2. Push one version per release, a release version or a commit sha:
   `python3 webcompstore-cli.py --push 1.4.0`. A published version cannot be
   pushed again, a fix is `1.4.1`. The CLI prints the dist path of every file.
3. The host pins the exact version, never `latest`, and the file's hash:

   ```html
   <script type="module"
           integrity="sha384-..."
           crossorigin="anonymous"
           src="https://<cdn>/dist/<webcomponent uuid>/1.4.0/widget.js"></script>
   ```

   `<webcomponent uuid>` is the `uuid` of `GET /admin/webcomponent` (the CLI prints it
   in the dist path); `<cdn>` is the delivery-service host.
4. The `integrity` value is computed from the file that was pushed:

   ```bash
   echo "sha384-$(openssl dgst -sha384 -binary dist/widget.js | openssl base64 -A)"
   ```

   It stays valid for that version forever, because the bytes cannot change.

## Docker environment

For local development you can use docker to run a PostgreSQL server and a Mailhog.

### Installation

Install [Docker](https://docs.docker.com/install/) (with Docker Compose) locally
on your machine.

### Start and stop the containers

Before start working you have to configure your environment. Copy/paste
.env.example into .env file, and start the Docker containers:

```
docker-compose up --build --detach
```

After finished working you can stop the Docker containers:

```
docker-compose stop
```

### Keycloak

You can also run your own, local authentication server using docker. While this
is not a complete guide, the following link offers a good starting point on how
to do so: https://www.keycloak.org/getting-started/getting-started-docker

## Information

### Support

For support, please contact [help@opendatahub.com](mailto:help@opendatahub.com).

### Contributing

If you'd like to contribute, please follow the following instructions:

https://docs.opendatahub.com/en/latest/guidelines/contributors.html

### Documentation

More documentation can be found at
[https://docs.opendatahub.com](https://docs.opendatahub.com).

### License

The code in this project is licensed under the GNU AFFERO GENERAL PUBLIC LICENSE
Version 3 license. See the [LICENSE.md](LICENSE.md) file for more information.
