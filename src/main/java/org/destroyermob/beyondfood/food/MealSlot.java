package org.destroyermob.beyondfood.food;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.destroyermob.beyondfood.network.MealView;

public record MealSlot(
        ResourceLocation itemId,
        float healthBonus,
        float regenerationPerMinute,
        int remainingTicks,
        int totalTicks
) {
    public MealSlot {
        healthBonus = Math.max(0.0F, healthBonus);
        regenerationPerMinute = Math.max(0.0F, regenerationPerMinute);
        remainingTicks = Math.max(0, remainingTicks);
        totalTicks = Math.max(1, totalTicks);
    }

    public static MealSlot fromProfile(FoodProfile profile) {
        return new MealSlot(
                profile.itemId(),
                profile.healthBonus(),
                profile.regenerationPerMinute(),
                profile.durationTicks(),
                profile.durationTicks()
        );
    }

    public MealSlot tick() {
        return new MealSlot(itemId, healthBonus, regenerationPerMinute, remainingTicks - 1, totalTicks);
    }

    public boolean expired() {
        return remainingTicks <= 0;
    }

    public MealView view() {
        return new MealView(itemId, healthBonus, regenerationPerMinute, remainingTicks, totalTicks);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("item", itemId.toString());
        tag.putFloat("health", healthBonus);
        tag.putFloat("recovery", regenerationPerMinute);
        tag.putInt("remaining", remainingTicks);
        tag.putInt("total", totalTicks);
        return tag;
    }

    public static MealSlot load(CompoundTag tag) {
        return new MealSlot(
                ResourceLocation.parse(tag.getString("item")),
                tag.getFloat("health"),
                tag.getFloat("recovery"),
                tag.getInt("remaining"),
                tag.getInt("total")
        );
    }
}
