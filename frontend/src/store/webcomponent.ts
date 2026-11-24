// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import { ActionTree, GetterTree, MutationTree } from 'vuex';
import { WebcomponentModel } from '../domain/model/WebcomponentModel';
import { WebcomponentConfigurationModel } from '../domain/model/WebcomponentConfigurationModel';
import { $api } from '~/utils/api-accessor';
import { WebcomponentVersionModel } from '~/domain/model/WebcomponentVersionModel';

export const state = () => ({
  webcomponent: null as WebcomponentModel,
  configuration: null as WebcomponentConfigurationModel,
  versionTag: null as string,
  snippetFromTool: '',
  snippet: '',
  editMode: true,
});

export type RootState = ReturnType<typeof state>;

export const getters: GetterTree<RootState, RootState> = {
  currentVersionData(state): WebcomponentVersionModel {
    if (state.webcomponent) {
      return state.webcomponent.versions.find((v) => {
        return v.versionTag === state.versionTag;
      });
    }
    return null;
  },
  transportString(state): string {
    if (!state.webcomponent || !state.configuration) {
      return '';
    }

    return toTransport(state.snippet);
  },
  externalPreviewBaseUrl(state): string {
    if (!state.webcomponent || !state.configuration) {
      return '';
    }
    return '/preview/' + state.webcomponent.uuid + '/' + state.versionTag;
  },
  externalPreviewUrl(state): string {
    if (!state.webcomponent || !state.configuration) {
      return '';
    }
    return (
      '/preview/' +
      state.webcomponent.uuid +
      '/' +
      state.versionTag +
      '?attribs=' +
      toTransport(state.snippet)
    );
  },
};

export const mutations: MutationTree<RootState> = {
  SET_WEBCOMPONENT: (state, webcomponent: WebcomponentModel) => {
    state.webcomponent = webcomponent;
  },
  SET_CONFIGURATION: (state, config: WebcomponentConfigurationModel) => {
    state.configuration = config;
  },
  SET_VERSION_TAG: (state, version: string) => {
    state.versionTag = version;
  },
  SET_SNIPPET_FROM_TOOL: (state, snipp: string) => {
    state.snippetFromTool =
      snipp + '\n' + getDistIncludes(state.configuration).join('\n');

    if (!state.editMode || !state.snippet) {
      state.snippet = state.snippetFromTool;
    }
  },
  SET_SNIPPET_FROM_EDITOR: (state, snipp: string) => {
    state.snippet = snipp;
  },
  SET_EDIT_MODE: (state, editMode: boolean) => {
    state.editMode = editMode;
    if (!editMode || !state.snippet) {
      state.snippet = state.snippetFromTool;
    }
  },
};

export const actions: ActionTree<RootState, RootState> = {
  async loadWebcomponent({ commit, state }, { uuid, version }) {
    let fullReset = false;

    // set uuid to real webcomp uuid, to be able to use short names
    const webcomponent = await $api.webcomponent.getOneById(uuid);

    // the API still serves hidden webcomponents for pages that load them; the store shows no page for them
    if (webcomponent.hidden) {
      commit('SET_WEBCOMPONENT', null);
      commit('SET_CONFIGURATION', null);
      commit('SET_VERSION_TAG', null);
      throw new Error('Webcomponent not found');
    }

    uuid = webcomponent.uuid;

    if (!state.webcomponent || state.webcomponent.uuid !== uuid) {
      commit('SET_WEBCOMPONENT', null);
      commit('SET_CONFIGURATION', null);
      commit('SET_VERSION_TAG', null);

      fullReset = true;

      const latestVersion = { ...webcomponent.versions[0] };
      latestVersion.versionTag = 'latest';
      webcomponent.versions.unshift(latestVersion);
      commit('SET_WEBCOMPONENT', webcomponent);
    }

    let selectedVersion = null;
    state.webcomponent.versions.forEach((entry) => {
      if (entry.versionTag === version) {
        selectedVersion = version;
      }
    });

    if (!selectedVersion) {
      selectedVersion = state.webcomponent.versions[0].versionTag;
    }

    const oldVersion = state.versionTag;

    commit('SET_VERSION_TAG', selectedVersion);

    if (oldVersion !== selectedVersion) {
      fullReset = true;
    }

    if (fullReset) {
      commit('SET_SNIPPET_FROM_TOOL', '');
      commit('SET_SNIPPET_FROM_EDITOR', '');
    }

    if (oldVersion !== selectedVersion) {
      const config = await $api.webcomponent.getConfigById(
        uuid,
        selectedVersion
      );
      commit('SET_CONFIGURATION', config);
    }
  },
  restoreSnippet({ commit, state }, attribs: string) {
    commit(
      'SET_SNIPPET_FROM_EDITOR',
      fromTransport(attribs) +
        '\n' +
        getDistIncludes(state.configuration).join('\n')
    );
  },
  resetSnippet({ commit, state }) {
    commit('SET_SNIPPET_FROM_EDITOR', state.snippetFromTool);
  },
};

function toTransport(snippet: string): string {
  const result = stripScripts(snippet);
  if (result) {
    return encodeURIComponent(btoa(result));
  }
  return '';
}

function stripScripts(s: string): string {
  let div = document.createElement('div');
  div.innerHTML = s;
  let scripts = div.getElementsByTagName('script');
  let i = scripts.length;
  while (i--) {
    scripts[i].parentNode.removeChild(scripts[i]);
  }
  return div.innerHTML;
}

function fromTransport(transport: string) {
  return atob(decodeURIComponent(transport));
}

function getDistIncludes(
  config: WebcomponentConfigurationModel
): Array<string> {
  const scripts = [];

  if (!config) {
    return [];
  }

  // Wait until the async loadData method has finished
  // eslint-disable-next-line no-prototype-builtins
  if (config.hasOwnProperty('dist')) {
    if (
      // eslint-disable-next-line no-prototype-builtins
      config.dist.hasOwnProperty('scripts') &&
      config.dist.scripts.length > 0
    ) {
      config.dist.scripts.forEach((item) => {
        let parameter = item.parameter;
        if (parameter) {
          parameter = parameter + ' ';
        }
        scripts.push(
          '<script ' +
            parameter +
            'src="' +
            config.deliveryBaseUrl +
            '/' +
            config.dist.basePath +
            '/' +
            item.file +
            '"></scr' +
            'ipt>'
        );
      });
    } else {
      config.dist.files.forEach((item) => {
        scripts.push(
          '<script src="' +
            config.deliveryBaseUrl +
            '/' +
            config.dist.basePath +
            '/' +
            item +
            '"></scr' +
            'ipt>'
        );
      });
    }
  }

  return scripts;
}
