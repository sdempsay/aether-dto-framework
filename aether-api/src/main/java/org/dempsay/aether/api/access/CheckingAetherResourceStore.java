package org.dempsay.aether.api.access;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.dempsay.aether.api.failure.AetherFailure;
import org.dempsay.aether.api.failure.AetherResponses;
import org.dempsay.aether.api.store.AetherAck;
import org.dempsay.aether.api.store.AetherPersisted;
import org.dempsay.aether.api.store.AetherResourceStore;
import org.dempsay.aether.api.store.UpdateOptions;
import org.dempsay.utils.exceptional.api.ExceptionalListener;
import org.dempsay.utils.exceptional.api.ExceptionalResponse;

/**
 * {@link AetherResourceStore} decorator that checks {@link AetherAccessControl}
 * then delegates.
 *
 * <p>Denied create → {@link AetherFailure#Forbidden}. Denied read, update, or
 * delete → {@link AetherFailure#NotFound} (hide existence) without calling the
 * delegate. Denied list → empty list. List results are also filtered by
 * {@link AetherAccessAction#Read} on each id.
 *
 * @param <T> domain resource type
 * @author Shawn Dempsay {@literal <shawn@dempsay.org>}
 * @since 1.0.0
 */
public final class CheckingAetherResourceStore<T> implements AetherResourceStore<T> {
    private final AetherResourceStore<T> delegate;
    private final AetherAccessControl access;

    /**
     * Wraps {@code delegate} with {@code access}.
     *
     * @param delegate inner store; must not be null
     * @param access policy; must not be null
     */
    public CheckingAetherResourceStore(
            final AetherResourceStore<T> delegate,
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
    public static <T> CheckingAetherResourceStore<T> allowAll(final AetherResourceStore<T> delegate) {
        return new CheckingAetherResourceStore<>(delegate, AetherAccessControl.allowAll());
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
    public ExceptionalResponse<AetherPersisted<T>> create(
            final ExceptionalListener onError,
            final AetherPrincipal principal,
            final T resource,
            final String preferredId) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.Create, preferredId)) {
            return AetherResponses.fail(onError, AetherFailure.Forbidden, "Access denied");
        }
        return delegate.create(onError, principal, resource, preferredId);
    }

    @Override
    public ExceptionalResponse<AetherPersisted<T>> read(
            final ExceptionalListener onError,
            final AetherPrincipal principal,
            final String id) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.Read, id)) {
            return hide(onError, id);
        }
        return delegate.read(onError, principal, id);
    }

    @Override
    public ExceptionalResponse<List<AetherPersisted<T>>> list(
            final ExceptionalListener onError,
            final AetherPrincipal principal) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.List, null)) {
            return ExceptionalResponse.success(List.of());
        }
        final ExceptionalResponse<List<AetherPersisted<T>>> listed = delegate.list(onError, principal);
        if (listed.wasError()) {
            return listed;
        }
        final List<AetherPersisted<T>> visible = new ArrayList<>();
        for (final AetherPersisted<T> item : listed.response()) {
            if (access.permits(principal, AetherAccessAction.Read, item.metadata().id())) {
                visible.add(item);
            }
        }
        return ExceptionalResponse.success(List.copyOf(visible));
    }

    @Override
    public ExceptionalResponse<AetherPersisted<T>> update(
            final ExceptionalListener onError,
            final AetherPrincipal principal,
            final String id,
            final T resource,
            final String expectedVersion,
            final UpdateOptions options) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.Update, id)) {
            return hide(onError, id);
        }
        return delegate.update(onError, principal, id, resource, expectedVersion, options);
    }

    @Override
    public ExceptionalResponse<AetherAck> delete(
            final ExceptionalListener onError,
            final AetherPrincipal principal,
            final String id) {
        Objects.requireNonNull(onError, "onError");
        Objects.requireNonNull(principal, "principal");
        if (!access.permits(principal, AetherAccessAction.Delete, id)) {
            return hide(onError, id);
        }
        return delegate.delete(onError, principal, id);
    }

    private static <R> ExceptionalResponse<R> hide(final ExceptionalListener onError, final String id) {
        return AetherResponses.fail(onError, AetherFailure.NotFound, "Resource not found: " + id);
    }
}
