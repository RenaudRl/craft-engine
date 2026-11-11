package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.momirealms.craftengine.core.entity.furniture.Furniture;
import net.momirealms.craftengine.core.entity.furniture.behavior.FurnitureController;
import net.momirealms.craftengine.core.entity.furniture.element.FurnitureElement;
import net.momirealms.craftengine.core.entity.furniture.hitbox.FurnitureHitBox;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.world.WorldPosition;
import net.momirealms.craftengine.core.world.context.InteractEntityContext;
import net.momirealms.sparrow.nbt.CompoundTag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Runtime of a {@code btc:writable_sign} furniture, and the public API other plugins and Typewriter
 * extensions use to read and write a sign. This class decides nothing about <em>who may</em> write (no
 * permission, protection, wax or rate check) and sends no message: it stores, renders and persists.
 *
 * <h2>Getting the controller</h2>
 * {@code WritableSignController.of(furniture)} returns {@code null} for a furniture without the behavior.
 *
 * <h2>State and threads</h2>
 * The whole sign is one immutable {@link SignData} held in a {@code volatile} field. Reads
 * ({@link #text}, {@link #isWaxed}, {@link #author}, {@link #faceAt}, ...) are lock-free and safe from any
 * thread, including the network thread that draws the text. Writes ({@link #setText}, {@link #setWaxed},
 * {@link #setAuthor}) re-render and save through the furniture entity, so call them from the thread that
 * owns that entity (its region thread on Folia). Writes are serialised against each other.
 * <p>
 * A successful write marks the furniture unsaved, refreshes the text for every tracking player when the
 * visible text changed, and saves the custom data straight away.
 *
 * <h2>Unknown formats</h2>
 * When the stored data has an unknown format version, the sign shows empty, every write returns
 * {@link SignEditResult#UNSUPPORTED_DATA} and the stored tag is written back unchanged on save.
 */
public final class WritableSignController extends FurnitureController {
    /** Cap on {@link #UNREADABLE_WARNED}: past it, no warning is logged at all for further furniture, so the set never grows beyond it. */
    private static final int MAX_WARNED = 4096;
    /** Furniture already reported as holding unreadable data: the controller is rebuilt at every chunk load, the warning must not be. */
    private static final Set<UUID> UNREADABLE_WARNED = ConcurrentHashMap.newKeySet();
    private final WritableSignBehaviorTemplate behavior;
    private volatile SignData data = SignData.Readable.EMPTY;

    WritableSignController(Furniture furniture, WritableSignBehaviorTemplate behavior) {
        super(furniture);
        this.behavior = behavior;
    }

    /**
     * Finds the sign controller of a furniture, also when the furniture combines several behaviors.
     *
     * @return the controller, or {@code null} when the furniture is not a writable sign
     */
    public static @Nullable WritableSignController of(@NotNull Furniture furniture) {
        int behaviorCount = Math.max(1, furniture.config.behaviors().size());
        for (int index = 0; index < behaviorCount; index++) {
            WritableSignController controller = furniture.controller.get(WritableSignController.class, index);
            if (controller != null) return controller;
        }
        return null;
    }

    /**
     * Tells which face a touched point belongs to, from the sign's position and yaw (dot product of the
     * horizontal origin-to-hit vector with the sign's forward axis, see {@link SignFace#ofHit}).
     * <p>
     * The result is always a face the current variant can draw: a one-sided variant (a wall sign) answers
     * its only face whatever the point.
     *
     * @param hitX world X of the point the player touched
     * @param hitZ world Z of the point the player touched (Y does not matter)
     */
    public @NotNull SignFace faceAt(double hitX, double hitZ) {
        SignLayout layout = layout();
        if (layout == null || !layout.has(SignFace.BACK)) return SignFace.FRONT;
        if (!layout.has(SignFace.FRONT)) return SignFace.BACK;
        WorldPosition origin = this.furniture.position();
        return SignFace.ofHit(hitX, hitZ, origin.x, origin.z, origin.yRot, layout.planeOffset());
    }

    /** @return whether the sign's current variant draws that face */
    public boolean hasFace(@NotNull SignFace face) {
        SignLayout layout = layout();
        return layout != null && layout.has(face);
    }

    /** @return the stored text of a face; {@link SignText#EMPTY} when nothing was written or the data is {@linkplain #isWritable() unsupported} */
    public @NotNull SignText text(@NotNull SignFace face) {
        return this.data instanceof SignData.Readable readable ? readable.text(face) : SignText.EMPTY;
    }

    /** @return {@code false} when the stored data has an unknown format version and cannot be modified */
    public boolean isWritable() {
        return this.data instanceof SignData.Readable;
    }

    /** @return whether the sign is waxed. The flag is stored and exposed only; enforcing it is up to the caller. */
    public boolean isWaxed() {
        return this.data instanceof SignData.Readable readable && readable.waxed();
    }

    /** @return the last author set with {@link #setAuthor}, or {@code null} */
    public @Nullable UUID author() {
        return this.data instanceof SignData.Readable readable ? readable.author() : null;
    }

    /** @return epoch milliseconds given to the last {@link #setAuthor}, {@code 0} when unknown */
    public long editedAtMillis() {
        return this.data instanceof SignData.Readable readable ? readable.editedAtMillis() : 0L;
    }

    /**
     * Replaces the text of a face. The text must already be validated and sanitised by the caller
     * ({@link SignText} only enforces the format limits). Does not touch the author: call {@link #setAuthor}.
     */
    public synchronized @NotNull SignEditResult setText(@NotNull SignFace face, @NotNull SignText text) {
        if (!(this.data instanceof SignData.Readable current)) return SignEditResult.UNSUPPORTED_DATA;
        if (!hasFace(face)) return SignEditResult.NO_SUCH_FACE;
        if (current.text(face).equals(text)) return SignEditResult.UNCHANGED;
        commit(current.withText(face, text), true);
        return SignEditResult.APPLIED;
    }

    /** Sets the wax flag. Nothing is re-rendered. */
    public synchronized @NotNull SignEditResult setWaxed(boolean waxed) {
        if (!(this.data instanceof SignData.Readable current)) return SignEditResult.UNSUPPORTED_DATA;
        if (current.waxed() == waxed) return SignEditResult.UNCHANGED;
        commit(current.withWaxed(waxed), false);
        return SignEditResult.APPLIED;
    }

    /**
     * Records who edited the sign and when. Nothing is re-rendered.
     *
     * @param author         the editor, or {@code null} to clear it
     * @param editedAtMillis epoch milliseconds, {@code 0} for unknown
     */
    public synchronized @NotNull SignEditResult setAuthor(@Nullable UUID author, long editedAtMillis) {
        if (!(this.data instanceof SignData.Readable current)) return SignEditResult.UNSUPPORTED_DATA;
        if (editedAtMillis == current.editedAtMillis() && Objects.equals(author, current.author())) return SignEditResult.UNCHANGED;
        commit(current.withAuthor(author, editedAtMillis), false);
        return SignEditResult.APPLIED;
    }

    private void commit(SignData next, boolean rerender) {
        this.data = next;
        this.furniture.setUnsaved();
        if (rerender) {
            this.furniture.refreshElements();
        }
        this.furniture.saveIfDirty();
    }

    private @Nullable SignLayout layout() {
        return this.behavior.layout(this.furniture.getCurrentVariant().name());
    }

    @Override
    public void loadCustomData(CompoundTag customData) {
        this.data = SignData.read(customData.get(SignData.KEY));
        if (this.data instanceof SignData.Unsupported && UNREADABLE_WARNED.size() < MAX_WARNED && UNREADABLE_WARNED.add(this.furniture.uuid())) {
            WorldPosition position = this.furniture.position();
            CraftEngine.instance().logger().warn("Writable sign " + this.furniture.id().asString() + " at "
                    + position.x + "," + position.y + "," + position.z + " holds sign data in an unknown format; it is kept untouched and shown empty");
        }
    }

    @Override
    public void saveCustomData(CompoundTag customData) {
        this.data.writeTo(customData);
    }

    @Override
    public InteractionResult useOnFurniture(FurnitureHitBox hitBox, InteractEntityContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public void gatherElements(Consumer<FurnitureElement> consumer) {
        SignLayout layout = layout();
        if (layout == null) return;
        for (SignFace face : SignFace.values()) {
            SignLayout.Face faceLayout = layout.of(face);
            if (faceLayout != null) {
                consumer.accept(new SignTextElement(this.furniture, this, face, faceLayout));
            }
        }
    }
}
