package org.destroyermob.beyondfood.food;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

public record FoodProfile(
        ResourceLocation itemId,
        float healthBonus,
        float regenerationPerMinute,
        int durationTicks,
        List<ProfileEffect> effects
) {
    public FoodProfile {
        healthBonus = Math.max(0.0F, healthBonus);
        regenerationPerMinute = Math.max(0.0F, regenerationPerMinute);
        durationTicks = Math.max(0, durationTicks);
        effects = List.copyOf(effects);
    }

    public boolean isEmpty() {
        return healthBonus <= 0.0F && regenerationPerMinute <= 0.0F && effects.isEmpty();
    }

    public float score() {
        return healthBonus * 2.0F + regenerationPerMinute + durationTicks / 1200.0F;
    }
}
