package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

/**
 * One writable face of a sign. {@link #FRONT} looks along the furniture's forward axis (local +Z, the side
 * a furniture placed at yaw 0 faces south), {@link #BACK} is the opposite side.
 */
public enum SignFace {
    FRONT(0f),
    BACK(180f);

    private final float yawOffset;

    SignFace(float yawOffset) {
        this.yawOffset = yawOffset;
    }

    /** Yaw added to the furniture yaw to orient this face's text display. */
    public float yawOffset() {
        return this.yawOffset;
    }

    /**
     * Finds which face a hit point belongs to, from the sign's position and yaw.
     * <p>
     * The face is the sign of the dot product between the horizontal vector (origin to hit) and the
     * furniture's forward axis, compared with the board plane. The forward axis is {@code (-sin yaw, cos yaw)},
     * the same convention as {@code Furniture.rotateHitboxOffset} applied to local +Z. Y is ignored: signs only
     * rotate around the vertical axis. A hit exactly on the plane counts as {@link #FRONT}.
     *
     * @param hitX        world X of the touched point
     * @param hitZ        world Z of the touched point
     * @param originX     world X of the furniture origin
     * @param originZ     world Z of the furniture origin
     * @param yawDegrees  furniture yaw, in degrees (any value, not only multiples of 22.5)
     * @param planeOffset local Z of the board plane relative to the origin, in blocks (0 when the board is
     *                    centred on the origin)
     */
    public static SignFace ofHit(double hitX, double hitZ, double originX, double originZ, float yawDegrees, double planeOffset) {
        double yaw = Math.toRadians(yawDegrees);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double depth = (hitX - originX) * forwardX + (hitZ - originZ) * forwardZ;
        return depth >= planeOffset ? FRONT : BACK;
    }
}
