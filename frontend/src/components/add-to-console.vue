<!--
SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>

SPDX-License-Identifier: AGPL-3.0-or-later
-->

<template>
  <a
    v-if="enabled && placement === 'rail'"
    id="rail-add-to-console"
    v-bind="anchor"
    class="
      bottom-bar-button
      d-flex
      justify-content-center
      align-items-center
      text-uppercase
    "
    :class="{ disabled: !href }"
    :aria-label="label"
  >
    <img :src="require('static/icons/ic_add.svg')" class="p-1" alt="" />
    <div class="bottom-bar-button-text p-1">{{ label }}</div>
  </a>
  <span v-else-if="enabled" class="add-to-console">
    <a
      id="details-add-to-console"
      v-bind="anchor"
      class="simple-btn btn btn-primary"
      :class="{ disabled: !href }"
      aria-describedby="add-to-console-hint"
    >
      {{ label }}
    </a>
    <small id="add-to-console-hint" class="add-to-console-hint d-block">
      <span
        v-if="link.reason"
        class="add-to-console-reason d-block font-weight-bold"
      >
        {{ link.reason }}
      </span>
      {{ hint }}
    </small>
  </span>
</template>

<script>
import {
  buildAddToConsoleUrl,
  LinkTooLongError,
  readOptions,
  resolveVersionTag,
} from '~/utils/console-link';

const HINT = 'Add this widget to your personal Open Data Hub console.';

// The action exists only when the build switched it on (WCS_ADD_TO_CONSOLE, see nuxt.config.js).
// One action, two places on the detail page: the Share section and the bottom rail.
export default {
  name: 'AddToConsole',
  props: {
    placement: {
      type: String,
      default: 'share',
      validator: (value) => ['share', 'rail'].includes(value),
    },
  },
  data() {
    return { label: 'Add to your console', hint: HINT };
  },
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
    anchor() {
      return {
        href: this.href || null,
        'aria-disabled': this.href ? null : 'true',
        title: this.link.reason || HINT,
        target: '_blank',
        rel: 'noopener noreferrer',
      };
    },
  },
};
</script>

<style lang="scss" scoped>
.add-to-console-hint {
  max-width: 36rem;
}

.bottom-bar-button.disabled {
  cursor: not-allowed;
}
</style>
