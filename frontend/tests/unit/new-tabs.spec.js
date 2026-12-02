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

// Links open in the same tab. A new tab stays where it is the point: the
// fullscreen preview's "open in new tab" and Add to your console, which opens
// the console beside the store.
const allowed = new Set([
  'components/add-to-console.vue',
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
