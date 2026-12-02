// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import { createLocalVue, mount } from '@vue/test-utils';
import Vuex from 'vuex';
import AddToConsole from '@/components/add-to-console';

const localVue = createLocalVue();
localVue.use(Vuex);

const UUID = 'cb25f9ff-de41-4d26-8b90-cf233c3a3b11';

function mountButton(env, webcomponentState = {}, placement = 'share') {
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

  return mount(AddToConsole, {
    localVue,
    store,
    propsData: { placement },
    mocks: { $env: env },
  });
}

function link(wrapper) {
  return new URL(wrapper.find('#details-add-to-console').attributes('href'));
}

describe('AddToConsole', () => {
  const on = {
    ADD_TO_CONSOLE: 'on',
    CONSOLE_URL: 'https://console.example.org',
  };

  it('shows an enabled button and the hint in the share section with the switch on', () => {
    const wrapper = mountButton(on);
    const anchor = wrapper.find('#details-add-to-console');

    expect(anchor.text()).toBe('Add to your console');
    expect(anchor.classes()).toEqual(['simple-btn', 'btn', 'btn-primary']);
    expect(anchor.attributes('aria-describedby')).toBe('add-to-console-hint');
    expect(wrapper.find('#add-to-console-hint').text()).toBe(
      'Add this widget to your personal Open Data Hub console.'
    );
    expect(wrapper.find('.add-to-console-reason').exists()).toBe(false);
  });

  it('is an icon and label item with the same link in the rail', () => {
    const share = mountButton(on);
    const rail = mountButton(on, {}, 'rail');
    const item = rail.find('#rail-add-to-console');

    expect(item.element.classList.contains('bottom-bar-button')).toBe(true);
    expect(item.find('img').exists()).toBe(true);
    expect(item.text()).toBe('Add to your console');
    expect(item.attributes('aria-label')).toBe('Add to your console');
    expect(item.attributes('title')).toBe(
      'Add this widget to your personal Open Data Hub console.'
    );
    expect(item.attributes('href')).toBe(
      share.find('#details-add-to-console').attributes('href')
    );
    expect(rail.find('#add-to-console-hint').exists()).toBe(false);
  });

  it('is disabled in the rail and says why in its title', () => {
    const item = mountButton(on, { snippet: '' }, 'rail').find(
      '#rail-add-to-console'
    );

    expect(item.attributes('href')).toBeUndefined();
    expect(item.attributes('aria-disabled')).toBe('true');
    expect(item.classes()).toContain('disabled');
    expect(item.attributes('title')).toMatch(/no <carsharing-widget> element/);
  });

  it('is absent with the switch off', () => {
    const wrapper = mountButton({ ADD_TO_CONSOLE: 'off', CONSOLE_URL: '' });

    expect(wrapper.find('#details-add-to-console').exists()).toBe(false);
    expect(wrapper.text()).toBe('');
    expect(
      mountButton({ ADD_TO_CONSOLE: 'off', CONSOLE_URL: '' }, {}, 'rail').html()
    ).toBe('');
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

  it('opens the console in the same tab, from the Share section and from the rail', () => {
    for (const [placement, id] of [
      ['share', '#details-add-to-console'],
      ['rail', '#rail-add-to-console'],
    ]) {
      const anchor = mountButton(on, {}, placement).find(id);

      expect(anchor.attributes('href')).toBeDefined();
      expect(anchor.attributes('target')).toBeUndefined();
    }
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
