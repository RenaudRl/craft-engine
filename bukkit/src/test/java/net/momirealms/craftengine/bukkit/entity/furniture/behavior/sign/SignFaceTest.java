package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.momirealms.craftengine.core.entity.furniture.Furniture;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SignFaceTest {
    private static final double OX = 100.5;
    private static final double OZ = -40.5;

    /** Hit {@code depth} blocks in front of (positive) or behind (negative) the sign, 0.2 to its side. */
    private static SignFace hit(float yaw, double depth, double planeOffset) {
        double radians = Math.toRadians(yaw);
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);
        double sideX = forwardZ;
        double sideZ = -forwardX;
        return SignFace.ofHit(OX + forwardX * depth + sideX * 0.2, OZ + forwardZ * depth + sideZ * 0.2, OX, OZ, yaw, planeOffset);
    }

    @Test
    void yawZeroLooksSouth() {
        assertEquals(SignFace.FRONT, SignFace.ofHit(OX, OZ + 0.3, OX, OZ, 0f, 0));
        assertEquals(SignFace.BACK, SignFace.ofHit(OX, OZ - 0.3, OX, OZ, 0f, 0));
    }

    @Test
    void yaw90LooksWest() {
        assertEquals(SignFace.FRONT, SignFace.ofHit(OX - 0.3, OZ, OX, OZ, 90f, 0));
        assertEquals(SignFace.BACK, SignFace.ofHit(OX + 0.3, OZ, OX, OZ, 90f, 0));
    }

    @Test
    void yaw180LooksNorth() {
        assertEquals(SignFace.FRONT, SignFace.ofHit(OX, OZ - 0.3, OX, OZ, 180f, 0));
        assertEquals(SignFace.BACK, SignFace.ofHit(OX, OZ + 0.3, OX, OZ, 180f, 0));
    }

    @Test
    void yaw22Point5UsesTheRotatedAxisNotTheNearestCardinalOne() {
        assertEquals(SignFace.FRONT, hit(22.5f, 0.3, 0));
        assertEquals(SignFace.BACK, hit(22.5f, -0.3, 0));
        // At yaw 0 this point (z ahead of the origin) would be the front; at 22.5 degrees it is behind the board.
        assertEquals(SignFace.BACK, SignFace.ofHit(OX + 0.2, OZ + 0.05, OX, OZ, 22.5f, 0));
        assertEquals(SignFace.FRONT, SignFace.ofHit(OX + 0.2, OZ + 0.05, OX, OZ, 0f, 0));
    }

    @Test
    void everySixteenthTurnSeparatesTheFaces() {
        for (int step = 0; step < 16; step++) {
            float yaw = step * 22.5f;
            assertEquals(SignFace.FRONT, hit(yaw, 0.1, 0), "front at yaw " + yaw);
            assertEquals(SignFace.BACK, hit(yaw, -0.1, 0), "back at yaw " + yaw);
        }
    }

    @Test
    void negativeAndLargeYawsAreAccepted() {
        assertEquals(hit(90f, 0.3, 0), hit(-270f, 0.3, 0));
        assertEquals(hit(22.5f, -0.3, 0), hit(382.5f, -0.3, 0));
    }

    @Test
    void thePlaneOffsetMovesTheBoundary() {
        // Board plane 0.1 in front of the origin: a hit 0.05 ahead of the origin is behind the board.
        assertEquals(SignFace.BACK, hit(0f, 0.05, 0.1));
        assertEquals(SignFace.FRONT, hit(0f, 0.15, 0.1));
    }

    @Test
    void aHitExactlyOnThePlaneCountsAsFront() {
        assertEquals(SignFace.FRONT, SignFace.ofHit(OX, OZ, OX, OZ, 0f, 0));
    }

    @Test
    void forwardAxisMatchesCraftEngineLocalPlusZ() {
        // Furniture offsets go through Furniture.rotateHitboxOffset; local +Z must land where ofHit says "front".
        for (float yaw : new float[]{0f, 22.5f, 45f, 90f, 180f, 270f, 337.5f}) {
            Vector3f rotated = Furniture.rotateHitboxOffset(yaw, new Vector3f(0f, 0f, 1f));
            double worldDx = rotated.x;
            double worldDz = -rotated.z; // Furniture adds origin.z - rotated.z
            assertEquals(-Math.sin(Math.toRadians(yaw)), worldDx, 1e-5, "x at yaw " + yaw);
            assertEquals(Math.cos(Math.toRadians(yaw)), worldDz, 1e-5, "z at yaw " + yaw);
        }
    }

    @Test
    void backFaceTurnsHalfACircle() {
        assertEquals(0f, SignFace.FRONT.yawOffset());
        assertEquals(180f, SignFace.BACK.yawOffset());
    }
}
