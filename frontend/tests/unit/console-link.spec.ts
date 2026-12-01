// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  buildAddToConsoleUrl,
  encodeOptions,
  LinkTooLongError,
  MAX_LINK_LENGTH,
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

  it('drops a lone surrogate from names and values and keeps pairs', () => {
    const encoded = encodeOptions({
      'a\uD800b': 'x\uDC00y\uD83D',
      emoji: '\uD83D\uDE00',
    });

    expect(decodeOptions(encoded)).toEqual({ ab: 'xy', emoji: '\uD83D\uDE00' });
  });

  it('refuses a link longer than the limit with a message', () => {
    const request = {
      id: 'x',
      version: '1.0.0',
      options: { text: 'a'.repeat(MAX_LINK_LENGTH) },
    };

    expect(() =>
      buildAddToConsoleUrl('https://c.example.org', request)
    ).toThrow(LinkTooLongError);
    expect(() =>
      buildAddToConsoleUrl('https://c.example.org', request)
    ).toThrow(/too long to send to the console/);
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

    it('reads only the attributes that are manifest options', () => {
      expect(
        readOptions(snippet, 'carsharing-widget', [
          'language',
          'zoom',
          'hidden-flag',
          'unused',
        ])
      ).toEqual({
        language: 'en',
        zoom: '10',
        'hidden-flag': '',
      });
    });

    it('carries no attribute without manifest options', () => {
      expect(readOptions(snippet, 'carsharing-widget')).toEqual({});
      expect(readOptions(snippet, 'carsharing-widget', null)).toEqual({});
    });

    it('names an attribute by the manifest key it matches ignoring case', () => {
      const camelCase =
        '<map-widget stationtypes="a,b" zoom="3" onclick="x()"></map-widget>';

      expect(readOptions(camelCase, 'map-widget', ['stationTypes'])).toEqual({
        stationTypes: 'a,b',
      });
    });

    it('is null without the element', () => {
      expect(
        readOptions('<other-widget></other-widget>', 'map-widget')
      ).toBeNull();
      expect(readOptions('', 'map-widget')).toBeNull();
    });

    it('takes the tag name as a name, not as a selector', () => {
      const html =
        '<a-widget zoom="1"></a-widget><b-widget zoom="2"></b-widget>';

      expect(readOptions(html, 'b-widget, a-widget', ['zoom'])).toBeNull();
      expect(readOptions(html, 'b-widget', ['zoom'])).toEqual({ zoom: '2' });
    });

    it('parses the snippet without running or loading anything', () => {
      const ran = jest.fn();
      (window as any).ranFromSnippet = ran;
      const before = document.body.innerHTML;

      readOptions(
        '<img src="x" onerror="ranFromSnippet()"><script>ranFromSnippet()</script><map-widget zoom="1"></map-widget>',
        'map-widget',
        ['zoom']
      );

      expect(ran).not.toHaveBeenCalled();
      expect(document.body.innerHTML).toBe(before);
      delete (window as any).ranFromSnippet;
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

    it('takes the newest release, not the list order', () => {
      expect(
        resolveVersionTag('latest', [
          {
            versionTag: 'old',
            releaseTimestamp: '2026-01-01T00:00:00.000+00:00',
          },
          {
            versionTag: 'new',
            releaseTimestamp: '2026-02-01T00:00:00.000+00:00',
          },
        ])
      ).toBe('new');
    });

    it('breaks a tie of release times by the greatest version tag, as the API does', () => {
      const at = '2026-01-01T00:00:00.000+00:00';

      expect(
        resolveVersionTag('latest', [
          { versionTag: '1.0.0', releaseTimestamp: at },
          { versionTag: '1.0.1', releaseTimestamp: at },
          { versionTag: '1.0.0-rc', releaseTimestamp: at },
        ])
      ).toBe('1.0.1');
    });

    it('is null for latest without a version', () => {
      expect(
        resolveVersionTag('latest', [{ versionTag: 'latest' }])
      ).toBeNull();
    });
  });
});
