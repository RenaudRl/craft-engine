package net.momirealms.craftengine.bukkit.item.behavior;

import net.momirealms.craftengine.core.world.collision.AABB;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class FurniturePlaceFeedbackTest {

    @Test
    void footprintEnclosesEveryHitboxAndRoundsUp() {
        List<AABB> hitboxes = List.of(
                new AABB(-1.5, 64, -1.5, 1.5, 65, 1.5),
                new AABB(-0.25, 65, -0.25, 0.25, 65.6, 0.25)
        );

        assertArrayEquals(new int[] {3, 3, 2}, FurniturePlaceFeedback.footprint(FurniturePlaceFeedback.enclosing(hitboxes)));
    }

    @Test
    void footprintIgnoresFloatingPointNoiseAndNeverReturnsZero() {
        AABB almostTwo = new AABB(0, 0, 0, 1.9999999, 0.0, 2.0000001);

        assertArrayEquals(new int[] {2, 2, 1}, FurniturePlaceFeedback.footprint(almostTwo));
    }
}
