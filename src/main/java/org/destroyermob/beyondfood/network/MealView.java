package org.destroyermob.beyondfood.network;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.destroyermob.beyondfood.food.FoodRole;

public record MealView(
        ResourceLocation itemId,
        float healthBonus,
        float regenerationPerMinute,
        int remainingTicks,
        int totalTicks,
        FoodRole role,
        List<ResourceLocation> reactions,
        List<ResourceLocation> boonEffects
) {
    public MealView {
        reactions = List.copyOf(reactions);
        boonEffects = List.copyOf(boonEffects);
    }
}
