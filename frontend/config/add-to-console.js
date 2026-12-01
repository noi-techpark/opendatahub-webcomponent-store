// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

const MODES = ['off', 'on'];

// Build-time settings of the "Add to console" button. The static build bakes them in,
// so a bad combination fails the build instead of shipping a dead or half-working button.
function addToConsoleSettings(env) {
  const mode = (env.WCS_ADD_TO_CONSOLE || 'off').trim().toLowerCase();

  if (!MODES.includes(mode)) {
    throw new Error(
      `WCS_ADD_TO_CONSOLE must be "off" or "on", got "${env.WCS_ADD_TO_CONSOLE}"`
    );
  }

  if (mode === 'off') {
    return { mode, consoleUrl: '' };
  }

  return { mode, consoleUrl: parseConsoleUrl(env.WCS_CONSOLE_URL) };
}

function parseConsoleUrl(value) {
  if (!value || !value.trim()) {
    throw new Error(
      'WCS_CONSOLE_URL is required when WCS_ADD_TO_CONSOLE is "on"'
    );
  }

  let url;
  try {
    url = new URL(value.trim());
  } catch (e) {
    throw new Error(`WCS_CONSOLE_URL is not a valid URL: "${value}"`);
  }

  if (url.protocol !== 'https:' && url.protocol !== 'http:') {
    throw new Error(`WCS_CONSOLE_URL must be an http(s) URL: "${value}"`);
  }

  return url.href.replace(/\/+$/, '');
}

module.exports = { addToConsoleSettings };
