// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  buildAddToConsoleUrl,
  encodeOptions,
  readOptions,
  resolveVersionTag,
} from '~/utils/console-link';

function decodeOptions(value: string) {
  const base64 = value.replace(/-/g, '+').replace(/_/g, '/');
  const binary = atob(base64 + '='.repeat((4 - (base64.length % 4)) % 4));
  const percent = Array.from(binary)
    .map((c) => '%' + c.charCodeAt(0).toString(16).padStart(2, '0'))
    .join('');
  return JSON.parse(decodeURIComponent(percent));
}

describe('console link', () => {
  it('builds the add link with id, version and base64url options', () => {
    const url = new URL(
      buildAddToConsoleUrl('https://console.example.org/', {
        id: 'cb25f9ff-de41-4d26-8b90-cf233c3a3b11',
        version: 'c577cd12',
        options: { title: 'Cars', zoom: '10' },
      })
    );

    expect(url.origin + url.pathname).toBe('https://console.example.org/add');
    expect(
      url.search
        .slice(1)
        .split('&')
        .map((p) => p.split('=')[0])
    ).toEqual(['v', 'source', 'id', 'version', 'options']);
    expect(url.searchParams.get('v')).toBe('1');
    expect(url.searchParams.get('source')).toBe('store');
    expect(url.searchParams.get('id')).toBe(
      'cb25f9ff-de41-4d26-8b90-cf233c3a3b11'
    );
    expect(url.searchParams.get('version')).toBe('c577cd12');
    expect(decodeOptions(url.searchParams.get('options'))).toEqual({
      title: 'Cars',
      zoom: '10',
    });
  });

  it('encodes options as unpadded base64url of UTF-8 JSON', () => {
    const options = { title: 'Müller ≥ ??>', note: '~~~' };
    const encoded = encodeOptions(options);

    expect(encoded).toMatch(/^[A-Za-z0-9_-]+$/);
    expect(decodeOptions(encoded)).toEqual(options);
  });

  it('keeps the path prefix of the console', () => {
    const url = buildAddToConsoleUrl('https://example.org/console', {
      id: 'x',
      version: '1.0.0',
      options: {},
    });

    expect(url.startsWith('https://example.org/console/add?v=1&')).toBe(true);
  });

  describe('readOptions', () => {
    const snippet =
      '<carsharing-widget language="en" zoom="10" show-availability="true" hidden-flag></carsharing-widget>\n' +
      '<script src="https://cdn.example.org/dist/a/b/carsharing.min.js"></script>';

    it('reads the attributes of the webcomponent element only', () => {
      expect(readOptions(snippet, 'carsharing-widget')).toEqual({
        language: 'en',
        zoom: '10',
        'show-availability': 'true',
        'hidden-flag': '',
      });
    });

    it('names an attribute by the manifest key it matches ignoring case', () => {
      const camelCase = '<map-widget stationtypes="a,b" zoom="3"></map-widget>';

      expect(readOptions(camelCase, 'map-widget', ['stationTypes'])).toEqual({
        stationTypes: 'a,b',
        zoom: '3',
      });
    });

    it('is null without the element', () => {
      expect(
        readOptions('<other-widget></other-widget>', 'map-widget')
      ).toBeNull();
      expect(readOptions('', 'map-widget')).toBeNull();
    });
  });

  describe('resolveVersionTag', () => {
    const versions = [
      { versionTag: 'latest' },
      { versionTag: 'c577cd12' },
      { versionTag: '2a5608ad' },
    ];

    it('pins the newest version for latest', () => {
      expect(resolveVersionTag('latest', versions)).toBe('c577cd12');
    });

    it('keeps a concrete version', () => {
      expect(resolveVersionTag('2a5608ad', versions)).toBe('2a5608ad');
    });

    it('is null for latest without a version', () => {
      expect(
        resolveVersionTag('latest', [{ versionTag: 'latest' }])
      ).toBeNull();
    });
  });
});
