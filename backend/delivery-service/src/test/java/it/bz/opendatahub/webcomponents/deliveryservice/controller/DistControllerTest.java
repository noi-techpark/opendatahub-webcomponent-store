// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.deliveryservice.controller;

import it.bz.opendatahub.webcomponents.deliveryservice.data.DistFile;
import it.bz.opendatahub.webcomponents.deliveryservice.exception.controller.ExceptionHandlerController;
import it.bz.opendatahub.webcomponents.deliveryservice.repository.WebcomponentRepository;
import it.bz.opendatahub.webcomponents.deliveryservice.repository.WorkspaceRepository;
import it.bz.opendatahub.webcomponents.deliveryservice.service.DistService;
import it.bz.opendatahub.webcomponents.deliveryservice.service.impl.DistServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DistControllerTest {
	private static final byte[] BYTES = "export default 1;".getBytes(StandardCharsets.UTF_8);

	private DistService distService;
	private MockMvc mockMvc;
	private DistFile distFile;

	@BeforeEach
	void setUp() {
		distService = mock(DistService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new DistController(distService)).build();
		distFile = DistFile.of("widget.js", "text/javascript; charset=utf-8", BYTES);

		when(distService.getDistFile("my-widget", "widget.js", "abc12345")).thenReturn(distFile);
		when(distService.getDistFile("my-widget", "widget.js", null)).thenReturn(distFile);
	}

	@Test
	void anEncodedLatestIsStillLatestAndShortCached() throws Exception {
		for (var spelling : new String[]{"%6catest", "%4Catest", "LATEST", "latest"}) {
			mockMvc.perform(get(URI.create("/dist/my-widget/" + spelling + "/widget.js")))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "public, max-age=300, must-revalidate"));
		}
	}

	@Test
	void dotSegmentsAreNotFoundAndNeverReachTheWorkspace() throws Exception {
		var workspaceRepository = mock(WorkspaceRepository.class);
		var realService = new DistServiceImpl(workspaceRepository, mock(WebcomponentRepository.class));
		var strict = MockMvcBuilders.standaloneSetup(new DistController(realService))
			.setControllerAdvice(new ExceptionHandlerController())
			.build();

		for (var path : new String[]{
			"/dist/my-widget/%2e%2e/widget.js",
			"/dist/my-widget/%2E%2E/widget.js",
			"/dist/my-widget/abc12345/%2e%2e",
			"/dist/%2e%2e/abc12345/widget.js",
			"/dist/my-widget/%2e/widget.js",
		}) {
			var status = strict.perform(get(URI.create(path))).andReturn().getResponse().getStatus();

			assertThat(status).as(path).isIn(404, 400);
		}

		verifyNoInteractions(workspaceRepository);
	}

	@Test
	void aVersionedFileIsImmutable() throws Exception {
		mockMvc.perform(get("/dist/my-widget/abc12345/widget.js"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "public, max-age=31536000, immutable"))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(content().bytes(BYTES));
	}

	@Test
	void latestIsShortCached() throws Exception {
		mockMvc.perform(get("/dist/my-widget/latest/widget.js"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "public, max-age=300, must-revalidate"))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"));
	}

	@Test
	void anUnversionedPathIsShortCached() throws Exception {
		mockMvc.perform(get("/dist/my-widget/widget.js"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "public, max-age=300, must-revalidate"));
	}

	@Test
	void theContentTypeComesFromTheService() throws Exception {
		mockMvc.perform(get("/dist/my-widget/abc12345/widget.js"))
			.andExpect(header().string("Content-Type", "text/javascript;charset=utf-8"));
	}

	@Test
	void theEtagMatchesTheBytesAndAnUnchangedFileAnswers304() throws Exception {
		mockMvc.perform(get("/dist/my-widget/abc12345/widget.js"))
			.andExpect(header().string("ETag", distFile.getEtag()));

		mockMvc.perform(get("/dist/my-widget/abc12345/widget.js").header("If-None-Match", distFile.getEtag()))
			.andExpect(status().isNotModified());
	}

	@Test
	void theEtagChangesWithTheBytes() {
		var other = DistFile.of("widget.js", "text/javascript", "export default 2;".getBytes(StandardCharsets.UTF_8));

		assertThat(other.getEtag()).isNotEqualTo(distFile.getEtag());
	}

	@Test
	void headIsServedWithTheSameHeaders() throws Exception {
		mockMvc.perform(head("/dist/my-widget/abc12345/widget.js"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "public, max-age=31536000, immutable"))
			.andExpect(header().string("Content-Length", String.valueOf(BYTES.length)))
			.andExpect(header().string("ETag", distFile.getEtag()));
	}
}
