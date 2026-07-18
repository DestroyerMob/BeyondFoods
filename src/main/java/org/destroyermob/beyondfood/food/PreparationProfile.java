package org.destroyermob.beyondfood.food;

public record PreparationProfile(float healthMultiplier, float recoveryMultiplier, float durationMultiplier) {
    public static final PreparationProfile CRAFTED = new PreparationProfile(0.72F, 0.82F, 1.0F);
    public static final PreparationProfile COOKED = new PreparationProfile(0.92F, 1.18F, 1.18F);
    public static final PreparationProfile SLOW_COOKED = new PreparationProfile(1.0F, 1.35F, 1.35F);

    public PreparationProfile {
        healthMultiplier = Math.max(0.0F, healthMultiplier);
        recoveryMultiplier = Math.max(0.0F, recoveryMultiplier);
        durationMultiplier = Math.max(0.0F, durationMultiplier);
    }
}
