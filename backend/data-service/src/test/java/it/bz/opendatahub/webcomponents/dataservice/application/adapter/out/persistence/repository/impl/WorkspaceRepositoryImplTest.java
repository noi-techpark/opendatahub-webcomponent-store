// SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>
//
// SPDX-License-Identifier: AGPL-3.0-or-later

package it.bz.opendatahub.webcomponents.dataservice.application.adapter.out.persistence.repository.impl;

import it.bz.opendatahub.webcomponents.dataservice.config.WorkspaceConfiguration;
import lombok.SneakyThrows;
import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.*;

class WorkspaceRepositoryImplTest {
	private static final Path TESTDATA_PATH = Paths.get(".", "testdata");

	private WorkspaceRepositoryImpl workspaceRepository;

	@BeforeEach
	void setUp() throws IOException {
		FileUtils.deleteQuietly(TESTDATA_PATH.toFile());
		FileUtils.forceMkdir(TESTDATA_PATH.toFile());

		var config = new WorkspaceConfiguration();
		config.setPath(TESTDATA_PATH.toString());

		workspaceRepository = new WorkspaceRepositoryImpl(config);
	}

	@Test
	void readFileThrowsIfNullArgument() {
		assertThatNullPointerException().isThrownBy(
			() -> workspaceRepository.readFile(null)
		);
	}

	@Test
	void readFileThrowsIfNonExistingFile() {
		var thePath = Paths.get(TESTDATA_PATH.toString(), "readFileThrowsIfNonExistingFile");

		assertThatIOException().isThrownBy(
			() -> workspaceRepository.readFile(thePath)
		);
	}

	@Test
	@SneakyThrows(IOException.class)
	void readFileReturnsDataForExistingfile() {
		var thePath = Paths.get(TESTDATA_PATH.toString(), "readFileReturnsDataForExistingfile");

		FileUtils.writeByteArrayToFile(thePath.toFile(), "theContent".getBytes());

		assertThat(new String(workspaceRepository.readFile(Paths.get("readFileReturnsDataForExistingfile")))).isEqualTo("theContent");
	}

	@Test
	void readFileRefusesAPathLeavingTheWorkspace() throws IOException {
		FileUtils.writeByteArrayToFile(TESTDATA_PATH.resolve("A").resolve("TAG").resolve("dist").resolve("widget.js").toFile(), "x".getBytes());

		for(var path : new Path[]{
			Paths.get("A", "TAG", "dist", "../../../../etc/hostname"),
			Paths.get("..", "pom.xml"),
			Paths.get("/etc/hostname"),
		}) {
			assertThatThrownBy(() -> workspaceRepository.readFile(path)).as(path.toString()).isInstanceOfAny(IllegalArgumentException.class, IOException.class);
			assertThatThrownBy(() -> workspaceRepository.openRegularFile(path)).as(path.toString()).isInstanceOfAny(IllegalArgumentException.class, IOException.class);
		}
	}

	@Test
	void readFileRefusesASymbolicLinkLeadingOutOfTheWorkspace() throws IOException {
		var outside = Files.createTempFile("outside-the-workspace", ".txt");
		try {
			Files.writeString(outside, "secret");
			Files.createDirectories(TESTDATA_PATH.resolve("A"));
			Files.createSymbolicLink(TESTDATA_PATH.resolve("A").resolve("link.js"), outside.toAbsolutePath());

			assertThatIOException().isThrownBy(() -> workspaceRepository.readFile(Paths.get("A", "link.js")));
			assertThatIOException().isThrownBy(() -> workspaceRepository.openRegularFile(Paths.get("A", "link.js")));
		} finally {
			Files.deleteIfExists(outside);
		}
	}

	@Test
	void openRegularFileRefusesADirectoryOrADevice() throws IOException {
		Files.createDirectories(TESTDATA_PATH.resolve("A").resolve("dir.js"));

		assertThatIOException().isThrownBy(() -> workspaceRepository.openRegularFile(Paths.get("A", "dir.js")));

		var zero = Paths.get("/dev/zero");
		if(Files.exists(zero)) {
			Files.createSymbolicLink(TESTDATA_PATH.resolve("A").resolve("zero.js"), zero);
			assertThatIOException().isThrownBy(() -> workspaceRepository.openRegularFile(Paths.get("A", "zero.js")));
		}
	}

	@Test
	void openRegularFileStreamsAFileInsideTheWorkspace() throws IOException {
		FileUtils.writeByteArrayToFile(TESTDATA_PATH.resolve("A").resolve("sub").resolve("chunk.js").toFile(), "two".getBytes());

		try (var in = workspaceRepository.openRegularFile(Paths.get("A", "sub/chunk.js"))) {
			assertThat(new String(in.readAllBytes())).isEqualTo("two");
		}
	}

