package org.dempsay.aether.api.access;

/**
 * Store operation a principal may be granted or denied.
 *
 * <p>Enum constants use PascalCase.
 *
 * @author Shawn Dempsay {@literal <shawn@dempsay.org>}
 * @since 1.0.0
 */
public enum AetherAccessAction {
    /** Create a new resource (or the singleton instance). */
    Create,

    /** Read one resource by id (or the singleton instance). */
    Read,

    /** Full-document update (PUT). */
    Update,

    /** Delete a resource (or the singleton instance). */
    Delete,

    /** Unfiltered collection list (resource stores only). */
    List
}
