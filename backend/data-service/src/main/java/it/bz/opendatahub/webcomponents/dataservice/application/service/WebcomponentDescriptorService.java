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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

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
		var integrity = distIntegrityResolver.resolve(webcomponentUuid, version.getVersionTag(), dist);
		var scripts = new ArrayList<WebcomponentDescriptor.Script>();

		if(dist.getScripts().isEmpty()) {
			dist.getFiles().forEach(file -> scripts.add(script(webcomponentUuid, version.getVersionTag(), file, null, integrity.get(file))));
		}
		else {
			for(DistSource source : dist.getScripts()) {
				scripts.add(script(webcomponentUuid, version.getVersionTag(), source.getFile(), source.getParameter(), integrity.get(source.getFile())));
			}
		}

		return scripts;
	}

	private WebcomponentDescriptor.Script script(String webcomponentUuid, String versionTag, String file, String parameter, String integrity) {
		var script = new WebcomponentDescriptor.Script();

		script.setFile(file);
		script.setUrl(deliveryBaseUrl + "/" + webcomponentUuid + "/" + versionTag + "/" + file);
		script.setIntegrity(integrity);
		script.setParameter(parameter == null || parameter.isBlank() ? null : parameter);

		return script;
	}
}