	@Test
	void writeFileThrowsIfNullArgument() {
		assertThatNullPointerException().isThrownBy(
			() -> workspaceRepository.writeFile(null, new byte[0])
		);
	}

	@Test
	@SneakyThrows(IOException.class)
	void writeFileDoesNotThrowIfAlreadyExists() {
		var thePath = Paths.get(TESTDATA_PATH.toString(), "writeFileDoesNotThrowIfAlreadyExists");

		FileUtils.writeByteArrayToFile(thePath.toFile(), "theContent".getBytes());

		assertThatCode(
			() -> workspaceRepository.writeFile(Paths.get("writeFileDoesNotThrowIfAlreadyExists"), "theNewContent".getBytes())
		).doesNotThrowAnyException();
	}

	@Test
	@SneakyThrows(IOException.class)
	void writeFileDoesActuallyWriteTheFile() {
		var thePath = Paths.get(TESTDATA_PATH.toString(), "writeFileDoesActuallyWriteTheFile");

		FileUtils.writeByteArrayToFile(thePath.toFile(), "theContent".getBytes());

		workspaceRepository.writeFile(Paths.get("writeFileDoesActuallyWriteTheFile"), "theNewContent".getBytes());

		assertThat(new String(FileUtils.readFileToByteArray(thePath.toFile()))).isEqualTo("theNewContent");
	}

	@Test
	void deletePathThrowsIfNullArgument() {
		assertThatNullPointerException().isThrownBy(
			() -> workspaceRepository.deletePath(null)
		);
	}

	@Test
	void deletePathDoesNotThrowIfNotExists() {
		assertThatCode(
			() -> workspaceRepository.deletePath(Paths.get("deletePathDoesNotThrowIfNotExists"))
		).doesNotThrowAnyException();
	}

	@Test
	@SneakyThrows(IOException.class)
	void deletePathDoesActuallyDeleteThePathIfPathIsAFile() {
		var thePath = Paths.get(TESTDATA_PATH.toString(), "deletePathDoesActuallyDeleteThePathIfPathIsAFile");

		FileUtils.writeByteArrayToFile(thePath.toFile(), "theContent".getBytes());

		assertThat(thePath.toFile().exists()).isTrue();

		workspaceRepository.deletePath(Paths.get("deletePathDoesActuallyDeleteThePathIfPathIsAFile"));

		assertThat(thePath.toFile().exists()).isFalse();
	}

	@Test
	@SneakyThrows(IOException.class)
	void deletePathDoesActuallyDeleteThePathIfPathIsADirectory() {
		var thePath = Paths.get(TESTDATA_PATH.toString(), "deletePathDoesActuallyDeleteThePathIfPathIsADirectory");

		FileUtils.forceMkdir(thePath.toFile());

		assertThat(thePath.toFile().exists()).isTrue();

		workspaceRepository.deletePath(Paths.get("deletePathDoesActuallyDeleteThePathIfPathIsADirectory"));

		assertThat(thePath.toFile().exists()).isFalse();
	}

	@Test
	void getDirectorySizeInBytesThrowsIfNullArgument() {
		assertThatNullPointerException().isThrownBy(
			() -> workspaceRepository.getDirectorySizeInBytes(null)
		);
	}

	@Test
	@SneakyThrows(IOException.class)
	void getDirectorySizeInBytesDoesReturnSizeForExistingDirectory() {
		var thePath = Paths.get(TESTDATA_PATH.toString(), "getDirectorySizeInBytesDoesReturnSizeForExistingDirectory");

		FileUtils.forceMkdir(thePath.toFile());

		FileUtils.writeByteArrayToFile(Paths.get(thePath.toString(), "a.file").toFile(), "theContent".getBytes());

		assertThat(workspaceRepository.getDirectorySizeInBytes(Paths.get("getDirectorySizeInBytesDoesReturnSizeForExistingDirectory"))).isEqualTo(10);
	}

	@Test
	void getDirectorySizeInBytesDoesReturnZeroIfPathDoesNotExist() {
		assertThat(workspaceRepository.getDirectorySizeInBytes(Paths.get("getDirectorySizeInBytesDoesReturnZeroIfPathDoesNotExist"))).isZero();
	}

	@Test
	@SneakyThrows(IOException.class)
	void getDirectorySizeInBytesThrowsIfPathIsAFile() {
		var thePath = Paths.get(TESTDATA_PATH.toString(), "getDirectorySizeInBytesThrowsIfPathIsAFile");

		FileUtils.forceMkdir(thePath.toFile());

		FileUtils.writeByteArrayToFile(Paths.get(thePath.toString(), "a.file").toFile(), "theContent".getBytes());

		assertThatIllegalArgumentException().isThrownBy(
			() -> workspaceRepository.getDirectorySizeInBytes(Paths.get("getDirectorySizeInBytesThrowsIfPathIsAFile", "a.file"))
		);
	}

