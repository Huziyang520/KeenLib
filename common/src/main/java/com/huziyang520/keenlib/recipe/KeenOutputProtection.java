package com.huziyang520.keenlib.recipe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Locale;

/**
 * Per-output protection against lightning and fire/lava damage.
 */
public record KeenOutputProtection(Mode mode, int ticks) {

    public enum Mode {
        NONE,
        TIMED,
        INFINITE,
        UNTIL_PICKED_UP
    }

    public static final KeenOutputProtection NONE = new KeenOutputProtection(Mode.NONE, 0);
    public static final KeenOutputProtection INFINITE = new KeenOutputProtection(Mode.INFINITE, 0);
    public static final KeenOutputProtection UNTIL_PICKED_UP = new KeenOutputProtection(Mode.UNTIL_PICKED_UP, 0);

    public KeenOutputProtection {
        if (mode == null) {
            mode = Mode.NONE;
        }
        if (mode == Mode.TIMED) {
            if (ticks <= 0) {
                throw new IllegalArgumentException("Timed output protection requires ticks > 0");
            }
        } else {
            ticks = 0;
        }
    }

    public static KeenOutputProtection timed(int ticks) {
        return new KeenOutputProtection(Mode.TIMED, ticks);
    }

    public boolean isNone() {
        return mode == Mode.NONE;
    }

    private static final Codec<KeenOutputProtection> OBJECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("mode").forGetter(p -> p.mode().name().toLowerCase(Locale.ROOT)),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("ticks", 0).forGetter(KeenOutputProtection::ticks)
    ).apply(instance, KeenOutputProtection::fromObject));

    private static final Codec<KeenOutputProtection> STRING_CODEC = Codec.STRING.xmap(
            KeenOutputProtection::fromString,
            p -> p.mode().name().toLowerCase(Locale.ROOT));

    public static final Codec<KeenOutputProtection> CODEC = Codec.either(OBJECT_CODEC, STRING_CODEC).xmap(
            either -> either.left().isPresent() ? either.left().get() : either.right().orElseThrow(),
            Either::left);

    private static KeenOutputProtection fromString(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "none", "off", "false" -> NONE;
            case "infinite", "always" -> INFINITE;
            case "until_picked_up", "until-picked-up", "pickup" -> UNTIL_PICKED_UP;
            default -> throw new IllegalArgumentException("Unknown protection mode: " + value
                    + " (timed needs {\"mode\":\"timed\",\"ticks\":N})");
        };
    }

    private static KeenOutputProtection fromObject(String mode, int ticks) {
        return switch (mode.toLowerCase(Locale.ROOT)) {
            case "none", "off" -> NONE;
            case "infinite", "always" -> INFINITE;
            case "until_picked_up", "until-picked-up", "pickup" -> UNTIL_PICKED_UP;
            case "timed", "duration" -> timed(ticks);
            default -> throw new IllegalArgumentException("Unknown protection mode: " + mode);
        };
    }
}
