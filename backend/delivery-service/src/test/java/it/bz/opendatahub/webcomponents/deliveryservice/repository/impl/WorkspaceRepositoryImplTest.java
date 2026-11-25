// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.deliveryservice.repository.impl;

import it.bz.opendatahub.webcomponents.deliveryservice.config.WorkspaceConfiguration;
import it.bz.opendatahub.webcomponents.deliveryservice.exception.impl.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class WorkspaceRepositoryImplTest {
	@TempDir
	Path tmp;

	private WorkspaceRepositoryImpl repository(Path workspace) {
		var config = new WorkspaceConfiguration();
		config.setPath(workspace.toString());
		return new WorkspaceRepositoryImpl(config);
	}

	@Test
	void readsAFileBelowTheWorkspace() throws IOException {
		var workspace = Files.createDirectory(tmp.resolve("workspace"));
		Files.createDirectories(workspace.resolve("w/v1/dist"));
		Files.writeString(workspace.resolve("w/v1/dist/widget.js"), "one");

		assertThat(repository(workspace).readFile(Path.of("w", "v1", "dist", "widget.js"))).isEqualTo("one".getBytes());
	}

	@Test
	void doesNotReadOutsideTheWorkspace() throws IOException {
		var workspace = Files.createDirectory(tmp.resolve("workspace"));
		Files.writeString(tmp.resolve("secret.txt"), "secret");

		assertThatExceptionOfType(NotFoundException.class).isThrownBy(
			() -> repository(workspace).readFile(Path.of("..", "secret.txt"))
		);
	}
}
