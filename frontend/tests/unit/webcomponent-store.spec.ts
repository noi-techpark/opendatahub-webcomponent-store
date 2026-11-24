// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  actions,
  mutations,
  state as initialState,
} from '~/store/webcomponent';
import { initializeApi } from '~/utils/api-accessor';

const version = { versionTag: 'abc12345' };

function webcomponent(hidden: boolean) {
  return { uuid: 'wc-1', hidden, versions: [{ ...version }] };
}

function load(getOneById: jest.Mock, getConfigById: jest.Mock) {
  initializeApi({ webcomponent: { getOneById, getConfigById } } as any);

  const commit = jest.fn();
  const run = (state = initialState()) => {
    commit.mockImplementation((name, payload) =>
      (mutations as any)[name](state, payload)
    );
    return (actions as any).loadWebcomponent(
      { commit, state },
      { uuid: 'wc-1', version: 'latest' }
    );
  };

  return { commit, run };
}

describe('webcomponent store', () => {
  it('loads a webcomponent that is not hidden', async () => {
    const getOneById = jest.fn().mockResolvedValue(webcomponent(false));
    const getConfigById = jest.fn().mockResolvedValue({});
    const { commit, run } = load(getOneById, getConfigById);

    await run();

    expect(commit).toHaveBeenCalledWith(
      'SET_WEBCOMPONENT',
      expect.objectContaining({ uuid: 'wc-1' })
    );
    expect(getConfigById).toHaveBeenCalled();
  });

  it('shows no page for a hidden webcomponent', async () => {
    const getOneById = jest.fn().mockResolvedValue(webcomponent(true));
    const getConfigById = jest.fn();
    const { commit, run } = load(getOneById, getConfigById);

    await expect(run()).rejects.toThrow('Webcomponent not found');

    expect(getConfigById).not.toHaveBeenCalled();
    expect(commit).toHaveBeenCalledWith('SET_WEBCOMPONENT', null);
    expect(commit).not.toHaveBeenCalledWith(
      'SET_WEBCOMPONENT',
      expect.objectContaining({ uuid: 'wc-1' })
    );
  });

  it('forgets the previously shown webcomponent when the requested one is hidden', async () => {
    const getOneById = jest.fn().mockResolvedValue(webcomponent(true));
    const { commit, run } = load(getOneById, jest.fn());
    const shown = {
      ...initialState(),
      webcomponent: webcomponent(false) as any,
    };

    await expect(run(shown)).rejects.toThrow();

    expect(commit).toHaveBeenCalledWith('SET_WEBCOMPONENT', null);
    expect(commit).toHaveBeenCalledWith('SET_CONFIGURATION', null);
    expect(commit).toHaveBeenCalledWith('SET_VERSION_TAG', null);
  });
});
