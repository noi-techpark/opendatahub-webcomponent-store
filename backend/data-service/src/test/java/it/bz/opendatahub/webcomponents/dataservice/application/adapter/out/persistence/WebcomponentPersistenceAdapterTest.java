// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence;

import it.bz.opendatahub.webcomponents.common.data.model.WebcomponentModel;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence.converter.WebcomponentPersistenceConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence.repository.WebcomponentRepository;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence.repository.WebcomponentSearchRepository;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ListWebcomponentUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebcomponentPersistenceAdapterTest {
	private WebcomponentRepository webcomponentRepository;
	private WebcomponentSearchRepository webcomponentSearchRepository;
	private WebcomponentPersistenceAdapter adapter;

	@BeforeEach
	void setUp() {
		webcomponentRepository = mock(WebcomponentRepository.class);
		webcomponentSearchRepository = mock(WebcomponentSearchRepository.class);
		adapter = new WebcomponentPersistenceAdapter(webcomponentRepository, webcomponentSearchRepository, new WebcomponentPersistenceConverter());
	}

	private static WebcomponentModel model(String uuid, boolean hidden) {
		var model = new WebcomponentModel();
		model.setUuid(uuid);
		model.setHidden(hidden);
		return model;
	}

	@Test
	void getWebcomponentByIdStillServesHiddenWebcomponent() {
		when(webcomponentRepository.findById("a")).thenReturn(Optional.of(model("a", true)));

		var result = adapter.getWebcomponentById("a");

		assertThat(result.getUuid()).isEqualTo("a");
		assertThat(result.getHidden()).isTrue();
	}

	@Test
	void listVisibleAsksForVisibleOnly() {
		when(webcomponentRepository.findAllByDeletedFalseAndHiddenFalse()).thenReturn(List.of(model("a", false)));

		var result = adapter.listVisible();

		assertThat(result).extracting("uuid").containsExactly("a");
		verify(webcomponentRepository, never()).findAll();
	}

	@Test
	void listAllStillContainsHiddenWebcomponents() {
		when(webcomponentRepository.findAll()).thenReturn(List.of(model("a", false), model("b", true)));

		assertThat(adapter.listAll()).extracting("uuid").containsExactly("a", "b");
	}

	@Test
	void listPagedAndFilteredExcludesHiddenByDefault() {
		when(webcomponentSearchRepository.findBySearchTermAndTags(any(), any(), anyBoolean(), any())).thenReturn(new PageImpl<>(List.of()));

		var filter = new ListWebcomponentUseCase.WebcomponentFilter();
		filter.setSearchTerm("");
		filter.setTags(List.of());
		adapter.listPagedAndFiltered(PageRequest.of(0, 20), filter);

		verify(webcomponentSearchRepository).findBySearchTermAndTags(eq(""), eq(List.of()), eq(false), any());
	}

	@Test
	void listPagedAndFilteredIncludesHiddenWhenAsked() {
		when(webcomponentSearchRepository.findBySearchTermAndTags(any(), any(), anyBoolean(), any())).thenReturn(new PageImpl<>(List.of()));

		var filter = new ListWebcomponentUseCase.WebcomponentFilter();
		filter.setSearchTerm("");
		filter.setTags(List.of());
		filter.setIncludeHidden(true);
		adapter.listPagedAndFiltered(PageRequest.of(0, 20), filter);

		verify(webcomponentSearchRepository).findBySearchTermAndTags(eq(""), eq(List.of()), eq(true), any());
	}
}
