// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.port.out;

import lombok.NonNull;

import java.nio.file.Path;
import java.util.Map;

public interface WriteWorkspacePort {
	void writeFile(@NonNull Path path, byte[] data);

	/**
	 * Creates the directory with all its files in one atomic step, so a reader never sees a part of it.
	 * Nothing is written and false is returned if the directory already has files; the file names are
	 * relative and must stay below the directory.
	 */
	boolean writeDirectoryAtomically(@NonNull Path directory, @NonNull Map<String, byte[]> files);

	void wipe(@NonNull Path path);
}
