// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web;

import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentDescriptorWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentEntryWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.rest.WebcomponentDescriptorRest;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.rest.WebcomponentEntryRest;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.rest.WebcomponentRest;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.Webcomponent;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentDescriptor;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.CreateCodingSandboxUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentConfigurationUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentDescriptorUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentLogoUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ListWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.service.LogoThumbnailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebcomponentControllerTest {
	private GetWebcomponentUseCase getWebcomponentUseCase;
	private ListWebcomponentUseCase listWebcomponentUseCase;
	private WebcomponentWebConverter webcomponentWebConverter;
	private WebcomponentEntryWebConverter webcomponentEntryWebConverter;
	private GetWebcomponentDescriptorUseCase getWebcomponentDescriptorUseCase;
	private WebcomponentDescriptorWebConverter webcomponentDescriptorWebConverter;
	private WebcomponentController controller;

	@BeforeEach
	void setUp() {
		getWebcomponentUseCase = mock(GetWebcomponentUseCase.class);
		listWebcomponentUseCase = mock(ListWebcomponentUseCase.class);
		webcomponentWebConverter = mock(WebcomponentWebConverter.class);
		webcomponentEntryWebConverter = mock(WebcomponentEntryWebConverter.class);
		getWebcomponentDescriptorUseCase = mock(GetWebcomponentDescriptorUseCase.class);
		webcomponentDescriptorWebConverter = mock(WebcomponentDescriptorWebConverter.class);

		controller = new WebcomponentController(
			getWebcomponentUseCase,
			listWebcomponentUseCase,
			mock(GetWebcomponentConfigurationUseCase.class),
			mock(GetWebcomponentLogoUseCase.class),
			webcomponentWebConverter,
			webcomponentEntryWebConverter,
			mock(CreateCodingSandboxUseCase.class),
			mock(LogoThumbnailService.class),
			getWebcomponentDescriptorUseCase,
			webcomponentDescriptorWebConverter
		);
	}

	@Test
	void listNeverAsksForHiddenWebcomponents() {
		when(listWebcomponentUseCase.listPagedAndFiltered(any(Pageable.class), any())).thenReturn(new PageImpl<>(List.of()));

		controller.listPagedAndFiltered(new String[]{"map"}, "term", 0, 20, false);

		var filter = ArgumentCaptor.forClass(ListWebcomponentUseCase.WebcomponentFilter.class);
		verify(listWebcomponentUseCase).listPagedAndFiltered(any(Pageable.class), filter.capture());
		assertThat(filter.getValue().isIncludeHidden()).isFalse();
	}

	@Test
	void listPassesPagingAndTotalThrough() {
		var visible = new Webcomponent();
		var page = new PageImpl<>(List.of(visible), PageRequest.of(1, 1), 3);
		when(listWebcomponentUseCase.listPagedAndFiltered(any(Pageable.class), any())).thenReturn(page);
		var entryPage = new PageImpl<>(List.of(new WebcomponentEntryRest()), page.getPageable(), 3);
		when(webcomponentEntryWebConverter.convert(page)).thenReturn(entryPage);

		var result = controller.listPagedAndFiltered(null, "", 1, 1, false);

		assertThat(result.getTotalElements()).isEqualTo(3);
	}

	@Test
	void getOneServesHiddenWebcomponent() {
		var hidden = new Webcomponent();
		hidden.setUuid("h");
		hidden.setHidden(true);
		var rest = new WebcomponentRest();
		rest.setUuid("h");
		rest.setHidden(true);
		when(getWebcomponentUseCase.getWebcomponentById("h")).thenReturn(hidden);
		when(webcomponentWebConverter.convert(hidden)).thenReturn(rest);

		assertThat(controller.getOne("h").getHidden()).isTrue();
	}

	private static WebcomponentDescriptor descriptorWithIntegrity(String... integrity) {
		var descriptor = new WebcomponentDescriptor();
		descriptor.setScripts(java.util.Arrays.stream(integrity).map(value -> {
			var script = new WebcomponentDescriptor.Script();
			script.setIntegrity(value);
			return script;
		}).toList());
		return descriptor;
	}

	@Test
	void descriptorOfTheNewestVersionIsConvertedAndCachedBriefly() {
		var descriptor = descriptorWithIntegrity("sha384-a");
		var rest = new WebcomponentDescriptorRest();
		when(getWebcomponentDescriptorUseCase.getDescriptor("short")).thenReturn(descriptor);
		when(webcomponentDescriptorWebConverter.convert(descriptor)).thenReturn(rest);

		var response = controller.getDescriptor("short");

		assertThat(response.getBody()).isSameAs(rest);
		assertThat(response.getHeaders().getCacheControl()).isEqualTo("max-age=300, must-revalidate, public");
	}

	@Test
	void descriptorOfAVersionWithAllIntegrityIsCachedAsImmutable() {
		var descriptor = descriptorWithIntegrity("sha384-a", "sha384-b");
		var rest = new WebcomponentDescriptorRest();
		when(getWebcomponentDescriptorUseCase.getDescriptor("short", "1.0.0")).thenReturn(descriptor);
		when(webcomponentDescriptorWebConverter.convert(descriptor)).thenReturn(rest);

		var response = controller.getDescriptorForVersion("short", "1.0.0");

		assertThat(response.getBody()).isSameAs(rest);
		assertThat(response.getHeaders().getCacheControl()).isEqualTo("max-age=86400, public, immutable");
	}

	@Test
	void descriptorOfAVersionWithAMissingIntegrityIsCachedBriefly() {
		var descriptor = descriptorWithIntegrity("sha384-a", null);
		when(getWebcomponentDescriptorUseCase.getDescriptor("short", "1.0.0")).thenReturn(descriptor);

		assertThat(controller.getDescriptorForVersion("short", "1.0.0").getHeaders().getCacheControl()).isEqualTo("max-age=300, must-revalidate, public");
	}
}