	@Test
	@SneakyThrows(IOException.class)
	void listFilesReturnsSortedRelativeFilesRecursively() {
		var dir = Paths.get(TESTDATA_PATH.toString(), "listFiles");

		FileUtils.writeByteArrayToFile(dir.resolve("widget.js").toFile(), "a".getBytes());
		FileUtils.writeByteArrayToFile(dir.resolve("chunks/b.js").toFile(), "b".getBytes());

		assertThat(workspaceRepository.listFiles(Paths.get("listFiles"))).containsExactly("chunks/b.js", "widget.js");
	}

	@Test
	@SneakyThrows(IOException.class)
	void listFilesReturnsNothingIfDirectoryDoesNotExist() {
		assertThat(workspaceRepository.listFiles(Paths.get("listFilesNope"))).isEmpty();
	}

	@Test
	@SneakyThrows(IOException.class)
	void writeDirectoryAtomicallyCreatesTheDirectoryAndLeavesNoStagingBehind() {
		var created = workspaceRepository.writeDirectoryAtomically(
			Paths.get("A", "TAG", "dist"),
			java.util.Map.of("widget.js", "one".getBytes(), "sub/chunk.js", "two".getBytes())
		);

		assertThat(created).isTrue();
		assertThat(workspaceRepository.listFiles(Paths.get("A", "TAG", "dist"))).containsExactly("sub/chunk.js", "widget.js");
		assertThat(new String(workspaceRepository.readFile(Paths.get("A", "TAG", "dist", "sub/chunk.js")))).isEqualTo("two");
		assertThat(TESTDATA_PATH.resolve("A").resolve("TAG").toFile().list()).containsExactly("dist");
	}

	@Test
	@SneakyThrows(IOException.class)
	void writeDirectoryAtomicallyKeepsExistingFilesAndReportsIt() {
		workspaceRepository.writeDirectoryAtomically(Paths.get("A", "TAG", "dist"), java.util.Map.of("widget.js", "one".getBytes()));

		var created = workspaceRepository.writeDirectoryAtomically(Paths.get("A", "TAG", "dist"), java.util.Map.of("widget.js", "changed".getBytes()));

		assertThat(created).isFalse();
		assertThat(new String(workspaceRepository.readFile(Paths.get("A", "TAG", "dist", "widget.js")))).isEqualTo("one");
		assertThat(TESTDATA_PATH.resolve("A").resolve("TAG").toFile().list()).containsExactly("dist");
	}

	@Test
	@SneakyThrows(IOException.class)
	void writeDirectoryAtomicallyReplacesAnEmptyDirectory() {
		FileUtils.forceMkdir(TESTDATA_PATH.resolve("A").resolve("TAG").resolve("dist").toFile());

		var created = workspaceRepository.writeDirectoryAtomically(Paths.get("A", "TAG", "dist"), java.util.Map.of("widget.js", "one".getBytes()));

		assertThat(created).isTrue();
		assertThat(workspaceRepository.listFiles(Paths.get("A", "TAG", "dist"))).containsExactly("widget.js");
	}

	@Test
	void writeDirectoryAtomicallyRefusesNamesOutsideTheDirectoryAndWritesNothing() {
		for(var name : new String[]{"../x.js", "/tmp/x.js", "a/../../x.js", ".."}) {
			assertThatIllegalArgumentException().as(name).isThrownBy(
				() -> workspaceRepository.writeDirectoryAtomically(Paths.get("A", "TAG", "dist"), java.util.Map.of(name, "x".getBytes()))
			);
		}

		assertThat(workspaceRepository.getDirectorySizeInBytes(Paths.get("A"))).isZero();
		assertThat(TESTDATA_PATH.resolve("A").resolve("TAG").toFile().list()).isEmpty();
		assertThat(TESTDATA_PATH.resolve("x.js").toFile()).doesNotExist();
	}

	@Test
	void writeDirectoryAtomicallyRefusesADirectoryOutsideTheWorkspace() {
		assertThatIllegalArgumentException().isThrownBy(
			() -> workspaceRepository.writeDirectoryAtomically(Paths.get("..", "escape"), java.util.Map.of("x.js", "x".getBytes()))
		);
	}

	@Test
	@SneakyThrows(IOException.class)
	void writeDirectoryAtomicallyReplacesALeftoverWithoutRegularFiles() {
		FileUtils.forceMkdir(TESTDATA_PATH.resolve("A").resolve("TAG").resolve("dist").resolve("empty-sub").toFile());

		var created = workspaceRepository.writeDirectoryAtomically(Paths.get("A", "TAG", "dist"), java.util.Map.of("widget.js", "one".getBytes()));

		assertThat(created).isTrue();
		assertThat(workspaceRepository.listFiles(Paths.get("A", "TAG", "dist"))).containsExactly("widget.js");
	}
}
