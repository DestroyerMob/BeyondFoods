package org.destroyermob.beyondfood.network;

import net.minecraft.resources.ResourceLocation;

public record MealView(
        ResourceLocation itemId,
        float healthBonus,
        float regenerationPerMinute,
        int remainingTicks,
        int totalTicks
) {
}
