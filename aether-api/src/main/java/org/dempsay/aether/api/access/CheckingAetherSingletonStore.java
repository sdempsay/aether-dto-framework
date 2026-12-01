package org.dempsay.aether.api.access;

import java.util.Objects;

import org.dempsay.aether.api.failure.AetherFailure;
import org.dempsay.aether.api.failure.AetherResponses;
import org.dempsay.aether.api.store.AetherAck;
import org.dempsay.aether.api.store.AetherPersisted;
import org.dempsay.aether.api.store.AetherSingletonStore;
import org.dempsay.aether.api.store.UpdateOptions;
import org.dempsay.utils.exceptional.api.ExceptionalListener;
import org.dempsay.utils.exceptional.api.ExceptionalResponse;

/**
 * {@link AetherSingletonStore} decorator that checks {@link AetherAccessControl}
 * then delegates.
 *
 * <p>All checks are type-level ({@code resourceId} is {@code null}). Denied
 * create → {@link AetherFailure#Forbidden}. Denied read, update, or delete →
 * {@link AetherFailure#NotFound} without calling the delegate.
 *
 * @param <T> domain resource type
 * @author Shawn Dempsay {@literal <shawn@dempsay.org>}
 * @since 1.0.0
 */
public final class CheckingAetherSingletonStore<T> implements AetherSingletonStore<T> {
    private final AetherSingletonStore<T> delegate;
    private final AetherAccessControl access;

    /**
     * Wraps {@code delegate} with {@code access}.
     *
     * @param delegate inner store; must not be null
     * @param access policy; must not be null
     */
    public CheckingAetherSingletonStore(
            final AetherSingletonStore<T> delegate,
            final AetherAccessControl access) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.access = Objects.requireNonNull(access, "access");
    }

    /**
     * Wraps {@code delegate} with {@link AetherAccessControl#allowAll()}.
     *
     * @param <T> domain resource type
     * @param delegate inner store; must not be null
     * @return checking store that never denies
     */
    public static <T> CheckingAetherSingletonStore<T> allowAll(final AetherSingletonStore<T> delegate) {
        return new CheckingAetherSingletonStore<>(delegate, AetherAccessControl.allowAll());
    }

    @Override
    public ExceptionalResponse<AetherPersisted<T>> create(
            final ExceptionalListener onError,
            final AetherPrincipal principal,
            final T resource) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.Create, null)) {
            return AetherResponses.fail(onError, AetherFailure.Forbidden, "Access denied");
        }
        return delegate.create(onError, principal, resource);
    }

    @Override
    public ExceptionalResponse<AetherPersisted<T>> read(
            final ExceptionalListener onError,
            final AetherPrincipal principal) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.Read, null)) {
            return hide(onError);
        }
        return delegate.read(onError, principal);
    }

    @Override
    public ExceptionalResponse<AetherPersisted<T>> update(
            final ExceptionalListener onError,
            final AetherPrincipal principal,
            final T resource,
            final String expectedVersion,
            final UpdateOptions options) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.Update, null)) {
            return hide(onError);
        }
        return delegate.update(onError, principal, resource, expectedVersion, options);
    }

    @Override
    public ExceptionalResponse<AetherAck> delete(
            final ExceptionalListener onError,
            final AetherPrincipal principal) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.Delete, null)) {
            return hide(onError);
        }
        return delegate.delete(onError, principal);
    }

    private static <R> ExceptionalResponse<R> hide(final ExceptionalListener onError) {
        return AetherResponses.fail(onError, AetherFailure.NotFound, "Singleton not found");
    }
}
