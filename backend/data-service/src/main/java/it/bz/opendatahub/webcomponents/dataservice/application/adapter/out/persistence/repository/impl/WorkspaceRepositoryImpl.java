// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence.repository.impl;

import it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence.repository.WorkspaceRepository;
import it.bz.opendatahub.webcomponents.dataservice.config.WorkspaceConfiguration;
import lombok.NonNull;
import org.apache.commons.io.FileUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.StandardCopyOption;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class WorkspaceRepositoryImpl implements WorkspaceRepository {
    private final WorkspaceConfiguration workspaceConfiguration;

    @Autowired
    public WorkspaceRepositoryImpl(final WorkspaceConfiguration workspaceConfiguration) {
        this.workspaceConfiguration = workspaceConfiguration;
    }

	@Override
	public byte[] readFile(@NonNull Path path) throws IOException {
		try (var in = openRegularFile(path)) {
			return in.readAllBytes();
		}
	}

	@Override
	public InputStream openRegularFile(@NonNull Path path) throws IOException {
		return Files.newInputStream(regularFileBelowRoot(path), LinkOption.NOFOLLOW_LINKS);
	}

	/**
	 * The real path of a regular file inside the workspace. Names come from database rows, so a {@code ..}
	 * segment, a symbolic link leading out of the workspace and a device or directory are all refused.
	 */
	private Path regularFileBelowRoot(Path path) throws IOException {
		var root = Paths.get(workspaceConfiguration.getPath()).toAbsolutePath().normalize();
		var lexical = resolveBelow(root, path.toString());
		var real = lexical.toRealPath();

		if (!real.startsWith(root.toRealPath()) || !Files.isRegularFile(real, LinkOption.NOFOLLOW_LINKS)) {
			throw new NoSuchFileException(path.toString(), null, "not a regular file inside the workspace");
		}

		return real;
	}

	@Override
	public void writeFile(@NonNull Path path, byte[] data) throws IOException {
		var localPath = Paths.get(workspaceConfiguration.getPath(), path.toString());

		FileUtils.writeByteArrayToFile(localPath.toFile(), data);
	}

	@Override
	public boolean writeDirectoryAtomically(@NonNull Path directory, @NonNull Map<String, byte[]> files) throws IOException {
		var root = Paths.get(workspaceConfiguration.getPath()).toAbsolutePath().normalize();
		var target = resolveBelow(root, directory.toString());
		var parent = target.getParent();

		Files.createDirectories(parent);
		// a sibling, so the move stays on one file system; created with the default mode, the delivery service reads it
		var staging = Files.createDirectory(parent.resolve(".publish-" + UUID.randomUUID()));

		try {
			for (var file : files.entrySet()) {
				var path = resolveBelow(staging, file.getKey());

				Files.createDirectories(path.getParent());
				Files.write(path, file.getValue());
			}

			if (hasFiles(target)) {
				return false;
			}
			// without regular files it is a leftover that a move onto a non-empty directory would trip over
			FileUtils.deleteQuietly(target.toFile());

			try {
				Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
				return true;
			} catch (IOException e) {
				if (hasFiles(target)) {
					return false;
				}
				throw e;
			}
		} finally {
			FileUtils.deleteQuietly(staging.toFile());
		}
	}

	private static Path resolveBelow(Path base, String relative) {
		var resolved = base.resolve(relative).normalize();

		if (!resolved.startsWith(base) || resolved.equals(base)) {
			throw new IllegalArgumentException("path leaves its directory: " + relative);
		}

		return resolved;
	}

	private static boolean hasFiles(Path directory) throws IOException {
		if (!Files.isDirectory(directory)) {
			return false;
		}

		try (var entries = Files.walk(directory)) {
			return entries.anyMatch(Files::isRegularFile);
		}
	}

	@Override
	public void deletePath(@NonNull Path path) {
		var localPath = Paths.get(workspaceConfiguration.getPath(), path.toString());

		FileUtils.deleteQuietly(localPath.toFile());
	}

	@Override
	public List<String> listFiles(@NonNull Path directory) throws IOException {
		var root = Paths.get(workspaceConfiguration.getPath(), directory.toString());

		if (!Files.isDirectory(root)) {
			return List.of();
		}

		try (var files = Files.walk(root)) {
			return files
				.filter(Files::isRegularFile)
				.map(file -> root.relativize(file).toString().replace('\\', '/'))
				.sorted()
				.toList();
		}
	}

	@Override
	public long getDirectorySizeInBytes(@NonNull Path path) throws IllegalArgumentException {
		var localPath = Paths.get(workspaceConfiguration.getPath(), path.toString());

		var file = localPath.toFile();

		if(!file.exists()) {
			return 0;
		}

		return FileUtils.sizeOfDirectory(file);
	}
}
