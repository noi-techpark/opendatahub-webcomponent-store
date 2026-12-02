// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.common.data.struct.Dist;
import it.bz.opendatahub.webcomponents.common.data.struct.DistSource;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentVersion;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWorkspacePort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.WriteWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.util.unit.DataSize;

import java.io.ByteArrayInputStream;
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
	private WriteWebcomponentVersionPort writeWebcomponentVersionPort;
	private DistIntegrityResolver resolver;

	@BeforeEach
	void setUp() {
		readWorkspacePort = Mockito.mock(ReadWorkspacePort.class);
		writeWebcomponentVersionPort = Mockito.mock(WriteWebcomponentVersionPort.class);
		resolver = new DistIntegrityResolver(readWorkspacePort, writeWebcomponentVersionPort, DataSize.ofBytes(10));
	}

	private static WebcomponentVersion version(Dist dist) {
		var version = new WebcomponentVersion();
		version.setWebcomponentUuid("A");
		version.setVersionTag("TAG");
		version.setDist(dist);
		return version;
	}

	private static WebcomponentVersion version(List<String> files, Map<String, String> integrity) {
		return version(Dist.of("dist", files, List.of(), integrity));
	}

	private void publish(String file, String content) {
		when(readWorkspacePort.openRegularFile(Paths.get("A", "TAG", "dist", file))).thenAnswer(i -> new ByteArrayInputStream(content.getBytes()));
	}

	@Test
	void aStoredValueIsUsedWithoutReadingTheFile() {
		var result = resolver.resolve(version(List.of("widget.js"), Map.of("widget.js", "sha384-stored")), List.of("widget.js"));

		assertThat(result).containsExactly(Map.entry("widget.js", "sha384-stored"));
		verify(readWorkspacePort, never()).openRegularFile(any());
	}

	@Test
	void aMissingValueIsComputedFromThePublishedFile() {
		publish("widget.js", "one");

		assertThat(resolver.resolve(version(List.of("widget.js"), Map.of()), List.of("widget.js"))).containsExactly(Map.entry("widget.js", ONE));
	}

	@Test
	void onlyTheNamedFilesAreRead() {
		publish("widget.js", "one");

		var result = resolver.resolve(version(List.of("widget.js", "big.css"), Map.of()), List.of("widget.js"));

		assertThat(result).containsOnlyKeys("widget.js");
		verify(readWorkspacePort, never()).openRegularFile(Paths.get("A", "TAG", "dist", "big.css"));
	}

	@Test
	void allFileNamesAreTheFilesAndTheScripts() {
		var source = new DistSource();
		source.setFile("sub/chunk.js");

		assertThat(DistIntegrityResolver.allFileNames(Dist.of("dist", List.of("widget.js"), List.of(source)))).containsExactly("widget.js", "sub/chunk.js");
	}

	@Test
	void aListedFileThatWasNeverPublishedHasNoEntry() {
		when(readWorkspacePort.openRegularFile(any())).thenThrow(new NotFoundException("file not found"));

		assertThat(resolver.resolve(version(List.of("gone.js"), Map.of()), List.of("gone.js"))).isEmpty();
	}

	@Test
	void aFileLargerThanTheLimitHasNoEntry() {
		publish("huge.js", "eleven byte");

		assertThat(resolver.resolve(version(List.of("huge.js"), Map.of()), List.of("huge.js"))).isEmpty();
	}

	@Test
	void anInvalidStoredNameIsNeverRead() {
		var names = List.of("../../../../etc/hostname", "/etc/hostname", "a/../../b.js", "a\\b.js", "a//b.js", "./a.js", "");

		assertThat(resolver.resolve(version(names, Map.of()), names)).isEmpty();
		verify(readWorkspacePort, never()).openRegularFile(any());
	}

	@Test
	void aDistWithoutAnIntegrityMapIsResolvedLikeAnEmptyOne() {
		var version = version(List.of("widget.js"), Map.of());
		version.getDist().setIntegrity(null);
		publish("widget.js", "one");

		assertThat(resolver.resolve(version, List.of("widget.js"))).containsExactly(Map.entry("widget.js", ONE));
	}

	@Test
	void storeAddsNewValuesKeepsStoredOnesAndSaves() {
		var version = version(List.of("widget.js", "sub/chunk.js"), Map.of("widget.js", ONE, "dropped-from-list.js", "sha384-kept"));
		var loaded = version.getDist();

		resolver.store(version, Map.of("widget.js", "sha384-other", "sub/chunk.js", TWO));

		assertThat(version.getDist()).as("a new instance, the loaded one is the jsonb snapshot").isNotSameAs(loaded);
		assertThat(loaded.getIntegrity()).containsOnlyKeys("widget.js", "dropped-from-list.js");
		assertThat(version.getDist().getFiles()).isEqualTo(loaded.getFiles());

		assertThat(version.getDist().getIntegrity()).containsOnly(
			Map.entry("widget.js", ONE),
			Map.entry("dropped-from-list.js", "sha384-kept"),
			Map.entry("sub/chunk.js", TWO)
		);
		verify(writeWebcomponentVersionPort).saveWebcomponentVersion(version);
	}

	@Test
	void storeWithoutNewValuesDoesNotSave() {
		var version = version(List.of("widget.js"), Map.of("widget.js", ONE));

		resolver.store(version, Map.of("widget.js", ONE));
		resolver.store(version, Map.of());

		verify(writeWebcomponentVersionPort, never()).saveWebcomponentVersion(any());
	}
}
