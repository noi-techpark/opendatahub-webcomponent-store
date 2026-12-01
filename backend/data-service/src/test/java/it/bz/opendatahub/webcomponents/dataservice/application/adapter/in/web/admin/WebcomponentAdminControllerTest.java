// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.admin;

import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentEntryWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.Webcomponent;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.CreateWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.DeleteWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ListWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RecalculateAllDistSizesUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RecalculateAllIntegritiesUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RefetchAllLighthouseMetricsUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ReplaceWebcomponentLogoUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.UpdateWebcomponentHiddenUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.UpdateWebcomponentUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebcomponentAdminControllerTest {
	private ListWebcomponentUseCase listWebcomponentUseCase;
	private UpdateWebcomponentHiddenUseCase updateWebcomponentHiddenUseCase;
	private RecalculateAllIntegritiesUseCase recalculateAllIntegritiesUseCase;
	private WebcomponentAdminController controller;

	@BeforeEach
	void setUp() {
		listWebcomponentUseCase = mock(ListWebcomponentUseCase.class);
		updateWebcomponentHiddenUseCase = mock(UpdateWebcomponentHiddenUseCase.class);
		recalculateAllIntegritiesUseCase = mock(RecalculateAllIntegritiesUseCase.class);

		controller = new WebcomponentAdminController(
			mock(UpdateWebcomponentUseCase.class),
			mock(DeleteWebcomponentUseCase.class),
			mock(CreateWebcomponentUseCase.class),
			mock(WebcomponentWebConverter.class),
			mock(RecalculateAllDistSizesUseCase.class),
			mock(ReplaceWebcomponentLogoUseCase.class),
			mock(RefetchAllLighthouseMetricsUseCase.class),
			updateWebcomponentHiddenUseCase,
			listWebcomponentUseCase,
			mock(WebcomponentEntryWebConverter.class),
			recalculateAllIntegritiesUseCase
		);
	}

	@Test
	void listIncludesHiddenWebcomponents() {
		when(listWebcomponentUseCase.listPagedAndFiltered(any(Pageable.class), any())).thenReturn(new PageImpl<>(List.of()));

		controller.listPagedAndFiltered(null, "", 0, 20);

		var filter = ArgumentCaptor.forClass(ListWebcomponentUseCase.WebcomponentFilter.class);
		verify(listWebcomponentUseCase).listPagedAndFiltered(any(Pageable.class), filter.capture());
		assertThat(filter.getValue().isIncludeHidden()).isTrue();
		assertThat(filter.getValue().getTags()).isEmpty();
	}

	@Test
	void recalculateIntegrityDelegatesToUseCase() {
		controller.recalculateAllIntegrities();

		verify(recalculateAllIntegritiesUseCase).recalculateAllIntegrities();
	}

	@Test
	void updateHiddenDelegatesToUseCase() {
		var request = new UpdateWebcomponentHiddenUseCase.WebcomponentHiddenUpdateRequest(true);
		when(updateWebcomponentHiddenUseCase.updateHidden("a", request)).thenReturn(new Webcomponent());

		controller.updateHidden("a", request);

		verify(updateWebcomponentHiddenUseCase).updateHidden("a", request);
	}
}
