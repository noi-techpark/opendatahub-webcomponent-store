// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.deliveryservice.service.impl;

import it.bz.opendatahub.webcomponents.deliveryservice.exception.impl.NotFoundException;
import it.bz.opendatahub.webcomponents.deliveryservice.repository.WebcomponentRepository;
import it.bz.opendatahub.webcomponents.deliveryservice.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DistServiceImplTest {
	private WorkspaceRepository workspaceRepository;
	private WebcomponentRepository webcomponentRepository;
	private DistServiceImpl service;

	@BeforeEach
	void setUp() {
		workspaceRepository = mock(WorkspaceRepository.class);
		webcomponentRepository = mock(WebcomponentRepository.class);
		service = new DistServiceImpl(workspaceRepository, webcomponentRepository);
		when(workspaceRepository.readFile(any())).thenReturn(new byte[]{1});
	}

	@ParameterizedTest
	@CsvSource({
		"widget.js, 'text/javascript; charset=utf-8'",
		"widget.min.js, 'text/javascript; charset=utf-8'",
		"widget.mjs, 'text/javascript; charset=utf-8'",
		"WIDGET.JS, 'text/javascript; charset=utf-8'",
		"widget.css, 'text/css; charset=utf-8'",
		"logo.svg, image/svg+xml",
		"LOGO.SVG, image/svg+xml",
		"widget.js.map, 'application/json; charset=utf-8'",
		"widget.MAP, 'application/json; charset=utf-8'",
		"data.json, 'application/json; charset=utf-8'",
		"core.wasm, application/wasm",
		"core.WASM, application/wasm",
		"WIDGET.MJS, 'text/javascript; charset=utf-8'",
	})
	void theMimetypeDoesNotDependOnThePlatformTable(String file, String expected) {
		assertThat(service.getDistFile("w", file, "v1").getMimetype()).isEqualTo(expected);
	}

	@Test
	void aVersionedRequestReadsThatVersionAndNeverLooksUpLatest() {
		service.getDistFile("w", "widget.js", "v1");

		verify(workspaceRepository).readFile(Paths.get("w", "v1", "dist", "widget.js"));
		verifyNoInteractions(webcomponentRepository);
	}

	@Test
	void anUnversionedRequestReadsTheLatestVersion() {
		when(webcomponentRepository.getLatestVersionOfWebcomponent("w")).thenReturn("v2");

		service.getDistFile("w", "widget.js", null);

		verify(workspaceRepository).readFile(Paths.get("w", "v2", "dist", "widget.js"));
	}

	@ParameterizedTest
	@CsvSource({"'..', widget.js, v1", "w, '..', v1", "w, widget.js, '..'", "'.', widget.js, v1", "w, '.', v1", "w, widget.js, '.'", "w, 'a/b.js', v1", "w, widget.js, 'a/b'", "w, 'a\\b.js', v1", "w, '', v1"})
	void dotSegmentsAndSeparatorsAreNotFound(String id, String file, String version) {
		assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> service.getDistFile(id, file, version));

		verifyNoInteractions(workspaceRepository);
	}
}
