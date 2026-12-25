package com.huziyang520.keenlib.headwear;

/**
 * Manual adjustment applied on top of automatic headwear placement for one entity type.
 *
 * <p>Offsets are in blocks in the head's local frame (x right, y up, z front); {@code scale}
 * multiplies the fitted size and {@code yaw} turns the item in degrees around the vertical axis.
 */
public record HeadwearTuning(float offsetX, float offsetY, float offsetZ, float scale, float yaw) {

    public static final HeadwearTuning DEFAULT = new HeadwearTuning(0.0F, 0.0F, 0.0F, 1.0F, 0.0F);

    public HeadwearTuning {
        if (!Float.isFinite(offsetX) || !Float.isFinite(offsetY) || !Float.isFinite(offsetZ)
                || !Float.isFinite(scale) || !Float.isFinite(yaw) || scale <= 0.0F) {
            throw new IllegalArgumentException("Invalid headwear tuning");
        }
    }
}
