// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.port.in;

public interface RecalculateAllIntegritiesUseCase {
	/** Stores the integrity of every dist file of every version that has none yet; stored hashes are never replaced or removed. */
	void recalculateAllIntegrities();
}
