// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.service;

import it.bz.opendatahub.webcomponents.common.data.struct.DistSource;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.Webcomponent;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentDescriptor;
import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentVersion;
import it.bz.opendatahub.webcomponents.dataservice.application.port.in.GetWebcomponentDescriptorUseCase;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentPort;
import it.bz.opendatahub.webcomponents.dataservice.application.port.out.ReadWebcomponentVersionPort;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class WebcomponentDescriptorService implements GetWebcomponentDescriptorUseCase {
	private final ReadWebcomponentPort readWebcomponentPort;
	private final ReadWebcomponentVersionPort readWebcomponentVersionPort;
	private final DistIntegrityResolver distIntegrityResolver;
	private final String deliveryBaseUrl;

	public WebcomponentDescriptorService(ReadWebcomponentPort readWebcomponentPort, ReadWebcomponentVersionPort readWebcomponentVersionPort, DistIntegrityResolver distIntegrityResolver, @Value("${application.deliveryBaseUrl}") String deliveryBaseUrl) {
		this.readWebcomponentPort = readWebcomponentPort;
		this.readWebcomponentVersionPort = readWebcomponentVersionPort;
		this.distIntegrityResolver = distIntegrityResolver;
		this.deliveryBaseUrl = deliveryBaseUrl;
	}

	@Override
	public WebcomponentDescriptor getDescriptor(@NonNull String uuid) {
		var webcomponent = readWebcomponentPort.getWebcomponentById(uuid);

		return describe(webcomponent, readWebcomponentVersionPort.getLatestVersionOfWebcomponent(webcomponent.getUuid()));
	}

	@Override
	public WebcomponentDescriptor getDescriptor(@NonNull String uuid, @NonNull String versionTag) {
		var webcomponent = readWebcomponentPort.getWebcomponentById(uuid);

		return describe(webcomponent, readWebcomponentVersionPort.getSpecificVersionOfWebcomponent(webcomponent.getUuid(), versionTag));
	}

	private WebcomponentDescriptor describe(Webcomponent webcomponent, WebcomponentVersion version) {
		var descriptor = new WebcomponentDescriptor();

		descriptor.setUuid(webcomponent.getUuid());
		descriptor.setShortName(webcomponent.getShortName());
		descriptor.setTitle(webcomponent.getTitle());
		descriptor.setHidden(webcomponent.getHidden());
		descriptor.setAuthors(webcomponent.getAuthors());

		descriptor.setVersionTag(version.getVersionTag());
		descriptor.setReleaseTimestamp(version.getReleaseTimestamp());
		descriptor.setDistSizeTotalKb(version.getDistSizeTotalKb());
		descriptor.setTagName(version.getConfiguration().getTagName());
		descriptor.setOptions(version.getConfiguration().getOptions());
		descriptor.setScripts(scripts(webcomponent.getUuid(), version));

		return descriptor;
	}

	/** The scripts the embed code includes, at the URL of this very version, which never changes. */
	private List<WebcomponentDescriptor.Script> scripts(String webcomponentUuid, WebcomponentVersion version) {
		var dist = version.getDist();
		var scripts = new ArrayList<WebcomponentDescriptor.Script>();

		if(dist.getScripts().isEmpty()) {
			dist.getFiles().forEach(file -> scripts.add(script(webcomponentUuid, version.getVersionTag(), file, null)));
		}
		else {
			for(DistSource source : dist.getScripts()) {
				scripts.add(script(webcomponentUuid, version.getVersionTag(), source.getFile(), source.getParameter()));
			}
		}

		var integrity = integrityOf(version, scripts.stream().map(WebcomponentDescriptor.Script::getFile).toList());
		scripts.forEach(script -> script.setIntegrity(integrity.get(script.getFile())));

		return scripts;
	}

	/** Only the scripts are hashed; what had to be computed is stored, so a version is hashed on its first read only. */
	private Map<String, String> integrityOf(WebcomponentVersion version, List<String> files) {
		var integrity = distIntegrityResolver.resolve(version, files);

		try {
			distIntegrityResolver.store(version, integrity);
		} catch (RuntimeException e) {
			log.warn("the integrity of version {} of webcomponent {} could not be stored, it is computed again on the next read", version.getVersionTag(), version.getWebcomponentUuid(), e);
		}

		return integrity;
	}

	private WebcomponentDescriptor.Script script(String webcomponentUuid, String versionTag, String file, String parameter) {
		var script = new WebcomponentDescriptor.Script();

		script.setFile(file);
		script.setUrl(deliveryBaseUrl + "/" + encodePath(webcomponentUuid) + "/" + encodePath(versionTag) + "/" + encodePath(file));
		script.setParameter(parameter == null || parameter.isBlank() ? null : parameter);

		return script;
	}

	/** Each segment percent-encoded, the separators kept: a file name may have subdirectories. */
	private static String encodePath(String path) {
		return Arrays.stream(path.split("/", -1))
			.map(segment -> UriUtils.encodePathSegment(segment, StandardCharsets.UTF_8))
			.collect(Collectors.joining("/"));
	}
}
