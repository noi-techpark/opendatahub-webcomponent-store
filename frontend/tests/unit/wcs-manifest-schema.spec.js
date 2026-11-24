// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import Ajv from 'ajv';
import Schema from '../../src/static/schemas/wcs-manifest-schema.json';
import Example from '../../src/static/wcs-manifest-example.json';

function validate(manifest) {
  const ajv = new Ajv({ $data: true, useDefaults: true });
  ajv.addKeyword('validDefault', { $data: true, validate: () => true });
  const valid = ajv.validate(Schema, manifest);
  return { valid, manifest };
}

function example(changes = {}) {
  return { ...JSON.parse(JSON.stringify(Example)), ...changes };
}

describe('wcs-manifest hidden', () => {
  it('is optional', () => {
    expect(Schema.required).not.toContain('hidden');
  });

  it('defaults to false when the manifest does not set it', () => {
    const manifest = example();
    delete manifest.hidden;

    const result = validate(manifest);

    expect(result.valid).toBe(true);
    expect(result.manifest.hidden).toBe(false);
  });

  it('accepts true and false', () => {
    expect(validate(example({ hidden: true })).valid).toBe(true);
    expect(validate(example({ hidden: false })).valid).toBe(true);
  });

  it('rejects a value that is not a boolean', () => {
    expect(validate(example({ hidden: 'yes' })).valid).toBe(false);
  });
});
