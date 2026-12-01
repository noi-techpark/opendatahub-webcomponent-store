// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.port.out;

import lombok.NonNull;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

public interface ReadWorkspacePort {
	/** A file below the workspace root; a path outside it or a missing file is not found. */
	byte[] readFile(@NonNull Path path);

	/** A regular file below the workspace root, streamed; devices, directories and paths outside it are not found. */
	InputStream openRegularFile(@NonNull Path path);

	/** Regular files below the directory, relative and with '/' separators; empty if it does not exist. */
	List<String> listFiles(@NonNull Path directory);

	long getDirectorySizeInBytes(@NonNull Path path);
}
