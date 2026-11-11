package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SignLayoutTest {

    private static Map<String, Object> face(String position, Object scale, Integer lineWidth, Double viewRange) {
        Map<String, Object> face = new LinkedHashMap<>();
        face.put("position", position);
        if (scale != null) face.put("scale", scale);
        if (lineWidth != null) face.put("line_width", lineWidth);
        if (viewRange != null) face.put("view_range", viewRange);
        return face;
    }

    @Test
    void readsBothFacesOfAStandingSign() {
        Map<String, Object> variant = new LinkedHashMap<>();
        variant.put("front", face("0,0.9,0.05", "0.5,0.5,0.5", 120, 0.5));
        variant.put("back", face("0,0.9,-0.05", List.of(0.5, 0.5, 0.5), 120, 0.5));

        SignLayout layout = SignLayout.fromConfig(ConfigSection.ofRoot(variant));

        assertEquals(0.05f, layout.front().position().z, 1e-6);
        assertEquals(-0.05f, layout.back().position().z, 1e-6);
        assertEquals(0.5f, layout.front().scale().x, 1e-6);
        assertEquals(120, layout.front().lineWidth());
        assertEquals(0.5f, layout.back().viewRange(), 1e-6);
        assertEquals(0d, layout.planeOffset(), 1e-9);
    }

    @Test
    void aWallSignHasNoBackAndFallsBackOnDefaults() {
        Map<String, Object> variant = new LinkedHashMap<>();
        variant.put("front", face("0,0,0.05", null, null, null));

        SignLayout layout = SignLayout.fromConfig(ConfigSection.ofRoot(variant));

        assertTrue(layout.has(SignFace.FRONT));
        assertFalse(layout.has(SignFace.BACK));
        assertNull(layout.of(SignFace.BACK));
        assertEquals(1f, layout.front().scale().x, 1e-6);
        assertEquals(200, layout.front().lineWidth());
        assertEquals(1f, layout.front().viewRange(), 1e-6);
    }

    @Test
    void planeOffsetSitsBetweenTheTwoFaces() {
        Map<String, Object> variant = new LinkedHashMap<>();
        variant.put("front", face("0,0.9,0.12", null, null, null));
        variant.put("back", face("0,0.9,-0.04", null, null, null));

        assertEquals(0.04d, SignLayout.fromConfig(ConfigSection.ofRoot(variant)).planeOffset(), 1e-6);
    }
}
