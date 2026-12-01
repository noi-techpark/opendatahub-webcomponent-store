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

/**
 * Browsers and servers accept far longer URLs, but proxies and the console's own server may cut at 8 KiB;
 * a link that would be cut is not built.
 */
export const MAX_LINK_LENGTH = 8000;

export class LinkTooLongError extends Error {
  constructor(readonly length: number) {
    super(
      `The configuration is too long to send to the console: the link would have ${length} characters, at most ${MAX_LINK_LENGTH} are allowed. Shorten the longest options.`
    );
    this.name = 'LinkTooLongError';
  }
}

/** @throws LinkTooLongError when the link exceeds MAX_LINK_LENGTH. */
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

  const url = `${consoleUrl.replace(
    /\/+$/,
    ''
  )}${ADD_TO_CONSOLE_PATH}?${query}`;
  if (url.length > MAX_LINK_LENGTH) {
    throw new LinkTooLongError(url.length);
  }

  return url;
}

/**
 * base64url (no padding) of the UTF-8 JSON of the options. A lone surrogate has no UTF-8 form, it is
 * dropped from names and values.
 */
export function encodeOptions(options: Record<string, string>): string {
  const wellFormed: Record<string, string> = {};
  Object.keys(options).forEach((key) => {
    wellFormed[dropLoneSurrogates(key)] = dropLoneSurrogates(options[key]);
  });

  const utf8 = encodeURIComponent(JSON.stringify(wellFormed)).replace(
    /%([0-9A-F]{2})/g,
    (_, hex) => String.fromCharCode(parseInt(hex, 16))
  );

  return btoa(utf8).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function dropLoneSurrogates(value: string): string {
  let result = '';
  for (let i = 0; i < value.length; i++) {
    const unit = value.charCodeAt(i);
    const isHigh = unit >= 0xd800 && unit <= 0xdbff;
    const isLow = unit >= 0xdc00 && unit <= 0xdfff;
    const next = i + 1 < value.length ? value.charCodeAt(i + 1) : 0;

    if (isHigh && next >= 0xdc00 && next <= 0xdfff) {
      result += value.charAt(i) + value.charAt(i + 1);
      i++;
    } else if (!isHigh && !isLow) {
      result += value.charAt(i);
    }
  }
  return result;
}

/**
 * The options set on the webcomponent's element in an embed snippet, or null if the snippet has no such
 * element. Only attributes that are manifest options are read, named by their manifest key: the HTML
 * parser lowercases attribute names, so they are matched ignoring case. An attribute without a value (a
 * `null` option) is "". The snippet is parsed into an inert document, nothing in it runs or loads.
 */
export function readOptions(
  snippet: string,
  tagName: string,
  optionKeys: string[] | null = []
): Record<string, string> | null {
  const document = new DOMParser().parseFromString(snippet, 'text/html');
  const element = document.getElementsByTagName(tagName)[0];
  if (!element) {
    return null;
  }

  const keyByAttribute = new Map(
    (optionKeys || []).map((key) => [key.toLowerCase(), key])
  );
  const options: Record<string, string> = {};
  Array.from(element.attributes).forEach((attribute) => {
    const key = keyByAttribute.get(attribute.name);
    if (key !== undefined) {
      options[key] = attribute.value;
    }
  });

  return options;
}

interface VersionEntry {
  versionTag: string;
  releaseTimestamp?: string;
}

/**
 * "latest" is an alias that moves, the console pins the concrete version it was configured with: the
 * newest release, and of equal releases the greatest version tag, as the store API picks it.
 */
export function resolveVersionTag(
  selected: string,
  versions: VersionEntry[]
): string | null {
  if (selected !== 'latest') {
    return selected;
  }

  const concrete = versions.filter(
    (version) => version.versionTag !== 'latest'
  );
  if (concrete.length === 0) {
    return null;
  }

  return concrete.reduce((newest, version) =>
    compareReleases(version, newest) > 0 ? version : newest
  ).versionTag;
}

function compareReleases(a: VersionEntry, b: VersionEntry): number {
  const byTime =
    Date.parse(a.releaseTimestamp || '') - Date.parse(b.releaseTimestamp || '');
  if (byTime) {
    return byTime;
  }
  if (a.versionTag === b.versionTag) {
    return 0;
  }
  return a.versionTag > b.versionTag ? 1 : -1;
}
