<!--
SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>

SPDX-License-Identifier: CC0-1.0
-->

# webcompstore cli tool
A command line tool to interact with the API of the Webcomponent-Store.  
It's mainly used in the webcomp-push GithubAction to push webcomponents to the store:  
[github.com/noi-techpark/github-actions/tree/main/webcomp-push](https://github.com/noi-techpark/github-actions/tree/main/webcomp-push)

- [webcompstore cli tool](#webcompstore-cli-tool)
  - [Prerequisite](#prerequisite)
  - [Setup](#setup)
  - [Usage](#usage)
  - [Publishing a hidden curated widget](#publishing-a-hidden-curated-widget)

## Prerequisite
To run this cli tool you need the following software installed:  
- Python version 3
- Pythons "pip3" package manager
- Optionally: [venv](https://docs.python.org/3/library/venv.html) (to have a virtual python environment and prevent dependencies-hell on your machine) 

## Setup
If you want to use venv please follow first [these steps](https://docs.python.org/3/library/venv.html#creating-virtual-environments) to create a virtual environment.  
To install the required libraries in *requirements.txt* running:  
```
pip3 install -r requirements.txt
```


## Usage
You can get the following help message running `python3 webcompstore-cli.py --help`

```
usage: webcompstore-cli.py [-h] [-l] [-y] [--push VERSION_TAG] [--delete UUID] [--hide UUID | --unhide UUID] [--production] [--lighthouse] [--size] [--integrity] [--version]

Webcomponent-Store cli program to interact with the API.

optional arguments:
  -h, --help          show this help message and exit
  -l, --list          Prints the public list of webcomponents, hidden ones are left out.
  -y, --yes           Don't ask for confirmation on critical actions like deleting.
  --push VERSION_TAG  Push a webcomponent to the store with the given version-tag: a git commit sha (shortened to 8 characters) or a release version like 1.4.0 (up to 32 characters). A published version cannot be pushed again.
  --delete UUID       Deletes a webcomponent with the give uuid.
  --hide UUID         Hides the webcomponent with the given uuid or short name from the store's list, search and showcase. It stays available by URL. A push keeps it hidden unless the manifest says "hidden": false.
  --unhide UUID       Shows the webcomponent with the given uuid or short name in the store again.
  --production        Use production URL for API: api.webcomponents.opendatahub.com
  --lighthouse        Refetches the lighthouse stats for every webcomponent.
  --size              Recalculates the size for every webcomponent.
  --integrity         Stores the subresource integrity (sha384) of the dist files of every webcomponent version that has none yet. The store computes it on every push, this is for versions pushed before. Waits at most WCS_INTEGRITY_TIMEOUT seconds (default 600) for the answer.
  --version           Output version information and exits.
```

A full git sha (exactly 40 or 64 hex digits) is shortened to 8 characters,
anything else is used as it is. The tag ends up in the dist URL and in a
`varchar(32)` column, so it is 1 to 32 characters of letters, digits, `.`, `_`
and `-`, starts with a letter or digit and is not `latest` (the cli exits with 9
otherwise; the backend answers `400`).
The backend never overwrites a published version: pushing an existing version
tag fails with `409` and exit code 3 (2 for the first push of a new webcomponent),
push a new tag instead.

The tests run the cli against a local stand-in server, no network and no Keycloak needed:

```
python3 -m unittest test_webcompstore_cli
```

## Publishing a hidden curated widget
A widget that a host application loads by URL and that the store should not list:

1. `wcs-manifest.json` in the widget repository has `"hidden": true` and the built
   ES module in `dist.files` (see the backend README for the manifest).
2. Push one version per release: `python3 webcompstore-cli.py --push 1.4.0`.
   The cli prints `dist path: /dist/<uuid>/1.4.0/widget.js` for every file.
3. The host loads that exact version from the delivery service, with the file's hash:

   ```html
   <script type="module" integrity="sha384-..." crossorigin="anonymous"
           src="https://<cdn>/dist/<uuid>/1.4.0/widget.js"></script>
   ```

   ```bash
   echo "sha384-$(openssl dgst -sha384 -binary dist/widget.js | openssl base64 -A)"
   ```

Files of a version are served with `Cache-Control: public, max-age=31536000, immutable`
and `Access-Control-Allow-Origin: *`; `latest` is cached for five minutes only, a pinned
host should not use it.
