// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;
import it.bz.opendatahub.webcomponents.common.data.struct.Dist;
import java.time.LocalDateTime;

import it.bz.opendatahub.webcomponents.common.data.struct.Configuration;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Date;

import it.bz.opendatahub.webcomponents.common.testing.BeanAssert;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.Webcomponent;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentVersion;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.CreateWebcomponentUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.CreateWebcomponentVersionUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.UpdateWebcomponentVersionUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWorkspacePort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.WriteWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.WriteWorkspacePort;
import it.bz.opendatahub.webcomponents.common.data.struct.DistFile;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ReplaceWebcomponentVersionUseCase;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.BadRequestException;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.ConflictException;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebcomponentVersionAdminServiceTest {
	private ReadWebcomponentVersionPort readWebcomponentVersionPort;
	private WriteWebcomponentVersionPort writeWebcomponentVersionPort;

	private ReadWorkspacePort readWorkspacePort;
	private WriteWorkspacePort writeWorkspacePort;

	private ReadWebcomponentPort readWebcomponentPort;

	private WebcomponentVersionAdminService webcomponentVersionAdminService;

	private static final Webcomponent WEBCOMPONENT_A = new Webcomponent();
	private static final WebcomponentVersion WEBCOMPONENT_VERSION_A = new WebcomponentVersion();

	private static final String NON_EXISTING_WEBCOMPONENT_ID = "Z";
	private static final String NON_EXISTING_TAG_ID = "ZZ";

	@BeforeEach
	void initMocks() {
		WEBCOMPONENT_A.setUuid("A");
		WEBCOMPONENT_A.setImage("image.png");
		WEBCOMPONENT_A.setDeleted(false);

		WEBCOMPONENT_VERSION_A.setWebcomponentUuid("A");
		WEBCOMPONENT_VERSION_A.setVersionTag("AA");
		WEBCOMPONENT_VERSION_A.setDeleted(false);
		WEBCOMPONENT_VERSION_A.setReleaseTimestamp(new Date());
		WEBCOMPONENT_VERSION_A.setReadMe("theReadme");
		WEBCOMPONENT_VERSION_A.setLicenseAgreement("theLicense");
		WEBCOMPONENT_VERSION_A.setConfiguration(new Configuration());

		readWebcomponentPort = Mockito.mock(ReadWebcomponentPort.class);
		readWebcomponentVersionPort = Mockito.mock(ReadWebcomponentVersionPort.class);
		writeWebcomponentVersionPort = Mockito.mock(WriteWebcomponentVersionPort.class);
		readWorkspacePort = Mockito.mock(ReadWorkspacePort.class);
		writeWorkspacePort = Mockito.mock(WriteWorkspacePort.class);

		webcomponentVersionAdminService = Mockito.spy(new WebcomponentVersionAdminService(readWebcomponentPort, readWebcomponentVersionPort, writeWebcomponentVersionPort, writeWorkspacePort, readWorkspacePort));
	}

	@Test
	void createWebcomponentVersionThrowsIfUuidNull() {
		assertThatNullPointerException().isThrownBy(
			() -> webcomponentVersionAdminService.createWebcomponentVersion(null, new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest())
		);
	}

	@Test
	void createWebcomponentVersionThrowsIfRequestNull() {
		assertThatNullPointerException().isThrownBy(
			() -> webcomponentVersionAdminService.createWebcomponentVersion("any", null)
		);
	}

	@Test
	void createWebcomponentVersionThrowsIfWebcomponentDoesNotExist() {
		when(readWebcomponentPort.getWebcomponentById(NON_EXISTING_WEBCOMPONENT_ID)).thenThrow(new NotFoundException(""));

		var request = new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest();

		assertThatExceptionOfType(NotFoundException.class).isThrownBy(
			() -> webcomponentVersionAdminService.createWebcomponentVersion(NON_EXISTING_WEBCOMPONENT_ID, request)
		);
	}

	@Test
	void createWebcomponentVersionChecksForDuplicates() {
		when(readWebcomponentPort.getWebcomponentById(WEBCOMPONENT_A.getUuid())).thenReturn(WEBCOMPONENT_A);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(WEBCOMPONENT_A.getUuid(), NON_EXISTING_TAG_ID)).thenThrow(new NotFoundException(""));

		var request = new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest();
		request.setVersionTag(NON_EXISTING_TAG_ID);
		request.setReleaseTimestamp(new Date());
		request.setDistFiles(new ArrayList<>());
		request.setConfiguration(new Configuration());

		webcomponentVersionAdminService.createWebcomponentVersion(WEBCOMPONENT_A.getUuid(), request);

		verify(webcomponentVersionAdminService, times(1)).checkForDuplicates(any(), any());
	}

	@Test
	void createWebcomponentVersionDoesStoreDistFiles() {
		when(readWebcomponentPort.getWebcomponentById(WEBCOMPONENT_A.getUuid())).thenReturn(WEBCOMPONENT_A);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(any(), any())).thenThrow(new NotFoundException(""));

		var request = new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest();
		request.setVersionTag("TAG");
		request.setReleaseTimestamp(new Date());
		request.setDistFiles(new ArrayList<>());
		request.setConfiguration(new Configuration());

		webcomponentVersionAdminService.createWebcomponentVersion(WEBCOMPONENT_A.getUuid(), request);

		verify(webcomponentVersionAdminService, times(1)).storeDistFiles(any(), any(), any());
	}

	@Test
	void createWebcomponentVersionDoesReadDistSize() {
		when(readWebcomponentPort.getWebcomponentById(WEBCOMPONENT_A.getUuid())).thenReturn(WEBCOMPONENT_A);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(any(), any())).thenThrow(new NotFoundException(""));

		var request = new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest();
		request.setVersionTag("TAG");
		request.setReleaseTimestamp(new Date());
		request.setDistFiles(new ArrayList<>());
		request.setConfiguration(new Configuration());

		webcomponentVersionAdminService.createWebcomponentVersion(WEBCOMPONENT_A.getUuid(), request);

		verify(readWorkspacePort, times(1)).getDirectorySizeInBytes(any());
	}

	@Test
	void createWebcomponentVersionDoesSaveToPort() {
		when(readWebcomponentPort.getWebcomponentById(WEBCOMPONENT_A.getUuid())).thenReturn(WEBCOMPONENT_A);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(any(), any())).thenThrow(new NotFoundException(""));

		var request = new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest();
		request.setVersionTag("TAG");
		request.setReleaseTimestamp(new Date());
		request.setDistFiles(new ArrayList<>());
		request.setConfiguration(new Configuration());

		webcomponentVersionAdminService.createWebcomponentVersion(WEBCOMPONENT_A.getUuid(), request);

		verify(writeWebcomponentVersionPort, times(1)).saveWebcomponentVersion(any());
	}

	@Test
	void createWebcomponentVersionDoesHaveCorrectProperties() {
		when(readWebcomponentPort.getWebcomponentById(WEBCOMPONENT_A.getUuid())).thenReturn(WEBCOMPONENT_A);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(any(), any())).thenThrow(new NotFoundException(""));
		when(writeWebcomponentVersionPort.saveWebcomponentVersion(any())).thenAnswer(i -> i.getArguments()[0]);
		when(readWorkspacePort.getDirectorySizeInBytes(any())).thenReturn(44*1024L);

		var desired = new WebcomponentVersion();
		desired.setWebcomponentUuid(WEBCOMPONENT_A.getUuid());
		desired.setVersionTag("TAG");
		desired.setReleaseTimestamp(new Date());
		desired.setDist(new Dist());
		desired.setConfiguration(new Configuration());
		desired.setDeleted(false);
		desired.setDistSizeTotalKb(44);
		desired.setLighthouseMetricsMobileData(null);
		desired.setLighthouseMetricsMobileDatetime(null);
		desired.setLighthouseMobilePerformanceRating(0);
		desired.setLighthouseMetricsDesktopData(null);
		desired.setLighthouseMetricsDesktopDatetime(null);
		desired.setLighthouseDesktopPerformanceRating(0);
		desired.setLighthouseUpdateRequired(true);
		desired.setReadMe("some readme");
		desired.setLicenseAgreement("some license");

		var request = new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest();
		request.setVersionTag(desired.getVersionTag());
		request.setReleaseTimestamp(desired.getReleaseTimestamp());
		request.setDist(desired.getDist());
		request.setDistFiles(new ArrayList<>());
		request.setConfiguration(desired.getConfiguration());
		request.setReadMe(desired.getReadMe());
		request.setLicenseAgreement(desired.getLicenseAgreement());

		var result = webcomponentVersionAdminService.createWebcomponentVersion(WEBCOMPONENT_A.getUuid(), request);

		assertThat(result).isEqualToIgnoringGivenFields(desired);
	}

	@Test
	void deleteWebcomponentByIdThrowsIfUuidIsNull() {
		assertThatNullPointerException().isThrownBy(
			() -> webcomponentVersionAdminService.deleteWebcomponentVersionById(null, "")
		);
	}

	@Test
	void deleteWebcomponentByIdThrowsIfTagIsNull() {
		assertThatNullPointerException().isThrownBy(
			() -> webcomponentVersionAdminService.deleteWebcomponentVersionById("", null)
		);
	}

	@Test
	void deleteWebcomponentByIdDoesNotThrowIfNotExists() {
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(NON_EXISTING_WEBCOMPONENT_ID, NON_EXISTING_TAG_ID)).thenThrow(new NotFoundException(""));

		assertThatCode(
			() -> webcomponentVersionAdminService.deleteWebcomponentVersionById(NON_EXISTING_WEBCOMPONENT_ID, NON_EXISTING_TAG_ID)
		).doesNotThrowAnyException();
	}

	@Test
	void deleteWebcomponentByIdDoesNotThrowIfAlreadyDeleted() {
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag())).thenReturn(WEBCOMPONENT_VERSION_A);
		WEBCOMPONENT_A.setDeleted(true);

		assertThatCode(
			() -> webcomponentVersionAdminService.deleteWebcomponentVersionById(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag())
		).doesNotThrowAnyException();
	}

	@Test
	void deleteWebcomponentByIdDoesSetDeletedFlag() {
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag())).thenReturn(WEBCOMPONENT_VERSION_A);

		webcomponentVersionAdminService.deleteWebcomponentVersionById(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag());

		assertThat(WEBCOMPONENT_VERSION_A.getDeleted()).isTrue();
	}

	@Test
	void deleteWebcomponentByIdDoesSave() {
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag())).thenReturn(WEBCOMPONENT_VERSION_A);

		webcomponentVersionAdminService.deleteWebcomponentVersionById(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag());

		verify(writeWebcomponentVersionPort, times(1)).saveWebcomponentVersion(WEBCOMPONENT_VERSION_A);
	}

	@Test
	void updateWebcomponentVersionThrowsIfUuidNull() {
		var request = new UpdateWebcomponentVersionUseCase.WebcomponentVersionUpdateRequest();

		assertThatNullPointerException().isThrownBy(
			() -> webcomponentVersionAdminService.updateWebcomponentVersion(null, "TAG", request)
		);
	}

	@Test
	void updateWebcomponentVersionThrowsIfVersionTagIsNull() {
		var request = new UpdateWebcomponentVersionUseCase.WebcomponentVersionUpdateRequest();

		assertThatNullPointerException().isThrownBy(
			() -> webcomponentVersionAdminService.updateWebcomponentVersion("UUID", null, request)
		);
	}

	@Test
	void updateWebcomponentVersionThrowsIfRequestIsNull() {
		var request = new UpdateWebcomponentVersionUseCase.WebcomponentVersionUpdateRequest();

		assertThatNullPointerException().isThrownBy(
			() -> webcomponentVersionAdminService.updateWebcomponentVersion("UUID", "TAG", null)
		);
	}

	@Test
	void updateWebcomponentVersionThrowsIfSpecifiedVersionNotExists() {
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(NON_EXISTING_WEBCOMPONENT_ID, NON_EXISTING_TAG_ID)).thenThrow(new NotFoundException(""));

		var request = new UpdateWebcomponentVersionUseCase.WebcomponentVersionUpdateRequest();

		assertThatExceptionOfType(NotFoundException.class).isThrownBy(
			() -> webcomponentVersionAdminService.updateWebcomponentVersion(NON_EXISTING_WEBCOMPONENT_ID, NON_EXISTING_TAG_ID, request)
		);
	}

	@Test
	void updateWebcomponentVersionUpdatesAllDataFields() {
		when(writeWebcomponentVersionPort.saveWebcomponentVersion(any())).thenAnswer(i -> i.getArguments()[0]);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag())).thenReturn(WEBCOMPONENT_VERSION_A);

		var request = new UpdateWebcomponentVersionUseCase.WebcomponentVersionUpdateRequest();
		request.setReleaseTimestamp(new Date());
		request.setConfiguration(new Configuration());
		request.setReadMe("newReadMe");
		request.setLicenseAgreement("newLicense");

		var result = webcomponentVersionAdminService.updateWebcomponentVersion(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag(), request);

		BeanAssert.assertThat(result).hasCopiedAllProperties(request);
	}

	@Test
	void updateWebcomponentVersionDoesActuallySave() {
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag())).thenReturn(WEBCOMPONENT_VERSION_A);

		webcomponentVersionAdminService.updateWebcomponentVersion(WEBCOMPONENT_VERSION_A.getWebcomponentUuid(), WEBCOMPONENT_VERSION_A.getVersionTag(), new UpdateWebcomponentVersionUseCase.WebcomponentVersionUpdateRequest());

		verify(writeWebcomponentVersionPort, times(1)).saveWebcomponentVersion(WEBCOMPONENT_VERSION_A);
	}

	private static DistFile distFile(String name, String content) {
		var file = new DistFile();
		file.setFileName(name);
		file.setFileDataBase64(Base64.getEncoder().encodeToString(content.getBytes()));
		return file;
	}

	@Test
	void storeDistFilesWritesAVersionThatHasNoFilesYetInOneStep() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of());
		when(writeWorkspacePort.writeDirectoryAtomically(any(), any())).thenReturn(true);

		webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("widget.js", "one"), distFile("sub/chunk.js", "two")));

		var written = ArgumentCaptor.forClass(Map.class);
		verify(writeWorkspacePort).writeDirectoryAtomically(eq(distPath), written.capture());
		assertThat(written.getValue().keySet()).containsExactlyInAnyOrder("widget.js", "sub/chunk.js");
		verify(writeWorkspacePort, never()).writeFile(any(), any());
	}

	@Test
	void storeDistFilesWipesTheFilesIfTheTransactionDoesNotCommit() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of());
		when(writeWorkspacePort.writeDirectoryAtomically(any(), any())).thenReturn(true);

		TransactionSynchronizationManager.initSynchronization();
		try {
			webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("widget.js", "one")));

			TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
		} finally {
			TransactionSynchronizationManager.clearSynchronization();
		}

		verify(writeWorkspacePort).wipe(distPath);
	}

	@Test
	void storeDistFilesKeepsTheFilesOnceTheTransactionCommitted() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of());
		when(writeWorkspacePort.writeDirectoryAtomically(any(), any())).thenReturn(true);

		TransactionSynchronizationManager.initSynchronization();
		try {
			webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("widget.js", "one")));

			TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
		} finally {
			TransactionSynchronizationManager.clearSynchronization();
		}

		verify(writeWorkspacePort, never()).wipe(any());
	}

	@Test
	void storeDistFilesLosingARaceAcceptsIdenticalFilesAndNeverWipesThem() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of()).thenReturn(List.of("widget.js"));
		when(readWorkspacePort.readFile(distPath.resolve("widget.js"))).thenReturn("one".getBytes());
		when(writeWorkspacePort.writeDirectoryAtomically(any(), any())).thenReturn(false);

		TransactionSynchronizationManager.initSynchronization();
		try {
			assertThatCode(
				() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("widget.js", "one")))
			).doesNotThrowAnyException();

			assertThat(TransactionSynchronizationManager.getSynchronizations()).isEmpty();
		} finally {
			TransactionSynchronizationManager.clearSynchronization();
		}
	}

	@Test
	void storeDistFilesLosingARaceRefusesDifferentFiles() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of()).thenReturn(List.of("widget.js"));
		when(readWorkspacePort.readFile(distPath.resolve("widget.js"))).thenReturn("other".getBytes());
		when(writeWorkspacePort.writeDirectoryAtomically(any(), any())).thenReturn(false);

		assertThatExceptionOfType(ConflictException.class).isThrownBy(
			() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("widget.js", "one")))
		);
	}

	@Test
	void storeDistFilesRefusesNamesThatLeaveTheDistDirectory() {
		for(var name : new String[]{"../x.js", "a/../../x.js", "/etc/passwd", "a//b.js", "./a.js", "a/./b.js", "..", ".", "", "a\\b.js", "sub/", "a\0b.js"}) {
			assertThatExceptionOfType(BadRequestException.class)
				.as(name)
				.isThrownBy(() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile(name, "x"))));
		}

		assertThatExceptionOfType(BadRequestException.class).isThrownBy(
			() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile(null, "x")))
		);

		verify(writeWorkspacePort, never()).writeDirectoryAtomically(any(), any());
		verify(writeWorkspacePort, never()).writeFile(any(), any());
	}

	@Test
	void storeDistFilesRefusesTheSameNameTwice() {
		assertThatExceptionOfType(BadRequestException.class).isThrownBy(
			() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("a.js", "1"), distFile("a.js", "2")))
		);
	}

	@Test
	void versionTagsMustBeSafeShortAndNotLatest() {
		for(var good : new String[]{"1", "1.4.0", "abcdef12", "v1_2-3", "A".repeat(32)}) {
			assertThatCode(() -> webcomponentVersionAdminService.checkVersionTag(good)).as(good).doesNotThrowAnyException();
		}
		for(var bad : new String[]{"", ".x", "-x", "_x", "../x", "a/b", "a b", "a\\b", "latest", "LATEST", "Latest", "A".repeat(33), "%6catest", "a%2fb", "é"}) {
			assertThatExceptionOfType(BadRequestException.class).as(bad).isThrownBy(() -> webcomponentVersionAdminService.checkVersionTag(bad));
		}
		assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> webcomponentVersionAdminService.checkVersionTag(null));
	}

	@Test
	void createRefusesAnInvalidVersionTagBeforeWritingAnything() {
		when(readWebcomponentPort.getWebcomponentById(WEBCOMPONENT_A.getUuid())).thenReturn(WEBCOMPONENT_A);

		var request = new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest();
		request.setVersionTag("../../x");
		request.setReleaseTimestamp(new Date());
		request.setDistFiles(List.of(distFile("widget.js", "one")));
		request.setConfiguration(new Configuration());

		assertThatExceptionOfType(BadRequestException.class).isThrownBy(
			() -> webcomponentVersionAdminService.createWebcomponentVersion(WEBCOMPONENT_A.getUuid(), request)
		);

		verify(writeWorkspacePort, never()).writeDirectoryAtomically(any(), any());
		verify(writeWebcomponentVersionPort, never()).saveWebcomponentVersion(any());
	}

	@Test
	void updateRefusesAnInvalidVersionTag() {
		assertThatExceptionOfType(BadRequestException.class).isThrownBy(
			() -> webcomponentVersionAdminService.updateWebcomponentVersion("A", "latest", new UpdateWebcomponentVersionUseCase.WebcomponentVersionUpdateRequest())
		);
	}

	@Test
	void pathSegmentsMayNotBeDotsOrContainSeparators() {
		for(var bad : new String[]{"", ".", "..", "a/b", "a\\b"}) {
			assertThatExceptionOfType(BadRequestException.class).as(bad).isThrownBy(() -> webcomponentVersionAdminService.checkPathSegment(bad));
		}
		assertThatCode(() -> webcomponentVersionAdminService.checkPathSegment("6f1c2d3e-aaaa-bbbb-cccc-1234567890ab")).doesNotThrowAnyException();
	}

	@Test
	void storeDistFilesLeavesIdenticalFilesAsTheyAre() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of("sub/chunk.js", "widget.js"));
		when(readWorkspacePort.readFile(distPath.resolve("widget.js"))).thenReturn("one".getBytes());
		when(readWorkspacePort.readFile(distPath.resolve("sub/chunk.js"))).thenReturn("two".getBytes());

		assertThatCode(
			() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("widget.js", "one"), distFile("sub/chunk.js", "two")))
		).doesNotThrowAnyException();

		verify(writeWorkspacePort, never()).writeFile(any(), any());
	}

	@Test
	void storeDistFilesRefusesDifferentBytesForAPublishedVersion() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of("widget.js"));
		when(readWorkspacePort.readFile(distPath.resolve("widget.js"))).thenReturn("one".getBytes());

		assertThatExceptionOfType(ConflictException.class).isThrownBy(
			() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("widget.js", "changed")))
		).withMessageContaining("immutable");

		verify(writeWorkspacePort, never()).writeFile(any(), any());
	}

	@Test
	void storeDistFilesRefusesAnotherSetOfFilesForAPublishedVersion() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of("widget.js"));
		when(readWorkspacePort.readFile(distPath.resolve("widget.js"))).thenReturn("one".getBytes());

		assertThatExceptionOfType(ConflictException.class).isThrownBy(
			() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of(distFile("widget.js", "one"), distFile("extra.js", "x")))
		);
		assertThatExceptionOfType(ConflictException.class).isThrownBy(
			() -> webcomponentVersionAdminService.storeDistFiles("A", "TAG", List.of())
		);

		verify(writeWorkspacePort, never()).writeFile(any(), any());
	}

	@Test
	void createWebcomponentVersionRefusesAnExistingVersionAndWritesNothing() {
		when(readWebcomponentPort.getWebcomponentById(WEBCOMPONENT_A.getUuid())).thenReturn(WEBCOMPONENT_A);
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(WEBCOMPONENT_A.getUuid(), "TAG")).thenReturn(WEBCOMPONENT_VERSION_A);

		var request = new CreateWebcomponentVersionUseCase.WebcomponentVersionCreateRequest();
		request.setVersionTag("TAG");
		request.setReleaseTimestamp(new Date());
		request.setDistFiles(List.of(distFile("widget.js", "changed")));
		request.setConfiguration(new Configuration());

		assertThatExceptionOfType(ConflictException.class).isThrownBy(
			() -> webcomponentVersionAdminService.createWebcomponentVersion(WEBCOMPONENT_A.getUuid(), request)
		).withMessageContaining("immutable");

		verify(writeWorkspacePort, never()).writeFile(any(), any());
		verify(writeWebcomponentVersionPort, never()).saveWebcomponentVersion(any());
	}

	private static ReplaceWebcomponentVersionUseCase.WebcomponentVersionReplaceRequest replaceRequest(String versionTag, DistFile... files) {
		var request = new ReplaceWebcomponentVersionUseCase.WebcomponentVersionReplaceRequest();
		request.setVersionTag(versionTag);
		request.setReleaseTimestamp(new Date());
		request.setDistFiles(List.of(files));
		request.setConfiguration(new Configuration());
		return request;
	}

	@Test
	void replaceWebcomponentVersionPublishesANewVersionAndNeverWipes() {
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(any(), any())).thenThrow(new NotFoundException(""));
		when(writeWorkspacePort.writeDirectoryAtomically(any(), any())).thenReturn(true);

		webcomponentVersionAdminService.replaceWebcomponentVersion("A", "TAG", replaceRequest("TAG", distFile("widget.js", "one")));

		verify(writeWorkspacePort, never()).wipe(any());
		var written = ArgumentCaptor.forClass(Map.class);
		verify(writeWorkspacePort).writeDirectoryAtomically(eq(Paths.get("A", "TAG", "dist")), written.capture());
		assertThat((byte[]) written.getValue().get("widget.js")).isEqualTo("one".getBytes());
	}

	@Test
	void replaceWebcomponentVersionRefusesDifferentFilesOfAVersionThatHasFiles() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(any(), any())).thenThrow(new NotFoundException(""));
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of("widget.js"));
		when(readWorkspacePort.readFile(distPath.resolve("widget.js"))).thenReturn("one".getBytes());

		assertThatExceptionOfType(ConflictException.class).isThrownBy(
			() -> webcomponentVersionAdminService.replaceWebcomponentVersion("A", "TAG", replaceRequest("TAG", distFile("widget.js", "changed")))
		);

		verify(writeWorkspacePort, never()).wipe(any());
		verify(writeWorkspacePort, never()).writeDirectoryAtomically(any(), any());
		verify(writeWebcomponentVersionPort, never()).saveWebcomponentVersion(any());
	}

	@Test
	void replaceWebcomponentVersionAcceptsIdenticalFilesOfAVersionThatHasFiles() {
		var distPath = Paths.get("A", "TAG", "dist");
		when(readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(any(), any())).thenThrow(new NotFoundException(""));
		when(readWorkspacePort.listFiles(distPath)).thenReturn(List.of("widget.js"));
		when(readWorkspacePort.readFile(distPath.resolve("widget.js"))).thenReturn("one".getBytes());

		webcomponentVersionAdminService.replaceWebcomponentVersion("A", "TAG", replaceRequest("TAG", distFile("widget.js", "one")));

		verify(writeWorkspacePort, never()).wipe(any());
		verify(writeWorkspacePort, never()).writeDirectoryAtomically(any(), any());
		verify(writeWebcomponentVersionPort).saveWebcomponentVersion(any());
	}

	@Test
	void replaceWebcomponentVersionRefusesABodyTagThatDiffersFromThePath() {
		assertThatExceptionOfType(BadRequestException.class).isThrownBy(
			() -> webcomponentVersionAdminService.replaceWebcomponentVersion("A", "TAG", replaceRequest("OTHER", distFile("widget.js", "one")))
		).withMessageContaining("path");

		verify(writeWorkspacePort, never()).writeDirectoryAtomically(any(), any());
		verify(writeWebcomponentVersionPort, never()).saveWebcomponentVersion(any());
	}

	@Test
	void replaceWebcomponentVersionRefusesAnInvalidPathTag() {
		assertThatExceptionOfType(BadRequestException.class).isThrownBy(
			() -> webcomponentVersionAdminService.replaceWebcomponentVersion("A", "../x", replaceRequest("../x", distFile("widget.js", "one")))
		);
	}
}
