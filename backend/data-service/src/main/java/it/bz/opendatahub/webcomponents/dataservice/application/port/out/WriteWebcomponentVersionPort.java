// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.port.out;

import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentVersion;
import lombok.NonNull;

public interface WriteWebcomponentVersionPort {
	WebcomponentVersion saveWebcomponentVersion(@NonNull WebcomponentVersion webcomponentVersion);

	/** Serializes writers of one version until the end of the current transaction; a later one waits here. */
	void lockVersion(@NonNull String webcomponentUuid, @NonNull String versionTag);

	void markAllToRefetchLighthouseMetrics();
}
