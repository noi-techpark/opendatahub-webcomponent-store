// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import validate from '../../src/static/validator/validator';
import Example from '../../src/static/wcs-manifest-example.json';

function withOption(option) {
  const manifest = JSON.parse(JSON.stringify(Example));
  manifest.configuration.options = [option];
  return JSON.stringify(manifest);
}

function errorsOf(option) {
  return validate(withOption(option)).errors;
}

function numberOption(options) {
  return { key: 'zoom', type: 'number', label: 'Zoom', options };
}

function selectOption(options) {
  return { key: 'mode', type: 'select', label: 'Mode', options };
}

describe('wcs-manifest validator', () => {
  it('accepts the example manifest', () => {
    expect(validate(JSON.stringify(Example)).errors).toBeNull();
  });

  describe('number option', () => {
    it('accepts a numeric default, bounds and step', () => {
      expect(
        errorsOf(numberOption({ default: 8, min: 0, max: 18, step: 1 }))
      ).toBeNull();
    });

    it('accepts the step any', () => {
      expect(errorsOf(numberOption({ default: 46.5, step: 'any' }))).toBeNull();
    });

    it('reports a string default without calling the type unknown', () => {
      const errors = errorsOf(numberOption({ default: '8' }));

      expect(errors).toEqual([
        expect.objectContaining({
          path: '.configuration.options[0].options.default',
          text: 'should be number',
        }),
      ]);
    });

    it('rejects a step that is neither a number nor any', () => {
      expect(errorsOf(numberOption({ step: 'fine' }))).not.toBeNull();
    });
  });

  describe('select default', () => {
    it('accepts an empty string listed in the values', () => {
      expect(
        errorsOf(selectOption({ values: ['', 'merged'], default: '' }))
      ).toBeNull();
    });

    it('rejects a default missing from the values', () => {
      const errors = errorsOf(
        selectOption({ values: ['open', 'collapsed'], default: 'hidden' })
      );

      expect(errors).toEqual([
        expect.objectContaining({
          path: '.configuration.options[0].options.default',
        }),
      ]);
    });
  });

  describe('multiselect default', () => {
    function multiselectOption(options) {
      return { key: 'source', type: 'multiselect', label: 'Source', options };
    }

    it('accepts a single listed value', () => {
      expect(
        errorsOf(multiselectOption({ values: ['a', 'b', 'c'], default: 'b' }))
      ).toBeNull();
    });

    it('accepts a list of listed values', () => {
      expect(
        errorsOf(
          multiselectOption({ values: ['a', 'b', 'c'], default: ['a', 'c'] })
        )
      ).toBeNull();
    });

    it('rejects a list with a value missing from the values', () => {
      const errors = errorsOf(
        multiselectOption({ values: ['a', 'b'], default: ['a', 'x'] })
      );

      expect(errors).toEqual([
        expect.objectContaining({
          path: '.configuration.options[0].options.default',
        }),
      ]);
    });

    it('rejects an empty list', () => {
      expect(
        errorsOf(multiselectOption({ values: ['a', 'b'], default: [] }))
      ).not.toBeNull();
    });
  });

  it('rejects a list default on a single select', () => {
    expect(
      errorsOf(selectOption({ values: ['a', 'b'], default: ['a'] }))
    ).not.toBeNull();
  });

  it('still rejects an unknown option type', () => {
    expect(
      errorsOf({ key: 'x', type: 'date', label: 'X', options: {} })
    ).not.toBeNull();
  });
});
