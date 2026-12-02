// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.common.data.struct.Author;
import it.bz.opendatahub.webcomponents.common.data.struct.Configuration;
import it.bz.opendatahub.webcomponents.common.data.struct.Dist;
import it.bz.opendatahub.webcomponents.common.data.struct.DistSource;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.Webcomponent;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentVersion;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWorkspacePort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.WriteWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.util.unit.DataSize;

import java.io.ByteArrayInputStream;
import java.nio.file.Paths;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebcomponentDescriptorServiceTest {
	private static final String UUID = "cb25f9ff-de41-4d26-8b90-cf233c3a3b11";
	private static final String ONE = "sha384-Xby+2wDRMaKeBZP5dvK0N5QpOSORmtQnZt6Bf+yCSmJieZ/sjQTLmxfEjo6ukSZY";

	private ReadWebcomponentPort readWebcomponentPort;
	private ReadWebcomponentVersionPort readWebcomponentVersionPort;
	private ReadWorkspacePort readWorkspacePort;
	private WriteWebcomponentVersionPort writeWebcomponentVersionPort;
	private WebcomponentDescriptorService service;

	@BeforeEach
	void setUp() {
		readWebcomponentPort = Mockito.mock(ReadWebcomponentPort.class);
		readWebcomponentVersionPort = Mockito.mock(ReadWebcomponentVersionPort.class);
		readWorkspacePort = Mockito.mock(ReadWorkspacePort.class);
		writeWebcomponentVersionPort = Mockito.mock(WriteWebcomponentVersionPort.class);
		var resolver = new DistIntegrityResolver(readWorkspacePort, writeWebcomponentVersionPort, DataSize.ofMegabytes(1));

		service = new WebcomponentDescriptorService(readWebcomponentPort, readWebcomponentVersionPort, resolver, "https://cdn.example.org/dist");

		var author = new Author();
		author.setName("NOI");
		var webcomponent = new Webcomponent();
		webcomponent.setUuid(UUID);
		webcomponent.setShortName("carsharing");
		webcomponent.setTitle("Carsharing");
		webcomponent.setHidden(true);
		webcomponent.setAuthors(List.of(author));
		when(readWebcomponentPort.getWebcomponentById("carsharing")).thenReturn(webcomponent);
		when(readWebcomponentPort.getWebcomponentById(UUID)).thenReturn(webcomponent);
	}

	private static WebcomponentVersion version(String tag, Dist dist) {
		var option = new Configuration.Options();
		option.setKey("language");
		option.setType("select");
		var configuration = new Configuration();
		configuration.setTagName("carsharing-widget");
		configuration.setOptions(List.of(option));

		var version = new WebcomponentVersion();
		version.setWebcomponentUuid(UUID);
		version.setVersionTag(tag);
		version.setReleaseTimestamp(new Date(1700000000000L));
		version.setDistSizeTotalKb(564);
		version.setDist(dist);
		version.setConfiguration(configuration);
		return version;
	}

	@Test
	void describesTheElementTheScriptsAndTheOptionsOfAVersion() {
		var dist = Dist.of("dist", List.of("carsharing.min.js"), List.of(), Map.of("carsharing.min.js", ONE));
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "c577cd12")).thenReturn(version("c577cd12", dist));

		var descriptor = service.getDescriptor("carsharing", "c577cd12");

		assertThat(descriptor.getUuid()).isEqualTo(UUID);
		assertThat(descriptor.getShortName()).isEqualTo("carsharing");
		assertThat(descriptor.getTitle()).isEqualTo("Carsharing");
		assertThat(descriptor.getHidden()).isTrue();
		assertThat(descriptor.getAuthors()).extracting(Author::getName).containsExactly("NOI");
		assertThat(descriptor.getVersionTag()).isEqualTo("c577cd12");
		assertThat(descriptor.getDistSizeTotalKb()).isEqualTo(564);
		assertThat(descriptor.getTagName()).isEqualTo("carsharing-widget");
		assertThat(descriptor.getOptions()).extracting(Configuration.Options::getKey).containsExactly("language");
		assertThat(descriptor.getScripts()).singleElement().satisfies(script -> {
			assertThat(script.getFile()).isEqualTo("carsharing.min.js");
			assertThat(script.getUrl()).isEqualTo("https://cdn.example.org/dist/" + UUID + "/c577cd12/carsharing.min.js");
			assertThat(script.getIntegrity()).isEqualTo(ONE);
			assertThat(script.getParameter()).isNull();
		});
	}

	@Test
	void theNewestVersionIsDescribedWithItsOwnTagAndNeverAsLatest() {
		var dist = Dist.of("dist", List.of("a.js"), List.of(), Map.of("a.js", ONE));
		when(readWebcomponentVersionPort.getLatestVersionOfWebcomponent(UUID)).thenReturn(version("2.0.0", dist));

		var descriptor = service.getDescriptor("carsharing");

		assertThat(descriptor.getVersionTag()).isEqualTo("2.0.0");
		assertThat(descriptor.getScripts().get(0).getUrl()).isEqualTo("https://cdn.example.org/dist/" + UUID + "/2.0.0/a.js");
	}

	@Test
	void declaredScriptsReplaceTheFileListAndKeepTheirParameter() {
		var module = new DistSource();
		module.setFile("main.js");
		module.setParameter("type=\"module\"");
		var plain = new DistSource();
		plain.setFile("legacy.js");
		plain.setParameter(" ");
		var dist = Dist.of("dist", List.of("main.js", "legacy.js", "style.css"), List.of(module, plain), Map.of("main.js", "sha384-m", "legacy.js", "sha384-l", "style.css", "sha384-s"));
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "1")).thenReturn(version("1", dist));

		var scripts = service.getDescriptor(UUID, "1").getScripts();

		assertThat(scripts).extracting("file").containsExactly("main.js", "legacy.js");
		assertThat(scripts).extracting("parameter").containsExactly("type=\"module\"", null);
		assertThat(scripts).extracting("integrity").containsExactly("sha384-m", "sha384-l");
	}

	@Test
	void aVersionPublishedBeforeIntegrityExistedGetsItComputedOnceAndStored() {
		var dist = Dist.of("dist", List.of("old.js"), List.of());
		var version = version("old", dist);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "old")).thenReturn(version);
		when(readWorkspacePort.openRegularFile(Paths.get(UUID, "old", "dist", "old.js"))).thenAnswer(i -> new ByteArrayInputStream("one".getBytes()));

		assertThat(service.getDescriptor(UUID, "old").getScripts().get(0).getIntegrity()).isEqualTo(ONE);
		verify(writeWebcomponentVersionPort).saveWebcomponentVersion(version);
		assertThat(version.getDist().getIntegrity()).containsExactly(Map.entry("old.js", ONE));

		service.getDescriptor(UUID, "old");

		verify(readWorkspacePort, times(1)).openRegularFile(any());
		verify(writeWebcomponentVersionPort, times(1)).saveWebcomponentVersion(any());
	}

	@Test
	void onlyTheScriptsAreHashed() {
		var main = new DistSource();
		main.setFile("main.js");
		var dist = Dist.of("dist", List.of("main.js", "assets/huge.wasm"), List.of(main));
		var version = version("1", dist);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "1")).thenReturn(version);
		when(readWorkspacePort.openRegularFile(any())).thenAnswer(i -> new ByteArrayInputStream("one".getBytes()));

		service.getDescriptor(UUID, "1");

		verify(readWorkspacePort).openRegularFile(Paths.get(UUID, "1", "dist", "main.js"));
		verify(readWorkspacePort, never()).openRegularFile(Paths.get(UUID, "1", "dist", "assets/huge.wasm"));
		assertThat(version.getDist().getIntegrity()).containsOnlyKeys("main.js");
	}

	@Test
	void aFailedStoreStillAnswersWithTheComputedIntegrity() {
		var dist = Dist.of("dist", List.of("old.js"), List.of());
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "old")).thenReturn(version("old", dist));
		when(readWorkspacePort.openRegularFile(any())).thenAnswer(i -> new ByteArrayInputStream("one".getBytes()));
		when(writeWebcomponentVersionPort.saveWebcomponentVersion(any())).thenThrow(new IllegalStateException("database down"));

		assertThat(service.getDescriptor(UUID, "old").getScripts().get(0).getIntegrity()).isEqualTo(ONE);
	}

	@Test
	void aScriptThatIsMissingInTheStoreHasNoIntegrity() {
		var dist = Dist.of("dist", List.of("gone.js"), List.of());
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "old")).thenReturn(version("old", dist));
		when(readWorkspacePort.openRegularFile(Mockito.any())).thenThrow(new NotFoundException("file not found"));

		var descriptor = service.getDescriptor(UUID, "old");

		assertThat(descriptor.getScripts().get(0).getIntegrity()).isNull();
		assertThat(descriptor.hasCompleteIntegrity()).isFalse();
		verify(writeWebcomponentVersionPort, never()).saveWebcomponentVersion(any());
	}

	@Test
	void aScriptNamedOutsideTheDistDirectoryIsNeverReadAndHasNoIntegrity() {
		var traversal = new DistSource();
		traversal.setFile("../../../../etc/hostname");
		var dist = Dist.of("dist", List.of("widget.js"), List.of(traversal));
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "evil")).thenReturn(version("evil", dist));

		var descriptor = service.getDescriptor(UUID, "evil");

		assertThat(descriptor.getScripts()).singleElement().satisfies(script -> {
			assertThat(script.getFile()).isEqualTo("../../../../etc/hostname");
			assertThat(script.getIntegrity()).isNull();
		});
		verify(readWorkspacePort, never()).openRegularFile(any());
		verify(writeWebcomponentVersionPort, never()).saveWebcomponentVersion(any());
	}

	@Test
	void theScriptUrlPercentEncodesEachSegmentOfTheFileName() {
		var dist = Dist.of("dist", List.of("sub dir/a#b?.js"), List.of(), Map.of("sub dir/a#b?.js", ONE));
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "1")).thenReturn(version("1", dist));

		var script = service.getDescriptor(UUID, "1").getScripts().get(0);

		assertThat(script.getFile()).isEqualTo("sub dir/a#b?.js");
		assertThat(script.getUrl()).isEqualTo("https://cdn.example.org/dist/" + UUID + "/1/sub%20dir/a%23b%3F.js");
	}

	@Test
	void anUnknownVersionIsNotFound() {
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(UUID, "nope")).thenThrow(new NotFoundException("version"));

		assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> service.getDescriptor(UUID, "nope"));
	}
}
