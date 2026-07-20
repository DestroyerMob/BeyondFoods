package org.destroyermob.beyondfood.food;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

public record FoodProfile(
        ResourceLocation itemId,
        float healthBonus,
        float regenerationPerMinute,
        int durationTicks,
        List<ProfileEffect> effects,
        FoodRole role,
        ProfileSource source,
        ResourceLocation sourceId,
        CulinaryProfile culinary
) {
    public FoodProfile {
        healthBonus = Math.max(0.0F, healthBonus);
        regenerationPerMinute = Math.max(0.0F, regenerationPerMinute);
        durationTicks = Math.max(0, durationTicks);
        effects = List.copyOf(effects);
        role = role == null ? FoodRole.classify(healthBonus, regenerationPerMinute, durationTicks, effects) : role;
        source = source == null ? ProfileSource.FALLBACK : source;
        culinary = culinary == null ? CulinaryProfile.EMPTY : culinary;
    }

    public FoodProfile(
            ResourceLocation itemId,
            float healthBonus,
            float regenerationPerMinute,
            int durationTicks,
            List<ProfileEffect> effects,
            FoodRole role,
            ProfileSource source,
            ResourceLocation sourceId
    ) {
        this(itemId, healthBonus, regenerationPerMinute, durationTicks, effects,
                role, source, sourceId, CulinaryProfile.EMPTY);
    }

    public FoodProfile(
            ResourceLocation itemId,
            float healthBonus,
            float regenerationPerMinute,
            int durationTicks,
            List<ProfileEffect> effects
    ) {
        this(itemId, healthBonus, regenerationPerMinute, durationTicks, effects,
                FoodRole.classify(healthBonus, regenerationPerMinute, durationTicks, effects),
                ProfileSource.FALLBACK, itemId, CulinaryProfile.EMPTY);
    }

    public boolean isEmpty() {
        return healthBonus <= 0.0F && regenerationPerMinute <= 0.0F && effects.isEmpty()
                && !culinary.hasIngredients() && !culinary.hasReaction();
    }

    public float score() {
        return healthBonus * 2.0F + regenerationPerMinute + durationTicks / 1200.0F
                + (float) culinary.boons().stream().filter(MealBoon::beneficial).count() * 8.0F;
    }

    public FoodProfile withProvenance(ProfileSource newSource, ResourceLocation newSourceId) {
        return new FoodProfile(itemId, healthBonus, regenerationPerMinute, durationTicks, effects,
                role, newSource, newSourceId, culinary);
    }
}
