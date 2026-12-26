package org.dempsay.aether.store.fs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import org.dempsay.aether.api.access.AetherPrincipal;
import org.dempsay.aether.api.annotations.Singleton;
import org.dempsay.aether.api.failure.AetherFailure;
import org.dempsay.aether.api.failure.AetherException;
import org.dempsay.aether.api.store.AetherPersisted;
import org.dempsay.aether.api.store.UpdateOptions;
import org.dempsay.utils.exceptional.api.ExceptionalResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class TestFileSystemAetherSingletonStore {
    @TempDir
    private Path root;

    private FileSystemAetherSingletonStore<Config> store;
    private AetherPrincipal system;
    private AtomicReference<Exception> error;

    @BeforeEach
    void setUp() {
        store = new FileSystemAetherSingletonStore<>(root, Config.class);
        system = AetherPrincipal.system();
        error = new AtomicReference<>();
    }

    @Test
    void singletonLifecycle() {
        final AetherPersisted<Config> created =
                store.create(error::set, system, new Config("dark")).response();
        assertEquals(FileSystemAetherSingletonStore.SINGLETON_ID, created.metadata().id());
        assertEquals("dark", store.read(error::set, system).response().resource().theme());

        final String version = created.metadata().version();
        store.update(error::set, system, new Config("light"), version, UpdateOptions.defaults());
        assertEquals("light", store.read(error::set, system).response().resource().theme());

        assertTrue(store.create(error::set, system, new Config("again")).wasError());
        assertInstanceOf(AetherException.class, error.get());
        assertEquals(AetherFailure.Conflict, ((AetherException) error.get()).failure());

        assertTrue(store.delete(error::set, system).wasNoError());
        assertTrue(store.read(error::set, system).wasError());
    }

    @Test
    void corruptSingletonReturnsInternal() throws IOException {
        store.create(error::set, system, new Config("dark"));
        final Path document = root.resolve("Config").resolve(FileSystemPaths.SINGLETON_FILE);
        Files.write(document, new byte[0]);
        error.set(null);

        final ExceptionalResponse<AetherPersisted<Config>> response = store.read(error::set, system);

        assertTrue(response.wasError());
        assertInstanceOf(AetherException.class, error.get());
        assertEquals(AetherFailure.Internal, ((AetherException) error.get()).failure());
        assertTrue(error.get().getMessage().contains(document.toString()));
        assertNotNull(error.get().getCause());
    }

    @Singleton
    record Config(String theme) {
    }
}
