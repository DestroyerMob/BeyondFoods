package org.destroyermob.beyondfood.food;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.destroyermob.beyondfood.network.MealView;

public record MealSlot(
        ResourceLocation itemId,
        float healthBonus,
        float regenerationPerMinute,
        int remainingTicks,
        int totalTicks,
        FoodRole role,
        List<ResourceLocation> reactions,
        List<MealBoon> boons
) {
    public MealSlot {
        healthBonus = Math.max(0.0F, healthBonus);
        regenerationPerMinute = Math.max(0.0F, regenerationPerMinute);
        remainingTicks = Math.max(0, remainingTicks);
        totalTicks = Math.max(1, totalTicks);
        role = role == null ? FoodRole.BALANCED : role;
        reactions = List.copyOf(reactions);
        boons = List.copyOf(boons);
    }

    public static MealSlot fromProfile(FoodProfile profile) {
        return fromProfile(profile, 1.0F);
    }

    public static MealSlot fromProfile(FoodProfile profile, float coreStatMultiplier) {
        float multiplier = Math.max(0.0F, coreStatMultiplier);
        return new MealSlot(
                profile.itemId(),
                profile.healthBonus() * multiplier,
                profile.regenerationPerMinute() * multiplier,
                Math.round(profile.durationTicks() * multiplier),
                Math.round(profile.durationTicks() * multiplier),
                profile.role(),
                profile.culinary().reactions(),
                profile.culinary().boons()
        );
    }

    public MealSlot tick() {
        return new MealSlot(itemId, healthBonus, regenerationPerMinute, remainingTicks - 1, totalTicks, role,
                reactions, boons);
    }

    public boolean expired() {
        return remainingTicks <= 0;
    }

    public MealView view() {
        return new MealView(itemId, healthBonus, regenerationPerMinute, remainingTicks, totalTicks, role,
                reactions, boons.stream().map(MealBoon::effectId).toList());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("item", itemId.toString());
        tag.putFloat("health", healthBonus);
        tag.putFloat("recovery", regenerationPerMinute);
        tag.putInt("remaining", remainingTicks);
        tag.putInt("total", totalTicks);
        tag.putString("role", role.serializedName());
        ListTag reactionTags = new ListTag();
        reactions.forEach(reaction -> reactionTags.add(StringTag.valueOf(reaction.toString())));
        tag.put("reactions", reactionTags);
        ListTag boonTags = new ListTag();
        boons.forEach(boon -> boonTags.add(boon.save()));
        tag.put("boons", boonTags);
        return tag;
    }

    public static MealSlot load(CompoundTag tag) {
        List<ResourceLocation> reactions = new ArrayList<>();
        ListTag reactionTags = tag.getList("reactions", Tag.TAG_STRING);
        for (int index = 0; index < reactionTags.size(); index++) {
            reactions.add(ResourceLocation.parse(reactionTags.getString(index)));
        }
        List<MealBoon> boons = new ArrayList<>();
        ListTag boonTags = tag.getList("boons", Tag.TAG_COMPOUND);
        for (int index = 0; index < boonTags.size(); index++) {
            boons.add(MealBoon.load(boonTags.getCompound(index)));
        }
        return new MealSlot(
                ResourceLocation.parse(tag.getString("item")),
                tag.getFloat("health"),
                tag.getFloat("recovery"),
                tag.getInt("remaining"),
                tag.getInt("total"),
                tag.contains("role") ? FoodRole.parse(tag.getString("role")) : FoodRole.BALANCED,
                reactions,
                boons
        );
    }
}
