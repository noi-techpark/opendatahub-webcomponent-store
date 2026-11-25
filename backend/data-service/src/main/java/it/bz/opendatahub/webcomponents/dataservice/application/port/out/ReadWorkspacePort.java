// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.port.out;

import lombok.NonNull;

import java.nio.file.Path;
import java.util.List;

public interface ReadWorkspacePort {
	byte[] readFile(@NonNull Path path);

	/** Regular files below the directory, relative and with '/' separators; empty if it does not exist. */
	List<String> listFiles(@NonNull Path directory);

	long getDirectorySizeInBytes(@NonNull Path path);
}
