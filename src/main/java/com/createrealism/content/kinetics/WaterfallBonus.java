package com.createrealism.content.kinetics;

/** Independent multipliers for wheel RPM and total stress capacity. */
public enum WaterfallBonus {
    NONE(1, 1),
    SMALL(1.125f, 1.15f),
    MEDIUM(1.25f, 1.30f),
    LARGE(1.5f, 1.50f),
    HIGH(1.75f, 1.75f),
    VERY_HIGH(2, 2);

    public final float rpm;
    public final float capacity;

    WaterfallBonus(float rpm, float capacity) {
        this.rpm = rpm;
        this.capacity = capacity;
    }

    public static WaterfallBonus forHeight(int height) {
        if (height >= 30) return VERY_HIGH;
        if (height >= 20) return HIGH;
        if (height >= 10) return LARGE;
        if (height >= 6) return MEDIUM;
        if (height >= Waterfall.MIN_DROP) return SMALL;
        return NONE;
    }

    // Create multiplies the returned capacity by the absolute generated RPM.
    public float perRpm() {
        return capacity / rpm;
    }
}
