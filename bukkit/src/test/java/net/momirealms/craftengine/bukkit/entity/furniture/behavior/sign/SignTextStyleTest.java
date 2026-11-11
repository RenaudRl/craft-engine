package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.DyeColor;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SignTextStyleTest {
    private static String plain(Component component) {
        return component.children().stream().map(child -> ((TextComponent) child).content()).collect(java.util.stream.Collectors.joining());
    }

    @Test
    void textColoursAreMinecraftSignColoursNotWoolTints() {
        assertEquals(0x000000, SignTextStyle.rgb(DyeColor.BLACK));
        assertEquals(0xFFFFFF, SignTextStyle.rgb(DyeColor.WHITE));
        assertEquals(0xFF0000, SignTextStyle.rgb(DyeColor.RED));
        assertEquals(0x0000FF, SignTextStyle.rgb(DyeColor.BLUE));
        assertEquals(0xFF681F, SignTextStyle.rgb(DyeColor.ORANGE));
        assertEquals(0x9AC0CD, SignTextStyle.rgb(DyeColor.LIGHT_BLUE));
    }

    @Test
    void everyDyeHasItsOwnColour() {
        long distinct = Arrays.stream(DyeColor.values()).map(SignTextStyle::rgb).distinct().count();

        assertEquals(DyeColor.values().length, distinct);
    }

    @Test
    void glowingTextIsFullBrightness() {
        assertEquals(0xF000F0, SignTextStyle.brightness(true));
        assertEquals(15, SignTextStyle.GLOW_BRIGHTNESS >> 4 & 0xF, "block light");
        assertEquals(15, SignTextStyle.GLOW_BRIGHTNESS >> 20 & 0xF, "sky light");
    }

    @Test
    void plainTextFollowsTheWorldLight() {
        assertEquals(-1, SignTextStyle.brightness(false));
    }

    @Test
    void onlyGlowingTextHasAShadow() {
        assertTrue(SignTextStyle.hasShadow(true));
        assertFalse(SignTextStyle.hasShadow(false));
    }

    @Test
    void backgroundIsFullyTransparent() {
        assertEquals(0, SignTextStyle.TRANSPARENT_BACKGROUND >>> 24, "alpha");
    }

    @Test
    void componentCarriesTheDyeColourAndTheFourLines() {
        SignText text = new SignText(List.of("one", "two", "", "four"), DyeColor.RED, false);

        TextComponent component = (TextComponent) SignTextStyle.component(text);

        assertEquals(0xFF0000, component.color().value());
        assertEquals("one\ntwo\n \nfour", plain(component), "a blank line becomes a space so the display keeps its height");
    }

    @Test
    void everyLineIsItsOwnComponentSoATagCannotSpanTwoLines() {
        SignText text = new SignText(List.of("<ima", "ge:x>", "", ""), DyeColor.BLACK, false);

        List<Component> children = SignTextStyle.component(text).children();

        assertEquals(List.of("<ima", "\n", "ge:x>", "\n", " ", "\n", " "),
                children.stream().map(child -> ((TextComponent) child).content()).toList());
    }

    @Test
    void playerTextIsNeverParsed() {
        SignText text = new SignText(List.of("<red>not red</red>", "&cnot red", "§cnot red", "<click:run_command:/op me>x"), DyeColor.BLACK, false);

        Component component = SignTextStyle.component(text);

        assertEquals("<red>not red</red>\n&cnot red\n§cnot red\n<click:run_command:/op me>x", plain(component));
        assertTrue(component.children().stream().noneMatch(child -> child.clickEvent() != null || !child.children().isEmpty()));
        assertNull(component.clickEvent());
    }
}
