<!--
SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>

SPDX-License-Identifier: AGPL-3.0-or-later
-->

<template>
  <div v-if="enabled" class="add-to-console">
    <a
      id="details-add-to-console"
      class="btn btn-primary"
      :class="{ disabled: !href }"
      :href="href || null"
      :aria-disabled="href ? null : 'true'"
      aria-describedby="add-to-console-note"
      :title="title"
      target="_blank"
      rel="noopener noreferrer"
    >
      Add to console
    </a>
    <small id="add-to-console-note" class="add-to-console-note d-block">
      <span
        v-if="link.reason"
        class="add-to-console-reason d-block font-weight-bold"
      >
        {{ link.reason }}
      </span>
      Runs in your Open Data Hub console as third-party code. You confirm it
      there.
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
        return { href: '', reason: '' };
      }

      const version = resolveVersionTag(versionTag, webcomponent.versions);
      const { tagName, options: schema } = configuration.configuration;
      const options = readOptions(
        snippet,
        tagName,
        (schema || []).map((option) => option.key)
      );
      if (!version) {
        return {
          href: '',
          reason: 'This webcomponent has no published version to add yet.',
        };
      }
      if (!options) {
        return {
          href: '',
          reason: `The embed code has no <${tagName}> element, so there is no configuration to add. Discard the changes to the code to add it.`,
        };
      }

      try {
        const href = buildAddToConsoleUrl(this.$env.CONSOLE_URL, {
          id: webcomponent.uuid,
          version,
          options,
        });
        return { href, reason: '' };
      } catch (e) {
        if (e instanceof LinkTooLongError) {
          return { href: '', reason: e.message };
        }
        throw e;
      }
    },
    href() {
      return this.link.href;
    },
    title() {
      return (
        this.link.reason ||
        `Sends this configuration to the console at ${this.$env.CONSOLE_URL}. You review it there before anything is added.`
      );
    },
  },
};
</script>

<style lang="scss" scoped>
.add-to-console-note {
  max-width: 36rem;
}
</style>
