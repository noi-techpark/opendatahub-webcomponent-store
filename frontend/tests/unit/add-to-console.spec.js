// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import { createLocalVue, mount } from '@vue/test-utils';
import Vuex from 'vuex';
import AddToConsole from '@/components/add-to-console';

const localVue = createLocalVue();
localVue.use(Vuex);

const UUID = 'cb25f9ff-de41-4d26-8b90-cf233c3a3b11';

function mountButton(env, webcomponentState = {}) {
  const store = new Vuex.Store({
    modules: {
      webcomponent: {
        namespaced: true,
        state: {
          webcomponent: {
            uuid: UUID,
            versions: [{ versionTag: 'latest' }, { versionTag: 'c577cd12' }],
          },
          configuration: {
            configuration: {
              tagName: 'carsharing-widget',
              options: [{ key: 'language' }, { key: 'zoom' }],
            },
          },
          versionTag: 'latest',
          snippet:
            '<carsharing-widget language="it" zoom="12"></carsharing-widget>\n' +
            '<script src="https://cdn.example.org/dist/x.js"></script>',
          ...webcomponentState,
        },
      },
    },
  });

  return mount(AddToConsole, { localVue, store, mocks: { $env: env } });
}

function link(wrapper) {
  return new URL(wrapper.find('#details-add-to-console').attributes('href'));
}

describe('AddToConsole', () => {
  const on = {
    ADD_TO_CONSOLE: 'on',
    CONSOLE_URL: 'https://console.example.org',
  };

  it('shows an enabled primary button and the note on what it does with the switch on', () => {
    const wrapper = mountButton(on);
    const anchor = wrapper.find('#details-add-to-console');

    expect(anchor.text()).toBe('Add to console');
    expect(anchor.classes()).toEqual(['btn', 'btn-primary']);
    expect(anchor.attributes('aria-describedby')).toBe('add-to-console-note');
    expect(
      wrapper.find('#add-to-console-note').text().replace(/\s+/g, ' ')
    ).toBe(
      'Runs in your Open Data Hub console as third-party code. You confirm it there.'
    );
    expect(wrapper.find('.add-to-console-reason').exists()).toBe(false);
  });

  it('is absent with the switch off', () => {
    const wrapper = mountButton({ ADD_TO_CONSOLE: 'off', CONSOLE_URL: '' });

    expect(wrapper.find('#details-add-to-console').exists()).toBe(false);
    expect(wrapper.text()).toBe('');
  });

  it('is absent when the switch is on but the console url is missing', () => {
    const wrapper = mountButton({ ADD_TO_CONSOLE: 'on', CONSOLE_URL: '' });

    expect(wrapper.find('#details-add-to-console').exists()).toBe(false);
  });

  it('links to the console with the uuid, the pinned version and the options', () => {
    const url = link(mountButton(on));

    expect(url.origin + url.pathname).toBe('https://console.example.org/add');
    expect(url.searchParams.get('v')).toBe('1');
    expect(url.searchParams.get('source')).toBe('store');
    expect(url.searchParams.get('id')).toBe(UUID);
    expect(url.searchParams.get('version')).toBe('c577cd12');

    const options = url.searchParams
      .get('options')
      .replace(/-/g, '+')
      .replace(/_/g, '/');
    expect(JSON.parse(atob(options))).toEqual({ language: 'it', zoom: '12' });
  });

  it('carries a concrete selected version as it is', () => {
    const url = link(mountButton(on, { versionTag: '2a5608ad' }));

    expect(url.searchParams.get('version')).toBe('2a5608ad');
  });

  it('opens the console in a new tab without handing over the opener', () => {
    const anchor = mountButton(on).find('#details-add-to-console');

    expect(anchor.attributes('target')).toBe('_blank');
    expect(anchor.attributes('rel')).toBe('noopener noreferrer');
  });

  it('is disabled and says why while the snippet has no webcomponent element', () => {
    const wrapper = mountButton(on, { snippet: '' });
    const anchor = wrapper.find('#details-add-to-console');

    expect(anchor.attributes('href')).toBeUndefined();
    expect(anchor.attributes('aria-disabled')).toBe('true');
    expect(anchor.classes()).toContain('disabled');
    expect(wrapper.find('.add-to-console-reason').text()).toMatch(
      /no <carsharing-widget> element/
    );
  });

  it('is disabled and says why when the webcomponent has no published version', () => {
    const wrapper = mountButton(on, {
      webcomponent: { uuid: UUID, versions: [{ versionTag: 'latest' }] },
    });

    expect(
      wrapper.find('#details-add-to-console').attributes('href')
    ).toBeUndefined();
    expect(wrapper.find('.add-to-console-reason').text()).toMatch(
      /no published version/
    );
  });

  it('carries only the attributes that are manifest options', () => {
    const url = link(
      mountButton(on, {
        snippet:
          '<carsharing-widget language="it" style="x" onclick="y()"></carsharing-widget>',
      })
    );
    const options = url.searchParams
      .get('options')
      .replace(/-/g, '+')
      .replace(/_/g, '/');

    expect(JSON.parse(atob(options))).toEqual({ language: 'it' });
  });

  it('works for a configuration without options', () => {
    const url = link(
      mountButton(on, {
        configuration: { configuration: { tagName: 'carsharing-widget' } },
      })
    );

    expect(url.searchParams.get('version')).toBe('c577cd12');
  });

  it('says why there is no link when the configuration is too long', () => {
    const wrapper = mountButton(on, {
      snippet: `<carsharing-widget language="${'x'.repeat(
        9000
      )}"></carsharing-widget>`,
    });
    const anchor = wrapper.find('#details-add-to-console');

    expect(anchor.attributes('href')).toBeUndefined();
    expect(anchor.attributes('title')).toMatch(
      /too long to send to the console/
    );
    expect(wrapper.find('.add-to-console-reason').text()).toMatch(
      /too long to send to the console/
    );
  });
});
