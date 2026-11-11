package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;

/**
 * How a {@link SignText} looks as a text display: colour, glow and the component itself. Pure functions, no
 * server access, so the metadata rules can be tested without a running server.
 */
public final class SignTextStyle {
    /** {@code blockLight << 4 | skyLight << 20} at 15/15: the display ignores the world light. */
    public static final int GLOW_BRIGHTNESS = 15 << 4 | 15 << 20;
    /** Brightness override value meaning "use the world light". */
    public static final int WORLD_BRIGHTNESS = -1;
    /** Fully transparent background (ARGB). */
    public static final int TRANSPARENT_BACKGROUND = 0;

    private SignTextStyle() {}

    /**
     * RGB colour of a dye when used for sign text. These are Minecraft's own sign text colours
     * ({@code DyeColor.getTextColor()}), not the paper-api dye colours, which are the darker wool tints.
     */
    public static int rgb(@NotNull DyeColor color) {
        return switch (color) {
            case WHITE -> 0xFFFFFF;
            case ORANGE -> 0xFF681F;
            case MAGENTA -> 0xFF00FF;
            case LIGHT_BLUE -> 0x9AC0CD;
            case YELLOW -> 0xFFFF00;
            case LIME -> 0xBFFF00;
            case PINK -> 0xFF69B4;
            case GRAY -> 0x808080;
            case LIGHT_GRAY -> 0xD3D3D3;
            case CYAN -> 0x00FFFF;
            case PURPLE -> 0xA020F0;
            case BLUE -> 0x0000FF;
            case BROWN -> 0x8B4513;
            case GREEN -> 0x00FF00;
            case RED -> 0xFF0000;
            case BLACK -> 0x000000;
        };
    }

    /** Glowing text is drawn at full brightness; plain text takes the light of the world. */
    public static int brightness(boolean glowing) {
        return glowing ? GLOW_BRIGHTNESS : WORLD_BRIGHTNESS;
    }

    /** Glowing text also gets the text shadow, which gives it the outline-like look of a glow-ink sign. */
    public static boolean hasShadow(boolean glowing) {
        return glowing;
    }

    /**
     * The text as one coloured component: one {@link Component#text(String)} child per line, joined by
     * {@link Component#newline()}. The player's text is only ever passed to {@code Component.text}, never
     * parsed. Each line stays its own component so a CraftEngine tag ({@code <image>}, {@code <shift>},
     * {@code <papi>}) cannot be completed across two lines by a later joined-string pass. A blank line is
     * rendered as a single space so the display keeps the line (and its height) instead of collapsing it.
     */
    public static @NotNull Component component(@NotNull SignText text) {
        TextComponent.Builder builder = Component.text().color(TextColor.color(rgb(text.color())));
        for (int i = 0; i < SignText.LINE_COUNT; i++) {
            if (i > 0) builder.append(Component.newline());
            String line = text.lines().get(i);
            builder.append(Component.text(line.isEmpty() ? " " : line));
        }
        return builder.build();
    }
}
