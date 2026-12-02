// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

const { readdirSync, readFileSync, statSync } = require('fs');
const { join } = require('path');

const root = join(__dirname, '../../src');

function sources(dir) {
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    if (statSync(path).isDirectory())
      return name === 'static' ? [] : sources(path);
    return /\.(vue|ts|js)$/.test(path) ? [path] : [];
  });
}

// Links open in the same tab. A file here keeps a new tab the user approved.
const allowed = new Set([
  // The fullscreen preview's "open in new tab" is a new tab by its name
  'components/detail-bottom-bar.vue',
]);

describe('new tabs', () => {
  it('open only where the allowlist says', () => {
    const offenders = sources(root)
      .map((path) => path.slice(root.length + 1))
      .filter(
        (path) =>
          !allowed.has(path) &&
          /_blank|window\.open\(/.test(readFileSync(join(root, path), 'utf8'))
      );
    expect(offenders).toEqual([]);
  });
});
