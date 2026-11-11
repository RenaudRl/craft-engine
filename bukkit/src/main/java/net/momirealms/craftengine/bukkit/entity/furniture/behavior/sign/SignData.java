package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.plugin.network.IllegalCharacterProcessResult;
import net.momirealms.craftengine.core.plugin.network.NetworkManager;
import net.momirealms.sparrow.nbt.CompoundTag;
import net.momirealms.sparrow.nbt.ListTag;
import net.momirealms.sparrow.nbt.StringTag;
import net.momirealms.sparrow.nbt.Tag;
import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Everything a writable sign stores, and its persistent format.
 * <p>
 * The data lives in the furniture's custom data under {@value #KEY}. Format v1:
 * <pre>
 * btc:sign: { v: 1, front: { l: ["", "", "", ""], c: "black", g: 0b },
 *             back: { ... },   // omitted while the back is empty
 *             wax: 0b, by: [I; uuid], at: epochMillis }
 * </pre>
 * Anything that is not a well-formed v1 payload (another version, or a v1 payload that fails validation) is
 * kept verbatim as {@link Unsupported}: it renders as an empty sign, rejects every write and is written back
 * unchanged, so a downgrade or a bug never destroys what a player wrote.
 */
public sealed interface SignData {
    String KEY = "btc:sign";
    int FORMAT_VERSION = 1;

    /**
     * Reads the stored value.
     *
     * @param stored the tag found under {@link #KEY}, or {@code null} when the sign was never written
     */
    static @NotNull SignData read(@Nullable Tag stored) {
        if (stored == null) return Readable.EMPTY;
        try {
            if (stored instanceof CompoundTag sign && sign.getInt("v", -1) == FORMAT_VERSION) {
                return new Readable(
                        readText(sign.getCompound("front")),
                        readText(sign.getCompound("back")),
                        sign.getBoolean("wax"),
                        sign.getUUID("by", null),
                        sign.getLong("at", 0L)
                );
            }
        } catch (RuntimeException malformed) {
            // Falls through: a payload that claims v1 but is invalid is preserved like an unknown version.
        }
        return new Unsupported(stored);
    }

    private static SignText readText(@Nullable CompoundTag face) {
        if (face == null) return SignText.EMPTY;
        ListTag lines = face.getList("l");
        if (lines == null) throw new IllegalArgumentException("Missing line list");
        if (lines.size() != SignText.LINE_COUNT) {
            throw new IllegalArgumentException("A sign face has exactly " + SignText.LINE_COUNT + " lines, got " + lines.size());
        }
        List<String> read = new ArrayList<>(SignText.LINE_COUNT);
        for (int i = 0; i < SignText.LINE_COUNT; i++) {
            if (!(lines.get(i) instanceof StringTag line)) throw new IllegalArgumentException("Line " + i + " is not a string");
            read.add(stripCraftEngineTags(stripUnsafeCharacters(line.value())));
        }
        DyeColor color = DyeColor.valueOf(face.getString("c", "black").toUpperCase(Locale.ROOT));
        return new SignText(read, color, face.getBoolean("g"));
    }

    /**
     * Minimal decode-time filter: a payload forged outside the editor (FAWE, {@code /data}) must never reach
     * the display with CraftEngine glyphs (private use), legacy colour codes or direction overrides. The full
     * sanitising of player input stays with the editing code; this is the backstop for stored data.
     */
    static String stripUnsafeCharacters(String line) {
        StringBuilder kept = null;
        for (int i = 0; i < line.length(); ) {
            int codePoint = line.codePointAt(i);
            int width = Character.charCount(codePoint);
            if (isUnsafe(codePoint)) {
                if (kept == null) kept = new StringBuilder(line.length()).append(line, 0, i);
            } else if (kept != null) {
                kept.appendCodePoint(codePoint);
            }
            i += width;
        }
        return kept == null ? line : kept.toString();
    }

