// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.common.data.struct.Dist;
import it.bz.opendatahub.webcomponents.common.data.struct.DistSource;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.DistFileName;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.SubresourceIntegrity;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentVersion;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWorkspacePort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.WriteWebcomponentVersionPort;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.NotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The integrity of the dist files of a version: the stored value if there is one, otherwise the digest of
 * the published file, which the caller then stores. The files of a version never change, so both are the same
 * value and each file is hashed once.
 */
@Slf4j
@Component
public class DistIntegrityResolver {
	private final ReadWorkspacePort readWorkspacePort;
	private final WriteWebcomponentVersionPort writeWebcomponentVersionPort;
	private final long maxFileBytes;

	public DistIntegrityResolver(ReadWorkspacePort readWorkspacePort, WriteWebcomponentVersionPort writeWebcomponentVersionPort, @Value("${application.integrity.max-file-size:50MB}") DataSize maxFileSize) {
		this.readWorkspacePort = readWorkspacePort;
		this.writeWebcomponentVersionPort = writeWebcomponentVersionPort;
		this.maxFileBytes = maxFileSize.toBytes();
	}

	/**
	 * The integrity of the named files of the version, the stored value or else the digest of the file. A name
	 * without a value is a file that is missing, not regular, too large or named outside the dist directory.
	 */
	public Map<String, String> resolve(WebcomponentVersion version, Collection<String> fileNames) {
		var stored = storedIntegrity(version.getDist());
		var resolved = new LinkedHashMap<String, String>();

		for(var fileName : fileNames) {
			Optional.ofNullable(stored.get(fileName))
				.or(() -> compute(version, fileName))
				.ifPresent(integrity -> resolved.put(fileName, integrity));
		}

		return resolved;
	}

	/** Adds the values the version has not stored yet and saves it if there are any; stored values are never replaced or removed. */
	public void store(WebcomponentVersion version, Map<String, String> integrity) {
		var dist = version.getDist();
		var merged = new LinkedHashMap<>(storedIntegrity(dist));
		var storedCount = merged.size();

		integrity.forEach(merged::putIfAbsent);

		if(merged.size() > storedCount) {
			// a new Dist, not a changed one: the jsonb type compares by identity and keeps the loaded instance as its snapshot, so a mutated one is never written
			version.setDist(Dist.of(dist.getBasePath(), dist.getFiles(), dist.getScripts(), merged));
			writeWebcomponentVersionPort.saveWebcomponentVersion(version);
		}
	}

	/** Every file the dist lists, the declared scripts included. */
	public static Set<String> allFileNames(Dist dist) {
		var names = new LinkedHashSet<>(dist.getFiles());

		for(DistSource script : dist.getScripts()) {
			names.add(script.getFile());
		}

		return names;
	}

	private static Map<String, String> storedIntegrity(Dist dist) {
		return dist.getIntegrity() == null ? Map.of() : dist.getIntegrity();
	}

	private Optional<String> compute(WebcomponentVersion version, String fileName) {
		var where = "dist file '" + fileName + "' of version " + version.getVersionTag() + " of webcomponent " + version.getWebcomponentUuid();

		if(!DistFileName.isValid(fileName)) {
			log.warn("{} has an invalid name, it gets no integrity", where);
			return Optional.empty();
		}

		var path = Paths.get(version.getWebcomponentUuid(), version.getVersionTag(), "dist", fileName);

		try (var in = readWorkspacePort.openRegularFile(path)) {
			return Optional.of(SubresourceIntegrity.of(in, maxFileBytes));
		} catch (NotFoundException e) {
			log.warn("{} is not a regular file in the workspace, it gets no integrity", where);
		} catch (SubresourceIntegrity.TooLargeException e) {
			log.warn("{} is larger than {} bytes, it gets no integrity", where, maxFileBytes);
		} catch (IOException e) {
			log.warn("{} could not be read, it gets no integrity", where, e);
		}

		return Optional.empty();
	}
}
