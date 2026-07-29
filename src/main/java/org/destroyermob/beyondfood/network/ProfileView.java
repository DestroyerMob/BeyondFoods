package org.destroyermob.beyondfood.network;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.destroyermob.beyondfood.food.FoodProfile;
import org.destroyermob.beyondfood.food.FoodRole;
import org.destroyermob.beyondfood.food.ProfileSource;
import net.minecraft.world.item.ItemStack;

public record ProfileView(
        ResourceLocation itemId,
        int stackHash,
        float healthBonus,
        float regenerationPerMinute,
        int durationTicks,
        boolean varietyBonusAvailable,
        FoodRole role,
        ProfileSource source,
        ResourceLocation sourceId,
        List<ResourceLocation> effects,
        Map<ResourceLocation, Integer> traits,
        List<ResourceLocation> families,
        List<ResourceLocation> reactions,
        List<ResourceLocation> boonEffects
) {
    public ProfileView {
        effects = List.copyOf(effects);
        traits = Collections.unmodifiableMap(new LinkedHashMap<>(traits));
        families = List.copyOf(families);
        reactions = List.copyOf(reactions);
        boonEffects = List.copyOf(boonEffects);
    }

    public static ProfileView from(FoodProfile profile, ItemStack stack, boolean varietyBonusAvailable) {
        return new ProfileView(
                profile.itemId(),
                ItemStack.hashItemAndComponents(stack),
                profile.healthBonus(),
                profile.regenerationPerMinute(),
                profile.durationTicks(),
                varietyBonusAvailable,
                profile.role(),
                profile.source(),
                profile.sourceId(),
                profile.effects().stream().map(effect -> effect.effectId()).toList(),
                profile.culinary().traits(),
                profile.culinary().families(),
                profile.culinary().reactions(),
                profile.culinary().boons().stream().map(boon -> boon.effectId()).toList()
        );
    }

    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeResourceLocation(itemId);
        buffer.writeInt(stackHash);
        buffer.writeFloat(healthBonus);
        buffer.writeFloat(regenerationPerMinute);
        buffer.writeVarInt(durationTicks);
        buffer.writeBoolean(varietyBonusAvailable);
        buffer.writeEnum(role);
        buffer.writeEnum(source);
        buffer.writeBoolean(sourceId != null);
        if (sourceId != null) {
            buffer.writeResourceLocation(sourceId);
        }
        buffer.writeVarInt(effects.size());
        for (ResourceLocation effect : effects) {
            buffer.writeResourceLocation(effect);
        }
        buffer.writeVarInt(traits.size());
        traits.forEach((trait, level) -> {
            buffer.writeResourceLocation(trait);
            buffer.writeVarInt(level);
        });
        writeIds(buffer, families);
        writeIds(buffer, reactions);
        writeIds(buffer, boonEffects);
    }

    public static ProfileView read(RegistryFriendlyByteBuf buffer) {
        ResourceLocation itemId = buffer.readResourceLocation();
        int stackHash = buffer.readInt();
        float health = buffer.readFloat();
        float recovery = buffer.readFloat();
        int duration = buffer.readVarInt();
        boolean varietyBonusAvailable = buffer.readBoolean();
        FoodRole role = buffer.readEnum(FoodRole.class);
        ProfileSource source = buffer.readEnum(ProfileSource.class);
        ResourceLocation sourceId = buffer.readBoolean() ? buffer.readResourceLocation() : null;
        int encodedEffectCount = buffer.readVarInt();
        ArrayList<ResourceLocation> effects = new ArrayList<>(Math.min(32, encodedEffectCount));
        for (int index = 0; index < encodedEffectCount; index++) {
            ResourceLocation effect = buffer.readResourceLocation();
            if (index < 32) {
                effects.add(effect);
            }
        }
        int encodedTraitCount = buffer.readVarInt();
        Map<ResourceLocation, Integer> traits = new LinkedHashMap<>();
        for (int index = 0; index < encodedTraitCount; index++) {
            ResourceLocation trait = buffer.readResourceLocation();
            int level = buffer.readVarInt();
            if (index < 32) traits.put(trait, level);
        }
        return new ProfileView(itemId, stackHash, health, recovery, duration, varietyBonusAvailable,
                role, source, sourceId, effects, traits, readIds(buffer), readIds(buffer), readIds(buffer));
    }

    private static void writeIds(RegistryFriendlyByteBuf buffer, List<ResourceLocation> ids) {
        buffer.writeVarInt(ids.size());
        ids.forEach(buffer::writeResourceLocation);
    }

    private static List<ResourceLocation> readIds(RegistryFriendlyByteBuf buffer) {
        int encodedSize = buffer.readVarInt();
        List<ResourceLocation> ids = new ArrayList<>(Math.min(32, encodedSize));
        for (int index = 0; index < encodedSize; index++) {
            ResourceLocation id = buffer.readResourceLocation();
            if (index < 32) ids.add(id);
        }
        return ids;
    }
}
