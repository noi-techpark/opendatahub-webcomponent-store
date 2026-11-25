// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence.repository;

import lombok.NonNull;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public interface WorkspaceRepository {
    byte[] readFile(@NonNull Path path) throws IOException;

    void writeFile(@NonNull Path path, byte[] data) throws IOException;

    boolean writeDirectoryAtomically(@NonNull Path directory, @NonNull Map<String, byte[]> files) throws IOException;

    void deletePath(@NonNull Path path);

    List<String> listFiles(@NonNull Path directory) throws IOException;

    long getDirectorySizeInBytes(@NonNull Path path);
}
