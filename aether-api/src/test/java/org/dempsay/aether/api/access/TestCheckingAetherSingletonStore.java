package org.dempsay.aether.api.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.dempsay.aether.api.failure.AetherException;
import org.dempsay.aether.api.failure.AetherFailure;
import org.dempsay.aether.api.store.AetherAck;
import org.dempsay.aether.api.store.AetherPersisted;
import org.dempsay.aether.api.store.AetherSingletonStore;
import org.dempsay.aether.api.store.DefaultAetherPersisted;
import org.dempsay.aether.api.store.DefaultAetherResourceMetadata;
import org.dempsay.aether.api.store.UpdateOptions;
import org.dempsay.utils.exceptional.api.ExceptionalListener;
import org.dempsay.utils.exceptional.api.ExceptionalResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TestCheckingAetherSingletonStore {
    private RecordingStore inner;
    private AetherPrincipal system;
    private AtomicReference<Exception> error;

    @BeforeEach
    void setUp() {
        inner = new RecordingStore();
        system = AetherPrincipal.system();
        error = new AtomicReference<>();
    }

    @Test
    void allowAllDelegates() {
        final AetherSingletonStore<String> store = CheckingAetherSingletonStore.allowAll(inner);

        assertTrue(store.create(error::set, system, "v1").wasNoError());
        assertTrue(store.read(error::set, system).wasNoError());
        assertTrue(store.update(
                error::set,
                system,
                "v2",
                "v0",
                UpdateOptions.defaults()).wasNoError());
        assertTrue(store.delete(error::set, system).wasNoError());

        assertEquals(1, inner.creates.get());
        assertEquals(1, inner.reads.get());
        assertEquals(1, inner.updates.get());
        assertEquals(1, inner.deletes.get());
        assertTrue(Objects.isNull(error.get()));
    }

    @Test
    void deniedCreateIsForbiddenAndDoesNotDelegate() {
        final AetherSingletonStore<String> store = new CheckingAetherSingletonStore<>(
                inner,
                deny(AetherAccessAction.Create));

        final ExceptionalResponse<AetherPersisted<String>> response =
                store.create(error::set, system, "v1");

        assertTrue(response.wasError());
        assertFailure(AetherFailure.Forbidden);
        assertEquals(0, inner.creates.get());
    }

    @Test
    void deniedReadIsNotFoundAndDoesNotDelegate() {
        final AetherSingletonStore<String> store = new CheckingAetherSingletonStore<>(
                inner,
                deny(AetherAccessAction.Read));

        final ExceptionalResponse<AetherPersisted<String>> response = store.read(error::set, system);

        assertTrue(response.wasError());
        assertFailure(AetherFailure.NotFound);
        assertEquals(0, inner.reads.get());
    }

    @Test
    void deniedUpdateIsNotFoundAndDoesNotDelegate() {
        final AetherSingletonStore<String> store = new CheckingAetherSingletonStore<>(
                inner,
                deny(AetherAccessAction.Update));

        final ExceptionalResponse<AetherPersisted<String>> response = store.update(
                error::set,
                system,
                "v2",
                "v0",
                UpdateOptions.defaults());

        assertTrue(response.wasError());
        assertFailure(AetherFailure.NotFound);
        assertEquals(0, inner.updates.get());
    }

    @Test
    void deniedDeleteIsNotFoundAndDoesNotDelegate() {
        final AetherSingletonStore<String> store = new CheckingAetherSingletonStore<>(
                inner,
                deny(AetherAccessAction.Delete));

        final ExceptionalResponse<AetherAck> response = store.delete(error::set, system);

        assertTrue(response.wasError());
        assertFailure(AetherFailure.NotFound);
        assertEquals(0, inner.deletes.get());
    }

    private void assertFailure(final AetherFailure expected) {
        assertInstanceOf(AetherException.class, error.get());
        assertEquals(expected, ((AetherException) error.get()).failure());
    }

    private static AetherAccessControl deny(final AetherAccessAction denied) {
        final Set<AetherAccessAction> blocked = EnumSet.of(denied);
        return (final AetherPrincipal principal, final AetherAccessAction action, final String resourceId) -> {
            Objects.requireNonNull(principal, "principal");
            return !blocked.contains(action);
        };
    }

    private static final class RecordingStore implements AetherSingletonStore<String> {
        private final AtomicInteger creates = new AtomicInteger();
        private final AtomicInteger reads = new AtomicInteger();
        private final AtomicInteger updates = new AtomicInteger();
        private final AtomicInteger deletes = new AtomicInteger();

        @Override
        public ExceptionalResponse<AetherPersisted<String>> create(
                final ExceptionalListener onError,
                final AetherPrincipal principal,
                final String resource) {
            creates.incrementAndGet();
            return ExceptionalResponse.success(envelope(resource));
        }

        @Override
        public ExceptionalResponse<AetherPersisted<String>> read(
                final ExceptionalListener onError,
                final AetherPrincipal principal) {
            reads.incrementAndGet();
            return ExceptionalResponse.success(envelope("body"));
        }

        @Override
        public ExceptionalResponse<AetherPersisted<String>> update(
                final ExceptionalListener onError,
                final AetherPrincipal principal,
                final String resource,
                final String expectedVersion,
                final UpdateOptions options) {
            updates.incrementAndGet();
            return ExceptionalResponse.success(envelope(resource));
        }

        @Override
        public ExceptionalResponse<AetherAck> delete(
                final ExceptionalListener onError,
                final AetherPrincipal principal) {
            deletes.incrementAndGet();
            return ExceptionalResponse.success(AetherAck.INSTANCE);
        }

        private static AetherPersisted<String> envelope(final String body) {
            final Instant now = Instant.parse("2026-01-01T00:00:00Z");
            return new DefaultAetherPersisted<>(
                    new DefaultAetherResourceMetadata("_singleton", now, now, "v0", "system", "system"),
                    body);
        }
    }
}
