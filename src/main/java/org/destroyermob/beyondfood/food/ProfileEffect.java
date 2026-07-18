package org.destroyermob.beyondfood.food;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

public record ProfileEffect(ResourceLocation effectId, int durationTicks, int amplifier, float chance) {
    public ProfileEffect {
        durationTicks = Math.max(1, durationTicks);
        amplifier = Math.max(0, amplifier);
        chance = Math.max(0.0F, Math.min(1.0F, chance));
    }

    public void apply(ServerPlayer player) {
        if (chance <= 0.0F || player.getRandom().nextFloat() > chance) {
            return;
        }
        BuiltInRegistries.MOB_EFFECT.getHolder(effectId).ifPresent(effect ->
                player.addEffect(new MobEffectInstance(effect, durationTicks, amplifier)));
    }
}
