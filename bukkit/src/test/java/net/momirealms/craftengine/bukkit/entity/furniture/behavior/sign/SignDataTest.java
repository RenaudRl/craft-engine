package net.momirealms.craftengine.bukkit.entity.furniture.behavior.sign;

import net.momirealms.sparrow.nbt.CompoundTag;
import net.momirealms.sparrow.nbt.ListTag;
import net.momirealms.sparrow.nbt.StringTag;
import org.bukkit.DyeColor;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SignDataTest {
    private static final UUID AUTHOR = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    private static SignData.Readable sample() {
        return new SignData.Readable(
                new SignText(List.of("Hello", "", "world", "é😀"), DyeColor.RED, true),
                new SignText(List.of("", "back", "", ""), DyeColor.LIGHT_BLUE, false),
                true, AUTHOR, 1_762_000_000_000L);
    }

    private static String chars(int... codePoints) {
        return new String(codePoints, 0, codePoints.length);
    }

    private static CompoundTag write(SignData data) {
        CompoundTag customData = new CompoundTag();
        data.writeTo(customData);
        return customData;
    }

    @Test
    void v1RoundTripKeepsEveryField() {
        CompoundTag customData = write(sample());

        SignData read = SignData.read(customData.get(SignData.KEY));

        assertEquals(sample(), read);
    }

    @Test
    void v1PayloadHasTheDocumentedShape() {
        CompoundTag sign = write(sample()).getCompound(SignData.KEY);

        assertEquals(1, sign.getInt("v"));
        assertTrue(sign.getBoolean("wax"));
        assertEquals(AUTHOR, sign.getUUID("by"));
        assertEquals(1_762_000_000_000L, sign.getLong("at"));
        CompoundTag front = sign.getCompound("front");
        assertEquals(4, front.getList("l").size());
        assertEquals("Hello", front.getList("l").getString(0));
        assertEquals("red", front.getString("c"));
        assertTrue(front.getBoolean("g"));
        assertEquals("light_blue", sign.getCompound("back").getString("c"));
    }

    @Test
    void emptyBackIsOmittedAndEmptySignWritesNothing() {
        SignData.Readable frontOnly = SignData.Readable.EMPTY.withText(SignFace.FRONT, new SignText(List.of("x", "", "", ""), DyeColor.BLACK, false));

        assertFalse(write(frontOnly).getCompound(SignData.KEY).containsKey("back"));
        assertTrue(write(SignData.Readable.EMPTY).isEmpty());
    }

    @Test
    void missingDataReadsAsEmptySign() {
        assertEquals(SignData.Readable.EMPTY, SignData.read(null));
    }

    @Test
    void unknownVersionIsKeptVerbatimAndWrittenBackUnchanged() {
        CompoundTag future = new CompoundTag();
        future.putInt("v", 2);
        future.putString("surprise", "from the future");
        CompoundTag front = new CompoundTag();
        front.putString("text", "kept");
        future.put("front", front);

        SignData read = SignData.read(future);
        CompoundTag saved = write(read);

        assertInstanceOf(SignData.Unsupported.class, read);
        assertEquals(future, saved.get(SignData.KEY));
        assertNotSame(future, saved.get(SignData.KEY), "the written tag must be a copy, not the live one");
    }

    @Test
    void v1PayloadThatFailsValidationIsPreservedLikeAnUnknownVersion() {
        CompoundTag broken = write(sample()).getCompound(SignData.KEY);
        ListTag fiveLines = new ListTag();
        for (int i = 0; i < 5; i++) fiveLines.add(new StringTag("x"));
        broken.getCompound("front").put("l", fiveLines);

        SignData read = SignData.read(broken);

        assertInstanceOf(SignData.Unsupported.class, read);
        assertEquals(broken, write(read).get(SignData.KEY));
    }

    @Test
    void v1PayloadWithAnUnknownColourIsPreserved() {
        CompoundTag broken = write(sample()).getCompound(SignData.KEY);
        broken.getCompound("front").putString("c", "ultraviolet");

        assertInstanceOf(SignData.Unsupported.class, SignData.read(broken));
    }

    @Test
    void forgedCharactersAreStrippedWhenDecoding() {
        String forged = "a" + chars(0xE000, 0xA7, 0x202A, 0x2066, 0x200E, 0x200F, 0x2028, 0x2029) + "b" + chars(0x1F600);
        CompoundTag stored = write(sample()).getCompound(SignData.KEY);
        ListTag lines = new ListTag();
        lines.add(new StringTag(forged));
        for (int i = 1; i < 4; i++) lines.add(new StringTag(""));
        stored.getCompound("front").put("l", lines);

        SignData.Readable read = (SignData.Readable) SignData.read(stored);

        assertEquals("ab" + chars(0x1F600), read.front().lines().get(0), "emoji kept, filtered characters removed");
    }

    @Test
    void faceWithTheWrongNumberOfLinesIsRejectedWithoutReadingThem() {
        CompoundTag broken = write(sample()).getCompound(SignData.KEY);
        ListTag many = new ListTag();
        for (int i = 0; i < 10_000; i++) many.add(new StringTag("x"));
        broken.getCompound("front").put("l", many);

        assertInstanceOf(SignData.Unsupported.class, SignData.read(broken));
    }

    @Test
    void payloadWithoutVersionIsPreserved() {
        CompoundTag noVersion = new CompoundTag();
        noVersion.put("front", new CompoundTag());

        assertInstanceOf(SignData.Unsupported.class, SignData.read(noVersion));
    }
}
