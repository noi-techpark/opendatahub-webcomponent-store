// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

/**
 * The hand-off of a configured webcomponent to the console. The link carries the widget id, the
 * version and the option values only: the console resolves script address and integrity hash
 * itself from the store API.
 */

export const ADD_TO_CONSOLE_PATH = '/add';
export const ADD_TO_CONSOLE_LINK_VERSION = '1';

export interface AddToConsoleRequest {
  id: string;
  version: string;
  options: Record<string, string>;
}

export function buildAddToConsoleUrl(
  consoleUrl: string,
  request: AddToConsoleRequest
): string {
  const query = [
    ['v', ADD_TO_CONSOLE_LINK_VERSION],
    ['source', 'store'],
    ['id', request.id],
    ['version', request.version],
    ['options', encodeOptions(request.options)],
  ]
    .map(([key, value]) => `${key}=${encodeURIComponent(value)}`)
    .join('&');

  return `${consoleUrl.replace(/\/+$/, '')}${ADD_TO_CONSOLE_PATH}?${query}`;
}

/** base64url (no padding) of the UTF-8 JSON of the options. */
export function encodeOptions(options: Record<string, string>): string {
  const utf8 = encodeURIComponent(JSON.stringify(options)).replace(
    /%([0-9A-F]{2})/g,
    (_, hex) => String.fromCharCode(parseInt(hex, 16))
  );

  return btoa(utf8).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

/**
 * The attributes of the webcomponent's element in an embed snippet, or null if the snippet has no
 * such element. An attribute without a value (a `null` option) is "". The HTML parser lowercases
 * attribute names, so an attribute is named by the manifest option key it matches ignoring case.
 */
export function readOptions(
  snippet: string,
  tagName: string,
  optionKeys: string[] = []
): Record<string, string> | null {
  const container = document.createElement('div');
  container.innerHTML = snippet;

  const element = container.querySelector(tagName);
  if (!element) {
    return null;
  }

  const keyByAttribute = new Map(
    optionKeys.map((key) => [key.toLowerCase(), key])
  );
  const options: Record<string, string> = {};
  Array.from(element.attributes).forEach((attribute) => {
    options[keyByAttribute.get(attribute.name) || attribute.name] =
      attribute.value;
  });

  return options;
}

/** "latest" is an alias that moves, the console pins the concrete version it was configured with. */
export function resolveVersionTag(
  selected: string,
  versions: Array<{ versionTag: string }>
): string | null {
  if (selected !== 'latest') {
    return selected;
  }

  const newest = versions.find((version) => version.versionTag !== 'latest');
  return newest ? newest.versionTag : null;
}
