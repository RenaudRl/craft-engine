package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

/** Outcome of a write on a {@link WritableSignController}. */
public enum SignEditResult {
    /** The new value was stored, the sign re-rendered where relevant and saved. */
    APPLIED,
    /** The value was already the stored one: nothing changed, nothing was refreshed or saved. */
    UNCHANGED,
    /** The stored data has an unknown format version. It is kept untouched and never overwritten. */
    UNSUPPORTED_DATA,
    /** The sign's current variant has no layout for that face (for example the back of a wall sign). */
    NO_SUCH_FACE
}
