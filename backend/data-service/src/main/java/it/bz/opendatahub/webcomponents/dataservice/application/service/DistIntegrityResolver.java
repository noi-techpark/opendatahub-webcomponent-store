// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.common.data.struct.Dist;
import it.bz.opendatahub.webcomponents.common.data.struct.DistSource;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.SubresourceIntegrity;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWorkspacePort;
import it.bz.opendatahub.webcomponents.dataservice.exception.impl.NotFoundException;
import org.springframework.stereotype.Component;

import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The integrity of the dist files of a version: the stored value if there is one, otherwise the digest of
 * the published file. The files of a version never change, so both are the same value.
 */
@Component
public class DistIntegrityResolver {
	private final ReadWorkspacePort readWorkspacePort;

	public DistIntegrityResolver(ReadWorkspacePort readWorkspacePort) {
		this.readWorkspacePort = readWorkspacePort;
	}

	/** Every file the dist lists, by name; a listed file that is missing in the workspace has no entry. */
	public Map<String, String> resolve(String webcomponentUuid, String versionTag, Dist dist) {
		var resolved = new LinkedHashMap<String, String>();
		var storedIntegrity = dist.getIntegrity() == null ? Map.<String, String>of() : dist.getIntegrity();

		for(var file : fileNames(dist)) {
			var stored = storedIntegrity.get(file);

			if(stored != null) {
				resolved.put(file, stored);
				continue;
			}

			try {
				resolved.put(file, SubresourceIntegrity.of(readWorkspacePort.readFile(Paths.get(webcomponentUuid, versionTag, "dist", file))));
			} catch (NotFoundException ignored) {
				// a listed file that was never published has no integrity, the descriptor says so
			}
		}

		return resolved;
	}

	static Set<String> fileNames(Dist dist) {
		var names = new LinkedHashSet<>(dist.getFiles());

		for(DistSource script : dist.getScripts()) {
			names.add(script.getFile());
		}

		return names;
	}
}
