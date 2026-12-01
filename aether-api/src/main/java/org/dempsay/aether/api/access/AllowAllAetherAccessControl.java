package org.dempsay.aether.api.access;

import java.util.Objects;

/**
 * {@link AetherAccessControl} that grants every action to every principal.
 *
 * @author Shawn Dempsay {@literal <shawn@dempsay.org>}
 * @since 1.0.0
 */
public final class AllowAllAetherAccessControl implements AetherAccessControl {
    /** Shared allow-all policy. */
    public static final AllowAllAetherAccessControl INSTANCE = new AllowAllAetherAccessControl();

    private AllowAllAetherAccessControl() {
    }

    @Override
    public boolean permits(
            final AetherPrincipal principal,
            final AetherAccessAction action,
            final String resourceId) {
        Objects.requireNonNull(principal, "principal");
        Objects.requireNonNull(action, "action");
        return true;
    }
}
