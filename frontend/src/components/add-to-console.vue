<!--
SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>

SPDX-License-Identifier: AGPL-3.0-or-later
-->

<template>
  <div v-if="enabled" class="add-to-console mt-3">
    <a
      id="details-add-to-console"
      class="simple-btn btn btn-outline-primary"
      :class="{ disabled: !href }"
      :href="href || null"
      :aria-disabled="href ? null : 'true'"
      :title="title"
      target="_blank"
      rel="noopener noreferrer"
    >
      Add to console
    </a>
    <small class="add-to-console-risk text-danger ml-2">
      Risky: third-party script
    </small>
    <small v-if="link.error" class="add-to-console-error text-danger d-block">
      {{ link.error }}
    </small>
  </div>
</template>

<script>
import {
  buildAddToConsoleUrl,
  LinkTooLongError,
  readOptions,
  resolveVersionTag,
} from '~/utils/console-link';

// The button exists only when the build switched it on (WCS_ADD_TO_CONSOLE, see nuxt.config.js).
export default {
  name: 'AddToConsole',
  computed: {
    enabled() {
      return this.$env.ADD_TO_CONSOLE === 'on' && !!this.$env.CONSOLE_URL;
    },
    state() {
      return this.$store.state.webcomponent;
    },
    link() {
      const { webcomponent, configuration, versionTag, snippet } = this.state;
      if (!this.enabled || !webcomponent || !configuration) {
        return { href: '', error: '' };
      }

      const version = resolveVersionTag(versionTag, webcomponent.versions);
      const { tagName, options: schema } = configuration.configuration;
      const options = readOptions(
        snippet,
        tagName,
        (schema || []).map((option) => option.key)
      );
      if (!version || !options) {
        return { href: '', error: '' };
      }

      try {
        const href = buildAddToConsoleUrl(this.$env.CONSOLE_URL, {
          id: webcomponent.uuid,
          version,
          options,
        });
        return { href, error: '' };
      } catch (e) {
        if (e instanceof LinkTooLongError) {
          return { href: '', error: e.message };
        }
        throw e;
      }
    },
    href() {
      return this.link.href;
    },
    title() {
      return (
        this.link.error ||
        `Sends this configuration to the console at ${this.$env.CONSOLE_URL}. You review it there before anything is added.`
      );
    },
  },
};
</script>
