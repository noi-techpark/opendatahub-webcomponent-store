// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import { addToConsoleSettings } from '../../config/add-to-console';

describe('add to console settings', () => {
  it('is off by default and carries no console url', () => {
    expect(addToConsoleSettings({})).toEqual({ mode: 'off', consoleUrl: '' });
  });

  it('ignores the console url while off', () => {
    const env = {
      WCS_ADD_TO_CONSOLE: 'off',
      WCS_CONSOLE_URL: 'https://console.example.org',
    };

    expect(addToConsoleSettings(env)).toEqual({ mode: 'off', consoleUrl: '' });
  });

  it('is on with a console url, without trailing slash', () => {
    const env = {
      WCS_ADD_TO_CONSOLE: 'on',
      WCS_CONSOLE_URL: 'https://console.example.org/',
    };

    expect(addToConsoleSettings(env)).toEqual({
      mode: 'on',
      consoleUrl: 'https://console.example.org',
    });
  });

  it('keeps a path prefix of the console', () => {
    const env = {
      WCS_ADD_TO_CONSOLE: 'on',
      WCS_CONSOLE_URL: 'https://example.org/console/',
    };

    expect(addToConsoleSettings(env).consoleUrl).toBe(
      'https://example.org/console'
    );
  });

  it.each([
    [{ WCS_ADD_TO_CONSOLE: 'on' }, /WCS_CONSOLE_URL is required/],
    [
      { WCS_ADD_TO_CONSOLE: 'on', WCS_CONSOLE_URL: '  ' },
      /WCS_CONSOLE_URL is required/,
    ],
    [
      { WCS_ADD_TO_CONSOLE: 'on', WCS_CONSOLE_URL: 'console' },
      /not a valid URL/,
    ],
    [
      { WCS_ADD_TO_CONSOLE: 'on', WCS_CONSOLE_URL: 'javascript:alert(1)' },
      /http\(s\)/,
    ],
    [{ WCS_ADD_TO_CONSOLE: 'yes' }, /must be "off" or "on"/],
  ])('fails the build for %j', (env, message) => {
    expect(() => addToConsoleSettings(env)).toThrow(message);
  });
});
