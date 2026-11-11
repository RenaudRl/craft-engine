package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.momirealms.craftengine.core.plugin.config.ConfigKeys;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Where and how big the text of a sign variant is drawn. Read from the behavior's YAML, one per variant:
 * the model decides the geometry, so nothing about it is hardcoded here.
 *
 * @param front layout of the front face, {@code null} when the variant has no writable front
 * @param back  layout of the back face, {@code null} for a variant without a writable back (a wall sign)
 */
public record SignLayout(@Nullable Face front, @Nullable Face back) {

    /**
     * Layout of one face.
     *
     * @param position  offset of the text display from the furniture origin, in furniture-local blocks
     *                  (+Z points to the front); a back face is expected to have a negative Z
     * @param scale     scale of the text display
     * @param lineWidth wrap width of the text display, in pixels (before scale)
     * @param viewRange view range multiplier, applied to the player's display view distance
     */
    public record Face(@NotNull Vector3f position, @NotNull Vector3f scale, int lineWidth, float viewRange) {
        private static final String[] LINE_WIDTH = ConfigKeys.of("line_width");
        private static final String[] VIEW_RANGE = ConfigKeys.of("view_range");

        // Defaults are the ones of the native text_display element (200 px, view range 1).
        static Face fromConfig(ConfigSection section) {
            return new Face(
                    section.getVector3f("position", () -> new Vector3f()),
                    section.getVector3f("scale", () -> new Vector3f(1f)),
                    section.getInt(LINE_WIDTH, 200),
                    section.getFloat(VIEW_RANGE, 1f)
            );
        }
    }

    /**
     * Reads one variant's layout: optional {@code front} and {@code back} sections, each with {@code position},
     * {@code scale}, {@code line_width} and {@code view_range}.
     */
    public static SignLayout fromConfig(ConfigSection variant) {
        ConfigSection front = variant.getSection("front");
        ConfigSection back = variant.getSection("back");
        return new SignLayout(front == null ? null : Face.fromConfig(front), back == null ? null : Face.fromConfig(back));
    }

    public @Nullable Face of(@NotNull SignFace face) {
        return face == SignFace.FRONT ? this.front : this.back;
    }

    public boolean has(@NotNull SignFace face) {
        return of(face) != null;
    }

    /**
     * Local Z of the board plane, used to tell the two faces apart. Midway between the two text displays
     * when both exist, otherwise 0 (a one-sided sign is always hit on its writable face).
     */
    public double planeOffset() {
        if (this.front == null || this.back == null) return 0d;
        return (this.front.position.z + this.back.position.z) / 2d;
    }
}
