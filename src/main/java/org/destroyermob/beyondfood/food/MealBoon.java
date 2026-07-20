package org.destroyermob.beyondfood.food;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

public record MealBoon(ResourceLocation id, ResourceLocation effectId, int amplifier, boolean beneficial) {
    private static final int REFRESH_DURATION_TICKS = 80;

    public MealBoon {
        amplifier = Math.max(0, amplifier);
    }

    public MealBoon(ResourceLocation id, ResourceLocation effectId, int amplifier) {
        this(id, effectId, amplifier, true);
    }

    public void refresh(ServerPlayer player) {
        BuiltInRegistries.MOB_EFFECT.getHolder(effectId).ifPresent(effect -> {
            MobEffectInstance active = player.getEffect(effect);
            if (active != null && (active.getAmplifier() > amplifier
                    || active.getAmplifier() == amplifier && active.getDuration() > 60)) {
                return;
            }
            player.addEffect(new MobEffectInstance(effect, REFRESH_DURATION_TICKS, amplifier, true, false, true));
        });
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id.toString());
        tag.putString("effect", effectId.toString());
        tag.putInt("amplifier", amplifier);
        tag.putBoolean("beneficial", beneficial);
        return tag;
    }

    public static MealBoon load(CompoundTag tag) {
        return new MealBoon(
                ResourceLocation.parse(tag.getString("id")),
                ResourceLocation.parse(tag.getString("effect")),
                tag.getInt("amplifier"),
                !tag.contains("beneficial") || tag.getBoolean("beneficial")
        );
    }
}
