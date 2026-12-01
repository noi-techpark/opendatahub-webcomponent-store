// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.config;

import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.WebcomponentController;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.admin.WebcomponentAdminController;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentDescriptorWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentEntryWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.adapter.in.web.converter.WebcomponentWebConverter;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.CreateCodingSandboxUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.CreateWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.DeleteWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentConfigurationUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentDescriptor;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentDescriptorUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentLogoUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ListWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RecalculateAllDistSizesUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RecalculateAllIntegritiesUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RefetchAllLighthouseMetricsUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ReplaceWebcomponentLogoUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.UpdateWebcomponentHiddenUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.UpdateWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.service.LogoThumbnailService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the real security chain in front of the real controllers, with their use cases mocked.
 */
@SpringJUnitWebConfig(SecurityConfigTest.Config.class)
@TestPropertySource(properties = {
	"keycloak.auth-server-url=http://localhost:1/auth",
	"keycloak.realm=test"
})
class SecurityConfigTest {

	@Configuration
	@EnableWebMvc
	@EnableWebSecurity
	@Import(SecurityConfig.class)
	static class Config {
		@Bean
		WebcomponentController webcomponentController() {
			var listUseCase = mock(ListWebcomponentUseCase.class);
			when(listUseCase.listPagedAndFiltered(any(), any())).thenReturn(new PageImpl<>(List.of()));
			var descriptorUseCase = mock(GetWebcomponentDescriptorUseCase.class);
			when(descriptorUseCase.getDescriptor(any())).thenReturn(new WebcomponentDescriptor());
			when(descriptorUseCase.getDescriptor(any(), any())).thenReturn(new WebcomponentDescriptor());

			return new WebcomponentController(
				mock(GetWebcomponentUseCase.class),
				listUseCase,
				mock(GetWebcomponentConfigurationUseCase.class),
				mock(GetWebcomponentLogoUseCase.class),
				mock(WebcomponentWebConverter.class),
				mock(WebcomponentEntryWebConverter.class),
				mock(CreateCodingSandboxUseCase.class),
				mock(LogoThumbnailService.class),
				descriptorUseCase,
				mock(WebcomponentDescriptorWebConverter.class)
			);
		}

		@Bean
		WebcomponentAdminController webcomponentAdminController() {
			return new WebcomponentAdminController(
				mock(UpdateWebcomponentUseCase.class),
				mock(DeleteWebcomponentUseCase.class),
				mock(CreateWebcomponentUseCase.class),
				mock(WebcomponentWebConverter.class),
				mock(RecalculateAllDistSizesUseCase.class),
				mock(ReplaceWebcomponentLogoUseCase.class),
				mock(RefetchAllLighthouseMetricsUseCase.class),
				mock(UpdateWebcomponentHiddenUseCase.class),
				mock(ListWebcomponentUseCase.class),
				mock(WebcomponentEntryWebConverter.class),
				mock(RecalculateAllIntegritiesUseCase.class)
			);
		}
	}

	@Autowired
	private WebApplicationContext context;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context)
			.addFilters(context.getBean("springSecurityFilterChain", Filter.class))
			.build();
	}

	@Test
	void publicListIsOpen() throws Exception {
		mockMvc.perform(get("/webcomponent")).andExpect(status().isOk());
	}

	@Test
	void publicDescriptorIsOpen() throws Exception {
		mockMvc.perform(get("/webcomponent/some-uuid/descriptor")).andExpect(status().isOk());
		mockMvc.perform(get("/webcomponent/some-uuid/descriptor/1.0.0")).andExpect(status().isOk());
	}

	@Test
	void anonymousIntegrityBackfillIsUnauthorized() throws Exception {
		mockMvc.perform(patch("/admin/webcomponent/recalculate-integrity")).andExpect(status().isUnauthorized());
	}

	@Test
	void anonymousAdminListIsUnauthorized() throws Exception {
		mockMvc.perform(get("/admin/webcomponent")).andExpect(status().isUnauthorized());
	}

	@Test
	void anonymousHiddenUpdateIsUnauthorized() throws Exception {
		mockMvc.perform(patch("/admin/webcomponent/some-uuid/hidden")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"hidden\": true}"))
			.andExpect(status().isUnauthorized());
	}
}
