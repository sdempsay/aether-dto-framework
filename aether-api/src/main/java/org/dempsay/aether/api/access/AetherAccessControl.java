package org.dempsay.aether.api.access;

/**
 * Access policy for store operations (AAA).
 *
 * <p>Used by checking store decorators. Persistence providers do not call this
 * SPI; they record {@link AetherPrincipal} for audit only.
 *
 * <p>{@code resourceId} is the collection id for instance operations, the
 * preferred id on {@code create(..., preferredId)}, and {@code null} for
 * type-level checks (create without a preferred id, list, and all singleton
 * operations).
 *
 * @author Shawn Dempsay {@literal <shawn@dempsay.org>}
 * @since 1.0.0
 */
public interface AetherAccessControl {
    /**
     * Returns whether {@code principal} may perform {@code action} on the
     * given resource.
     *
     * @param principal caller identity; must not be null
     * @param action store verb; must not be null
     * @param resourceId collection id, preferred create id, or {@code null}
     * @return {@code true} if the operation is allowed
     */
    boolean permits(
            AetherPrincipal principal,
            AetherAccessAction action,
            String resourceId);

    /**
     * Returns a policy that allows every principal every action (tests and
     * open deployments).
     *
     * @return shared allow-all policy
     */
    static AetherAccessControl allowAll() {
        return AllowAllAetherAccessControl.INSTANCE;
    }
}
