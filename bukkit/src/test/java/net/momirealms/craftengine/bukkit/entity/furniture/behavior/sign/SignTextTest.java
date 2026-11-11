package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import org.bukkit.DyeColor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SignTextTest {
    private static final List<String> FOUR = List.of("a", "b", "c", "d");

    @Test
    void acceptsExactlyFourLines() {
        SignText text = new SignText(FOUR, DyeColor.RED, true);

        assertEquals(FOUR, text.lines());
        assertEquals(DyeColor.RED, text.color());
        assertTrue(text.glowing());
    }

    @Test
    void rejectsFiveLines() {
        assertThrows(IllegalArgumentException.class, () -> new SignText(List.of("a", "b", "c", "d", "e"), DyeColor.BLACK, false));
    }

    @Test
    void rejectsFewerThanFourLines() {
        assertThrows(IllegalArgumentException.class, () -> new SignText(List.of("a", "b", "c"), DyeColor.BLACK, false));
    }

    @Test
    void rejectsLineBreaks() {
        assertThrows(IllegalArgumentException.class, () -> new SignText(List.of("a\nb", "", "", ""), DyeColor.BLACK, false));
        assertThrows(IllegalArgumentException.class, () -> new SignText(List.of("", "", "", "a\rb"), DyeColor.BLACK, false));
    }

    @Test
    void formatCeilingIsCountedInCodePointsPerLine() {
        String atLimit = "x".repeat(SignText.MAX_LINE_LENGTH);
        String emojiAtLimit = "😀".repeat(SignText.MAX_LINE_LENGTH); // 384 code points, 768 chars

        assertDoesNotThrow(() -> new SignText(List.of(atLimit, emojiAtLimit, "", ""), DyeColor.BLACK, false));
        assertThrows(IllegalArgumentException.class, () -> new SignText(List.of(atLimit + "x", "", "", ""), DyeColor.BLACK, false));
    }

    @Test
    void linesAreCopiedSoTheCallerCannotChangeThem() {
        List<String> source = new java.util.ArrayList<>(FOUR);
        SignText text = new SignText(source, DyeColor.BLACK, false);

        source.set(0, "changed");

        assertEquals("a", text.lines().getFirst());
        assertThrows(UnsupportedOperationException.class, () -> text.lines().set(0, "x"));
    }

    @Test
    void blankMeansEveryLineBlankWhateverTheStyle() {
        assertTrue(SignText.EMPTY.isBlank());
        assertTrue(new SignText(List.of(" ", "", "  ", ""), DyeColor.RED, true).isBlank());
        assertFalse(new SignText(List.of("", "", "", "x"), DyeColor.BLACK, false).isBlank());
    }
}
