// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.port.in;

import it.bz.opendatahub.webcomponents.dataservice.application.domain.Webcomponent;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.Setter;

public interface UpdateWebcomponentHiddenUseCase {
	Webcomponent updateHidden(@NonNull String webcomponentUuid, @NonNull WebcomponentHiddenUpdateRequest request);

	@Getter
	@Setter
	@AllArgsConstructor
	@NoArgsConstructor
	class WebcomponentHiddenUpdateRequest {
		@NotNull
		private Boolean hidden;
	}
}
