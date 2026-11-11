package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.momirealms.craftengine.bukkit.entity.data.DisplayData;
import net.momirealms.craftengine.bukkit.util.ComponentUtils;
import net.momirealms.craftengine.bukkit.util.EntityUtils;
import net.momirealms.craftengine.core.entity.culling.ViewRangeCullable;
import net.momirealms.craftengine.core.entity.display.TextDisplayAlignment;
import net.momirealms.craftengine.core.entity.furniture.Furniture;
import net.momirealms.craftengine.core.entity.furniture.element.FurnitureElement;
import net.momirealms.craftengine.core.entity.player.Player;
import net.momirealms.craftengine.core.util.MiscUtils;
import net.momirealms.craftengine.core.world.WorldPosition;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundAddEntityPacketProxy;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundBundlePacketProxy;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacketProxy;
import net.momirealms.craftengine.proxy.minecraft.network.protocol.game.ClientboundSetEntityDataPacketProxy;
import net.momirealms.craftengine.proxy.minecraft.world.entity.EntityTypesProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.Vec3Proxy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * Virtual {@code text_display} (packets only, no server entity) showing one face of a writable sign.
 * <p>
 * The text is read from the {@link WritableSignController} every time it is sent, so the element never holds a
 * stale copy and a blank face spawns nothing. One instance per face; the back face is turned by 180 degrees.
 */
public final class SignTextElement implements FurnitureElement, ViewRangeCullable {
    private final WritableSignController controller;
    private final SignFace face;
    private final SignLayout.Face layout;
    private final int entityId;
    private final Object despawnPacket;
    private final Object spawnPacket;

    SignTextElement(Furniture furniture, WritableSignController controller, SignFace face, SignLayout.Face layout) {
        this.controller = controller;
        this.face = face;
        this.layout = layout;
        this.entityId = EntityUtils.ENTITY_COUNTER.incrementAndGet();
        WorldPosition position = furniture.placement().elementPosition(layout.position(), 0, face.yawOffset());
        this.despawnPacket = ClientboundRemoveEntitiesPacketProxy.INSTANCE.newInstance(MiscUtils.init(new IntArrayList(), a -> a.add(this.entityId)));
        this.spawnPacket = ClientboundAddEntityPacketProxy.INSTANCE.newInstance(
                this.entityId, UUID.randomUUID(),
                position.x, position.y, position.z, position.xRot, position.yRot,
                EntityTypesProxy.TEXT_DISPLAY, 0, Vec3Proxy.ZERO, 0
        );
    }

    @Override
    public void gatherInteractableEntityId(IntConsumer collector) {
    }

    @Override
    public void show(Player player) {
        SignText text = this.controller.text(this.face);
        if (text.isBlank()) return;
        player.sendPacket(ClientboundBundlePacketProxy.INSTANCE.newInstance(List.of(this.spawnPacket, dataPacket(player, text))), false);
    }

    @Override
    public void update(Player player) {
        SignText text = this.controller.text(this.face);
        if (text.isBlank()) {
            hide(player);
            return;
        }
        // Despawn and respawn in one bundle: the client applies it atomically, and it also covers a face that was blank before.
        player.sendPacket(ClientboundBundlePacketProxy.INSTANCE.newInstance(List.of(this.despawnPacket, this.spawnPacket, dataPacket(player, text))), false);
    }

    @Override
    public void hide(Player player) {
        player.sendPacket(this.despawnPacket, false);
    }

    @Override
    public void setCulled(Player player, boolean culled) {
        List<Object> values = new ArrayList<>(1);
        DisplayData.ViewRange.addEntityData(viewRange(player, culled), values, true);
        player.sendPacket(ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(this.entityId, values), false);
    }

    private float viewRange(Player player, boolean culled) {
        return culled ? 0f : (float) (this.layout.viewRange() * player.displayEntityViewDistance());
    }

    private Object dataPacket(Player player, SignText text) {
        List<Object> values = new ArrayList<>(12);
        DisplayData.TextDisplayData.Text.addEntityData(ComponentUtils.adventureToMinecraft(SignTextStyle.component(text)), values);
        DisplayData.TextDisplayData.Scale.addEntityData(this.layout.scale(), values, true);
        DisplayData.TextDisplayData.LineWidth.addEntityData(this.layout.lineWidth(), values, true);
        DisplayData.TextDisplayData.BackgroundColor.addEntityData(SignTextStyle.TRANSPARENT_BACKGROUND, values, true);
        DisplayData.TextDisplayData.Flags.addEntityData(
                DisplayData.TextDisplayData.encodeFlags(SignTextStyle.hasShadow(text.glowing()), false, false, TextDisplayAlignment.CENTER),
                values, true);
        DisplayData.TextDisplayData.BrightnessOverride.addEntityData(SignTextStyle.brightness(text.glowing()), values, true);
        DisplayData.TextDisplayData.ViewRange.addEntityData(viewRange(player, false), values, true);
        return ClientboundSetEntityDataPacketProxy.INSTANCE.newInstance(this.entityId, values);
    }
}
