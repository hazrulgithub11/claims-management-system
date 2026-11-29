package com.claimsplatform.documents.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.shared.config.AppProperties;
import com.claimsplatform.shared.error.NotFoundException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;

class LocalDiskDocumentStorageTest {

	@TempDir
	Path tempDir;

	private static LocalDiskDocumentStorage storageAt(Path dir) {
		return new LocalDiskDocumentStorage(new AppProperties(null, null, new AppProperties.Storage(dir.toString()), null, null));
	}

	@Test
	void createsMissingRootStoresLoadsAndDeletesDocument() throws Exception {
		Path storageRoot = tempDir.resolve("nested/uploads");
		LocalDiskDocumentStorage storage = storageAt(storageRoot);
		assertThat(Files.isDirectory(storageRoot)).isTrue();

		byte[] payload = "%PDF-1.7 test content".getBytes(StandardCharsets.UTF_8);
		String key = storage.store(42L, "pdf", new ByteArrayInputStream(payload));

		assertThat(key).matches("^42/[0-9a-f-]{36}\\.pdf$");
		assertThat(Files.exists(storageRoot.resolve(key))).isTrue();

		Resource resource = storage.load(key);
		assertThat(resource.getContentAsByteArray()).isEqualTo(payload);

		storage.delete(key);
		assertThat(Files.exists(storageRoot.resolve(key))).isFalse();

		assertThatThrownBy(() -> storage.load(key))
				.isInstanceOf(NotFoundException.class);
	}

	@Test
	void rejectsPathTraversalAndAbsolutePaths() {
		LocalDiskDocumentStorage storage = storageAt(tempDir);

		assertThatThrownBy(() -> storage.load("../outside.pdf"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> storage.load("42/../../outside.pdf"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> storage.load("..\\outside.pdf"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> storage.load("/etc/passwd"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> storage.load("   "))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void failsFastWhenConfiguredRootIsNotADirectory() throws Exception {
		Path filePath = tempDir.resolve("not-a-dir");
		Files.writeString(filePath, "hello");

		assertThatThrownBy(() -> storageAt(filePath))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("not a directory");
	}
}
