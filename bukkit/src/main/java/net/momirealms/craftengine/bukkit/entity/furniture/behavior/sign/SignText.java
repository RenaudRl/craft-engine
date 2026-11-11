package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The text of one face of a writable sign: exactly {@value #LINE_COUNT} lines, one dye colour and a glow flag.
 * <p>
 * The text is plain: it is never parsed as MiniMessage or legacy codes. The only checks made here are the
 * format limits (line count, no line break, {@value #MAX_LINE_LENGTH} code points per line). Gameplay limits
 * (shorter line length, character filtering) belong to the caller and must be applied <em>before</em>
 * constructing a value; the constructor rejects with {@link IllegalArgumentException} rather than truncating.
 *
 * @param lines   the four lines, in reading order; an unused line is an empty string
 * @param color   the dye colour of the text
 * @param glowing whether the text glows (full brightness)
 */
public record SignText(@NotNull List<String> lines, @NotNull DyeColor color, boolean glowing) {
    public static final int LINE_COUNT = 4;
    /** Format ceiling per line, in Unicode code points. */
    public static final int MAX_LINE_LENGTH = 384;
    public static final SignText EMPTY = new SignText(List.of("", "", "", ""), DyeColor.BLACK, false);

    public SignText {
        if (lines.size() != LINE_COUNT) {
            throw new IllegalArgumentException("A sign face has exactly " + LINE_COUNT + " lines, got " + lines.size());
        }
        for (int i = 0; i < LINE_COUNT; i++) {
            String line = lines.get(i);
            if (line.indexOf('\n') >= 0 || line.indexOf('\r') >= 0) {
                throw new IllegalArgumentException("Line " + i + " contains a line break");
            }
            if (line.codePointCount(0, line.length()) > MAX_LINE_LENGTH) {
                throw new IllegalArgumentException("Line " + i + " exceeds " + MAX_LINE_LENGTH + " characters");
            }
        }
        lines = List.copyOf(lines);
    }

    /** @return {@code true} when every line is blank, whatever the colour or glow */
    public boolean isBlank() {
        for (String line : this.lines) {
            if (!line.isBlank()) return false;
        }
        return true;
    }

    public SignText withLines(@NotNull List<String> lines) {
        return new SignText(lines, this.color, this.glowing);
    }

    public SignText withColor(@NotNull DyeColor color) {
        return new SignText(this.lines, color, this.glowing);
    }

    public SignText withGlowing(boolean glowing) {
        return new SignText(this.lines, this.color, glowing);
    }
}
