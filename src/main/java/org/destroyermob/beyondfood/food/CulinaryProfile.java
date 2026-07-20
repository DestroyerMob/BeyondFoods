package org.destroyermob.beyondfood.food;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

public record CulinaryProfile(
        Map<ResourceLocation, Integer> traits,
        List<ResourceLocation> families,
        List<ResourceLocation> reactions,
        List<MealBoon> boons,
        FoodRole roleOverride,
        float healthMultiplier,
        float recoveryMultiplier,
        float durationMultiplier
) {
    public static final CulinaryProfile EMPTY = new CulinaryProfile(
            Map.of(), List.of(), List.of(), List.of(), null, 1.0F, 1.0F, 1.0F);

    public CulinaryProfile {
        Map<ResourceLocation, Integer> sanitized = new LinkedHashMap<>();
        traits.forEach((trait, level) -> {
            if (level != null && level > 0) {
                sanitized.put(trait, level);
            }
        });
        traits = Collections.unmodifiableMap(sanitized);
        families = List.copyOf(families);
        reactions = List.copyOf(reactions);
        boons = List.copyOf(boons);
        healthMultiplier = Math.max(0.0F, healthMultiplier);
        recoveryMultiplier = Math.max(0.0F, recoveryMultiplier);
        durationMultiplier = Math.max(0.0F, durationMultiplier);
    }

    public boolean hasIngredients() {
        return !traits.isEmpty() || !families.isEmpty();
    }

    public boolean hasReaction() {
        return !reactions.isEmpty();
    }
}
