// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.port.in;

import it.bz.opendatahub.webcomponents.dataservice.application.domain.WebcomponentDescriptor;
import lombok.NonNull;

public interface GetWebcomponentDescriptorUseCase {
	/** The descriptor of the newest version, with that version's tag (never "latest"). */
	WebcomponentDescriptor getDescriptor(@NonNull String uuid);

	WebcomponentDescriptor getDescriptor(@NonNull String uuid, @NonNull String versionTag);
}
