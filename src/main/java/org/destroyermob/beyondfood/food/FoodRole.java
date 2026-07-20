package org.destroyermob.beyondfood.food;

import java.util.List;

public enum FoodRole {
    BALANCED("balanced", 0xFFF2C879),
    HEARTY("hearty", 0xFFE57373),
    RESTORATIVE("restorative", 0xFF81C784),
    SUSTAINING("sustaining", 0xFF64B5F6),
    UTILITY("utility", 0xFFBA68C8);

    private final String serializedName;
    private final int color;

    FoodRole(String serializedName, int color) {
        this.serializedName = serializedName;
        this.color = color;
    }

    public String serializedName() {
        return serializedName;
    }

    public String translationKey() {
        return "role.beyondfood." + serializedName;
    }

    public int color() {
        return color;
    }

    public static FoodRole parse(String value) {
        for (FoodRole role : values()) {
            if (role.serializedName.equalsIgnoreCase(value)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown food role: " + value);
    }

    public static FoodRole classify(float health, float recovery, int durationTicks, List<ProfileEffect> effects) {
        if (!effects.isEmpty()) {
            return UTILITY;
        }

        float healthIndex = health / 8.0F;
        float recoveryIndex = recovery / 8.0F;
        float durationIndex = durationTicks / 18000.0F;
        float largest = Math.max(healthIndex, Math.max(recoveryIndex, durationIndex));
        float second = healthIndex + recoveryIndex + durationIndex - largest
                - Math.min(healthIndex, Math.min(recoveryIndex, durationIndex));
        if (largest < second * 1.15F) {
            return BALANCED;
        }
        if (largest == healthIndex) {
            return HEARTY;
        }
        if (largest == recoveryIndex) {
            return RESTORATIVE;
        }
        return SUSTAINING;
    }
}
