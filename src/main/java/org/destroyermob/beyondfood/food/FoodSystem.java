package org.destroyermob.beyondfood.food;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.destroyermob.beyondfood.BeyondFood;
import org.destroyermob.beyondfood.network.ModNetworking;

public final class FoodSystem {
    private static final int HUNGER_SENTINEL = 17;

    private FoodSystem() {
    }

    public static void onFoodStarted(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack food = event.getItem();
        FoodProperties properties = food.getFoodProperties(player);
        if (properties == null && !food.has(DataComponents.FOOD)) {
            return;
        }

        PlayerMealState state = PlayerMealState.load(player);
        PlayerMealState.Admission admission = state.admissionFor(BuiltInRegistries.ITEM.getKey(food.getItem()));
        if (admission == PlayerMealState.Admission.ALLOWED) {
            return;
        }

        event.setCanceled(true);
        event.setDuration(0);
        Component message = admission == PlayerMealState.Admission.ALREADY_ACTIVE
                ? Component.translatable("message.beyondfood.already_active", food.getHoverName())
                : Component.translatable("message.beyondfood.slots_full");
        player.displayClientMessage(message, true);
    }

    public static void onFoodFinished(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack eaten = event.getItem();
        FoodProperties food = eaten.getFoodProperties(player);
        if (food == null && !eaten.has(DataComponents.FOOD)) {
            return;
        }

        FoodProfile profile = FoodProfileResolver.resolve(
                eaten,
                player.server.getRecipeManager(),
                player.serverLevel().registryAccess()
        );
        if (profile.isEmpty()) {
            return;
        }

        PlayerMealState state = PlayerMealState.load(player);
        if (!state.add(profile)) {
            return;
        }
        state.save(player);
        applyMaxHealth(player, state.totalHealthBonus());
        for (ProfileEffect effect : profile.effects()) {
            effect.apply(player);
        }
        suppressHunger(player);
        ModNetworking.sync(player, state);
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        suppressHunger(player);

        PlayerMealState state = PlayerMealState.load(player);
        boolean changed = state.tick(player);
        applyMaxHealth(player, state.totalHealthBonus());
        state.save(player);
        if (changed || player.tickCount % 20 == 0) {
            ModNetworking.sync(player, state);
        }
    }

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        suppressHunger(player);
        PlayerMealState state = PlayerMealState.load(player);
        applyMaxHealth(player, state.totalHealthBonus());
        ModNetworking.sync(player, state);
    }

    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.isWasDeath()) {
            player.getPersistentData().remove(PlayerMealState.ROOT_KEY);
            applyMaxHealth(player, 0.0F);
        } else {
            CompoundData.copyMealData(event.getOriginal(), player);
            PlayerMealState state = PlayerMealState.load(player);
            applyMaxHealth(player, state.totalHealthBonus());
        }
    }

    public static void clear(ServerPlayer player) {
        PlayerMealState state = PlayerMealState.load(player);
        state.clear();
        state.save(player);
        applyMaxHealth(player, 0.0F);
        ModNetworking.sync(player, state);
    }

    public static FoodProfile inspect(ServerPlayer player, ItemStack stack) {
        return FoodProfileResolver.resolve(
                stack,
                player.server.getRecipeManager(),
                player.serverLevel().registryAccess()
        );
    }

    private static void suppressHunger(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        player.getFoodData().setFoodLevel(HUNGER_SENTINEL);
        player.getFoodData().setSaturation(0.0F);
        player.getFoodData().setExhaustion(0.0F);
    }

    private static void applyMaxHealth(ServerPlayer player, float healthBonus) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        if (healthBonus <= 0.0F) {
            maxHealth.removeModifier(BeyondFood.id("meal_health"));
        } else {
            maxHealth.addOrUpdateTransientModifier(new AttributeModifier(
                    BeyondFood.id("meal_health"),
                    healthBonus,
                    AttributeModifier.Operation.ADD_VALUE
            ));
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static final class CompoundData {
        private CompoundData() {
        }

        static void copyMealData(net.minecraft.world.entity.player.Player original, ServerPlayer replacement) {
            if (original.getPersistentData().contains(PlayerMealState.ROOT_KEY)) {
                replacement.getPersistentData().put(
                        PlayerMealState.ROOT_KEY,
                        original.getPersistentData().getCompound(PlayerMealState.ROOT_KEY).copy()
                );
            }
        }
    }
}
