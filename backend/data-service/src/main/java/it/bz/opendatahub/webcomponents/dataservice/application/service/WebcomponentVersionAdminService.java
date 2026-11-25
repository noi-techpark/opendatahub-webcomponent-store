// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.common.converter.ConverterUtils;
import it.bz.opendatahub.webcomponents.common.data.struct.DistFile;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentVersion;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.CreateWebcomponentVersionUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.DeleteWebcomponentVersionUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RecalculateAllDistSizesUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.RefetchAllLighthouseMetricsUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ReplaceWebcomponentVersionUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.ScheduleWebcomponentVersionMetricsUpdateUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.UpdateWebcomponentVersionUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWorkspacePort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.WriteWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.WriteWorkspacePort;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.BadRequestException;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.ConflictException;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.NotFoundException;
import lombok.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

@Service
public class WebcomponentVersionAdminService implements CreateWebcomponentVersionUseCase, ReplaceWebcomponentVersionUseCase, DeleteWebcomponentVersionUseCase, ScheduleWebcomponentVersionMetricsUpdateUseCase, RecalculateAllDistSizesUseCase, UpdateWebcomponentVersionUseCase, RefetchAllLighthouseMetricsUseCase {
	private static final Pattern VERSION_TAG = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,31}");

	private final ReadWebcomponentPort readWebcomponentPort;
	private final ReadWebcomponentVersionPort readWebcomponentVersionPort;
	private final WriteWebcomponentVersionPort writeWebcomponentVersionPort;
	private final WriteWorkspacePort writeWorkspacePort;
	private final ReadWorkspacePort readWorkspacePort;

	public WebcomponentVersionAdminService(ReadWebcomponentPort readWebcomponentPort, ReadWebcomponentVersionPort readWebcomponentVersionPort, WriteWebcomponentVersionPort writeWebcomponentVersionPort, WriteWorkspacePort writeWorkspacePort, ReadWorkspacePort readWorkspacePort) {
		this.readWebcomponentPort = readWebcomponentPort;
		this.readWebcomponentVersionPort = readWebcomponentVersionPort;
		this.writeWebcomponentVersionPort = writeWebcomponentVersionPort;
		this.writeWorkspacePort = writeWorkspacePort;
		this.readWorkspacePort = readWorkspacePort;
	}

	@Override
	@Transactional
	public WebcomponentVersion createWebcomponentVersion(@NonNull String webcomponentUuid, @NonNull WebcomponentVersionCreateRequest request) {
		readWebcomponentPort.getWebcomponentById(webcomponentUuid); // just to throw an exception if it does not exist

		checkPathSegment(webcomponentUuid);
		checkVersionTag(request.getVersionTag());

		var webcomponentVersion = createDomainObject(webcomponentUuid);

		ConverterUtils.copyProperties(request, webcomponentVersion);

		checkForDuplicates(webcomponentUuid, webcomponentVersion);

		storeDistFiles(webcomponentUuid, webcomponentVersion.getVersionTag(), request.getDistFiles());

		webcomponentVersion.setDistSizeTotalKb(
			(int) (readWorkspacePort.getDirectorySizeInBytes(
							Paths.get(webcomponentUuid, webcomponentVersion.getVersionTag(), "dist")
						) / 1024)
		);

		return writeWebcomponentVersionPort.saveWebcomponentVersion(webcomponentVersion);
	}

	@Override
	@Transactional
	public WebcomponentVersion replaceWebcomponentVersion(@NonNull String webcomponentUuid, @NonNull String versionTag, @NonNull WebcomponentVersionReplaceRequest request) {
		readWebcomponentPort.getWebcomponentById(webcomponentUuid);

		checkPathSegment(webcomponentUuid);
		checkVersionTag(versionTag);
		if(!versionTag.equals(request.getVersionTag())) {
			throw new BadRequestException("the version tag of the body must be the one of the path");
		}

		var webcomponentVersion = createDomainObject(webcomponentUuid);

		ConverterUtils.copyProperties(request, webcomponentVersion);

		checkForDuplicates(webcomponentUuid, webcomponentVersion);

		storeDistFiles(webcomponentUuid, webcomponentVersion.getVersionTag(), request.getDistFiles());

		webcomponentVersion.setDistSizeTotalKb(
			(int) (readWorkspacePort.getDirectorySizeInBytes(
				Paths.get(webcomponentUuid, webcomponentVersion.getVersionTag(), "dist")
			) / 1024)
		);

		return writeWebcomponentVersionPort.saveWebcomponentVersion(webcomponentVersion);
	}

	@Override
	@Transactional
	public WebcomponentVersion updateWebcomponentVersion(@NonNull String webcomponentUuid, @NonNull String versionTag, @NonNull WebcomponentVersionUpdateRequest request) {
		checkVersionTag(versionTag);

		var webcomponentVersion = readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(webcomponentUuid, versionTag);

		ConverterUtils.copyProperties(request, webcomponentVersion);

		return writeWebcomponentVersionPort.saveWebcomponentVersion(webcomponentVersion);
	}

	@Override
	@Transactional
	public void deleteWebcomponentVersionById(@NonNull String webcomponentUuid, @NonNull String versionTag) {
		try {
			var webcomponentVersion = readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(webcomponentUuid, versionTag);

			webcomponentVersion.setDeleted(true);

			writeWebcomponentVersionPort.saveWebcomponentVersion(webcomponentVersion);
		}
		catch (NotFoundException ignored) {}
	}

	@Override
	@Transactional
	public WebcomponentVersion scheduleMetricsUpdate(@NonNull String webcomponentUuid, @NonNull String versionTag) {
		var webcomponentVersion = readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(webcomponentUuid, versionTag);

		webcomponentVersion.setLighthouseUpdateRequired(true);

		return writeWebcomponentVersionPort.saveWebcomponentVersion(webcomponentVersion);
	}

	@Override
	public void refetchAllLighthouseMetrics() {
		writeWebcomponentVersionPort.markAllToRefetchLighthouseMetrics();
	}

	@Override
	@Transactional
	public void recalculateAllDistSizes() {
		var allWebcomponents = readWebcomponentPort.listAll();

		for(var webcomponent : allWebcomponents) {
			var allVersions = readWebcomponentVersionPort.listAllVersionsOfWebcomponent(webcomponent.getUuid());

			for (var webcomponentVersion : allVersions) {
				webcomponentVersion.setDistSizeTotalKb(
					(int) (readWorkspacePort.getDirectorySizeInBytes(
						Paths.get(webcomponentVersion.getWebcomponentUuid(), webcomponentVersion.getVersionTag(), "dist")
					) / 1024)
				);

				writeWebcomponentVersionPort.saveWebcomponentVersion(webcomponentVersion);
			}
		}
	}

	private WebcomponentVersion createDomainObject(String webcomponentUuid) {
		var webcomponentVersion = new WebcomponentVersion();

		webcomponentVersion.setWebcomponentUuid(webcomponentUuid);
		webcomponentVersion.setDeleted(false);
		webcomponentVersion.setLighthouseUpdateRequired(true);
		webcomponentVersion.setLighthouseMobilePerformanceRating(0);
		webcomponentVersion.setLighthouseDesktopPerformanceRating(0);

		return webcomponentVersion;
	}

	void checkForDuplicates(String webcomponentUuid, WebcomponentVersion webcomponentVersion) {
		try {
			readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(webcomponentUuid, webcomponentVersion.getVersionTag());
			throw new ConflictException("version " + webcomponentVersion.getVersionTag() + " of webcomponent " + webcomponentUuid + " is already published, published versions are immutable: push a new version tag");
		} catch (NotFoundException ignored) {}
	}

	/**
	 * The dist files of a version are served with a one year immutable cache lifetime and pinned by
	 * integrity hashes, so once a version has files they never change: the same files are kept as they
	 * are, different ones are refused. New files appear in one atomic step and are removed again if the
	 * surrounding transaction does not commit. Only a crash between the two leaves files without a
	 * database row: pushing the same files again succeeds, a rebuilt artefact needs
	 * {@code <workspace>/<uuid>/<version>} deleted first.
	 */
	void storeDistFiles(String webcomponentUuid, String versionTag, List<DistFile> distFiles) {
		var distPath = Paths.get(webcomponentUuid, versionTag, "dist");
		var payloads = new TreeMap<String, byte[]>();

		for(var file : distFiles) {
			var fileName = checkedFileName(distPath, file.getFileName());

			if(payloads.put(fileName, Base64.getDecoder().decode(file.getFileDataBase64())) != null) {
				throw new BadRequestException("dist file listed twice: " + fileName);
			}
		}

		var existing = readWorkspacePort.listFiles(distPath);

		if(existing.isEmpty() && !payloads.isEmpty()) {
			if(writeWorkspacePort.writeDirectoryAtomically(distPath, payloads)) {
				wipeIfTransactionDoesNotCommit(distPath);
				return;
			}
			existing = readWorkspacePort.listFiles(distPath);
		}

		if(!existing.isEmpty() && !isStored(distPath, existing, payloads)) {
			throw new ConflictException("version " + versionTag + " of webcomponent " + webcomponentUuid + " already has different dist files, published versions are immutable: push a new version tag");
		}
	}

	private void wipeIfTransactionDoesNotCommit(Path distPath) {
		if(!TransactionSynchronizationManager.isSynchronizationActive()) {
			return;
		}

		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if(status != STATUS_COMMITTED) {
					writeWorkspacePort.wipe(distPath);
				}
			}
		});
	}

	private boolean isStored(Path distPath, List<String> existing, Map<String, byte[]> payloads) {
		if(!existing.equals(List.copyOf(payloads.keySet()))) {
			return false;
		}

		return payloads.entrySet().stream().allMatch(
			entry -> Arrays.equals(readWorkspacePort.readFile(distPath.resolve(entry.getKey())), entry.getValue())
		);
	}

	// the version tag becomes a directory and a URL segment of the delivery service, "latest" is its alias
	void checkVersionTag(String versionTag) {
		if(versionTag == null || !VERSION_TAG.matcher(versionTag).matches() || "latest".equalsIgnoreCase(versionTag)) {
			throw new BadRequestException("invalid version tag, it must match [A-Za-z0-9][A-Za-z0-9._-]{0,31} and must not be 'latest'");
		}
	}

	void checkPathSegment(String segment) {
		if(segment.isEmpty() || segment.equals(".") || segment.equals("..") || segment.contains("/") || segment.contains("\\") || segment.indexOf('\0') >= 0) {
			throw new BadRequestException("invalid webcomponent id");
		}
	}

	private static String checkedFileName(Path distPath, String fileName) {
		if(fileName != null && !fileName.isEmpty() && !fileName.startsWith("/") && !fileName.contains("\\") && fileName.indexOf('\0') < 0
			&& Arrays.stream(fileName.split("/", -1)).noneMatch(segment -> segment.isEmpty() || segment.equals(".") || segment.equals(".."))) {
			var resolved = distPath.resolve(fileName).normalize();

			if(resolved.startsWith(distPath) && !resolved.equals(distPath)) {
				return fileName;
			}
		}

		throw new BadRequestException("invalid dist file name: " + fileName);
	}
}