    /**
     * CraftEngine's own illegal-character pass ({@code <image:…>}, {@code <shift:…>}…), as for vanilla sign updates.
     * Skipped when CraftEngine is not initialised (unit tests); a live plugin always is. Goes through the core
     * singleton, not BukkitNetworkManager, whose static init needs NMS.
     */
    private static String stripCraftEngineTags(String line) {
        if (line.isEmpty()) return line;
        NetworkManager network;
        try {
            network = CraftEngine.instance().networkManager();
        } catch (IllegalStateException notInitialised) {
            return line;
        }
        if (network == null) return line;
        IllegalCharacterProcessResult result = network.processIllegalCharacters(line);
        return result.has() ? result.text() : line;
    }

    private static boolean isUnsafe(int codePoint) {
        return codePoint == 0xA7 // section sign, legacy colour code prefix
                || Character.getType(codePoint) == Character.PRIVATE_USE
                || codePoint >= 0x202A && codePoint <= 0x202E
                || codePoint >= 0x2066 && codePoint <= 0x2069
                || codePoint == 0x200E || codePoint == 0x200F
                || codePoint == 0x2028 || codePoint == 0x2029;
    }

    private static CompoundTag writeText(SignText text) {
        ListTag lines = new ListTag();
        for (String line : text.lines()) {
            lines.add(new StringTag(line));
        }
        CompoundTag face = new CompoundTag();
        face.put("l", lines);
        face.putString("c", text.color().name().toLowerCase(Locale.ROOT));
        face.putBoolean("g", text.glowing());
        return face;
    }

    /** Adds this data to the furniture's custom data; writes nothing when there is nothing worth storing. */
    void writeTo(@NotNull CompoundTag customData);

    /**
     * A well-formed v1 payload.
     *
     * @param front          text of the front face
     * @param back           text of the back face; {@link SignText#EMPTY} for a sign without a back
     * @param waxed          whether the sign is sealed; the format stores it, enforcing it is the caller's job
     * @param author         last editor, or {@code null}
     * @param editedAtMillis epoch milliseconds of the last edit, {@code 0} when unknown
     */
    record Readable(@NotNull SignText front, @NotNull SignText back, boolean waxed, @Nullable UUID author, long editedAtMillis) implements SignData {
        public static final Readable EMPTY = new Readable(SignText.EMPTY, SignText.EMPTY, false, null, 0L);

        public SignText text(SignFace face) {
            return face == SignFace.FRONT ? this.front : this.back;
        }

        public Readable withText(SignFace face, SignText text) {
            return face == SignFace.FRONT
                    ? new Readable(text, this.back, this.waxed, this.author, this.editedAtMillis)
                    : new Readable(this.front, text, this.waxed, this.author, this.editedAtMillis);
        }

        public Readable withWaxed(boolean waxed) {
            return new Readable(this.front, this.back, waxed, this.author, this.editedAtMillis);
        }

        public Readable withAuthor(@Nullable UUID author, long editedAtMillis) {
            return new Readable(this.front, this.back, this.waxed, author, editedAtMillis);
        }

        @Override
        public void writeTo(@NotNull CompoundTag customData) {
            if (this.equals(EMPTY)) return;
            CompoundTag sign = new CompoundTag();
            sign.putInt("v", FORMAT_VERSION);
            sign.put("front", writeText(this.front));
            if (!this.back.equals(SignText.EMPTY)) {
                sign.put("back", writeText(this.back));
            }
            sign.putBoolean("wax", this.waxed);
            if (this.author != null) {
                sign.putUUID("by", this.author);
            }
            if (this.editedAtMillis != 0L) {
                sign.putLong("at", this.editedAtMillis);
            }
            customData.put(KEY, sign);
        }
    }

    /** A payload this version cannot interpret, kept as found. */
    record Unsupported(@NotNull Tag raw) implements SignData {
        @Override
        public void writeTo(@NotNull CompoundTag customData) {
            customData.put(KEY, this.raw.deepClone());
        }
    }
}
