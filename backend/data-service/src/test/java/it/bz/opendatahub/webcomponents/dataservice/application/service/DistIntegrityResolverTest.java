// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.common.data.struct.Dist;
import it.bz.opendatahub.webcomponents.common.data.struct.DistSource;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWorkspacePort;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DistIntegrityResolverTest {
	private static final String ONE = "sha384-Xby+2wDRMaKeBZP5dvK0N5QpOSORmtQnZt6Bf+yCSmJieZ/sjQTLmxfEjo6ukSZY";
	private static final String TWO = "sha384-C1oQxwcbMT0v7unjhkFV6r/FSU0YgqMoTaEBWvDLZI7zfHnIOdn8sxIP0G4Aanvp";

	private ReadWorkspacePort readWorkspacePort;
	private DistIntegrityResolver resolver;

	@BeforeEach
	void setUp() {
		readWorkspacePort = Mockito.mock(ReadWorkspacePort.class);
		resolver = new DistIntegrityResolver(readWorkspacePort);
	}

	private static Dist dist(List<String> files, Map<String, String> integrity) {
		return Dist.of("dist", files, List.of(), integrity);
	}

	@Test
	void aStoredValueIsUsedWithoutReadingTheFile() {
		var result = resolver.resolve("A", "TAG", dist(List.of("widget.js"), Map.of("widget.js", "sha384-stored")));

		assertThat(result).containsExactly(Map.entry("widget.js", "sha384-stored"));
		verify(readWorkspacePort, never()).readFile(any());
	}

	@Test
	void aMissingValueIsComputedFromThePublishedFile() {
		when(readWorkspacePort.readFile(Paths.get("A", "TAG", "dist", "widget.js"))).thenReturn("one".getBytes());

		var result = resolver.resolve("A", "TAG", dist(List.of("widget.js"), Map.of()));

		assertThat(result).containsExactly(Map.entry("widget.js", ONE));
	}

	@Test
	void filesAndScriptsAreBothResolved() {
		when(readWorkspacePort.readFile(Paths.get("A", "TAG", "dist", "sub/chunk.js"))).thenReturn("two".getBytes());
		var source = new DistSource();
		source.setFile("sub/chunk.js");
		var dist = Dist.of("dist", List.of("widget.js"), List.of(source), Map.of("widget.js", ONE));

		var result = resolver.resolve("A", "TAG", dist);

		assertThat(result).containsOnly(Map.entry("widget.js", ONE), Map.entry("sub/chunk.js", TWO));
	}

	@Test
	void aListedFileThatWasNeverPublishedHasNoEntry() {
		when(readWorkspacePort.readFile(any())).thenThrow(new NotFoundException("file not found"));

		assertThat(resolver.resolve("A", "TAG", dist(List.of("gone.js"), Map.of()))).isEmpty();
	}

	@Test
	void aDistWithoutAnIntegrityMapIsResolvedLikeAnEmptyOne() {
		var dist = dist(List.of("widget.js"), Map.of());
		dist.setIntegrity(null);
		when(readWorkspacePort.readFile(any())).thenReturn("one".getBytes());

		assertThat(resolver.resolve("A", "TAG", dist)).containsExactly(Map.entry("widget.js", ONE));
	}
}
