package net.momirealms.craftengine.bukkit.item.behavior;

import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.core.entity.player.Player;
import net.momirealms.craftengine.core.plugin.locale.TranslationManager;
import net.momirealms.craftengine.core.util.VersionHelper;
import net.momirealms.craftengine.core.world.collision.AABB;
import net.momirealms.craftengine.proxy.minecraft.world.level.CollisionGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.AABBProxy;
import net.momirealms.craftengine.proxy.spottedleaf.moonrise.common.util.TickThreadProxy;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * BTC: tells the player, in the action bar, why a furniture placement was refused instead of failing silently.
 * Texts live in the translations files (translations/en.yml, translations/fr_fr.yml), editable without recompiling.
 * Anti-grief refusals and cancelled placement events get no message: the plugin that refuses sends its own.
 */
final class FurniturePlaceFeedback {
    static final String BLOCKED_BY_BLOCK = "furniture.place.blocked_by_block";
    static final String BLOCKED_BY_ENTITY = "furniture.place.blocked_by_entity";
    static final String UNSUPPORTED_FACE = "furniture.place.unsupported_face";
    static final String INVALID_SUPPORT = "furniture.place.invalid_support";
    /** At most one message per player per second; a held right click retries every few ticks. */
    static final long COOLDOWN_MS = 1000L;
    private static final String COOLDOWN_KEY = "btc:furniture_place_feedback";
    // Hitboxes sized in floating point (e.g. 2.9999999) must not round up to an extra block.
    private static final double EPSILON = 1.0E-6;

    private FurniturePlaceFeedback() {}

    /** Called on the thread that owns the placement position (region thread on Folia): it reads blocks there. */
    static void collision(@Nullable Player player, Object level, List<AABB> aabbs) {
        if (player == null || aabbs.isEmpty()) return;
        AABB box = enclosing(aabbs);
        Object bounds = AABBProxy.INSTANCE.newInstance(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        // Same guard as CollisionUtils: outside this region we cannot tell what blocks, so say nothing.
        if (VersionHelper.hasFoliaPatch && !(VersionHelper.isOrAbove1_21 ? TickThreadProxy.INSTANCE.isTickThreadFor$1(level, bounds) : TickThreadProxy.INSTANCE.isTickThreadFor$0(level, bounds))) {
            return;
        }
        if (CollisionGetterProxy.INSTANCE.getBlockCollisions(level, null, bounds).iterator().hasNext()) {
            int[] size = footprint(box);
            send(player, BLOCKED_BY_BLOCK, Component.text(size[0]), Component.text(size[1]), Component.text(size[2]));
        } else {
            send(player, BLOCKED_BY_ENTITY);
        }
    }

    /** Sending a packet is thread-safe; the cooldown map is synchronized. */
    static void send(@Nullable Player player, String key, Component... args) {
        if (player == null || player.cooldown().isOnCooldown(COOLDOWN_KEY)) return;
        player.cooldown().setCooldown(COOLDOWN_KEY, COOLDOWN_MS);
        player.sendActionBar(TranslationManager.instance().render(Component.translatable(key, args), player.selectedLocale()));
    }

    /** The box enclosing every hitbox: the collision check tests blocks across this whole box. */
    static AABB enclosing(List<AABB> aabbs) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (AABB aabb : aabbs) {
            minX = Math.min(minX, aabb.minX);
            minY = Math.min(minY, aabb.minY);
            minZ = Math.min(minZ, aabb.minZ);
            maxX = Math.max(maxX, aabb.maxX);
            maxY = Math.max(maxY, aabb.maxY);
            maxZ = Math.max(maxZ, aabb.maxZ);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** Width (x), depth (z) and height (y) of the box in whole blocks, rounded up, at least 1. */
    static int[] footprint(AABB box) {
        return new int[] {blocks(box.maxX - box.minX), blocks(box.maxZ - box.minZ), blocks(box.maxY - box.minY)};
    }

    private static int blocks(double size) {
        return Math.max(1, (int) Math.ceil(size - EPSILON));
    }
}
