package org.destroyermob.beyondfood.food;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class FoodSystem {
    private static final int HUNGER_SENTINEL = 17;
    private static final int TAINTED_HUNGER_SENTINEL = 6;
    private static final ResourceLocation TAINTED_EFFECT_ID = BeyondFood.id("tainted");
    private static final Map<UUID, PlayerMealState> STATES = new ConcurrentHashMap<>();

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

        PlayerMealState state = stateFor(player);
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
                player.serverLevel().registryAccess(),
                player
        );
        if (profile.isEmpty()) {
            return;
        }

        PlayerMealState state = stateFor(player);
        PlayerMealState.Addition addition = state.addMeal(profile);
        if (!addition.added()) {
            return;
        }
        state.save(player);
        applyMaxHealth(player, state.totalHealthBonus());
        state.refreshBoons(player);
        for (ProfileEffect effect : profile.effects()) {
            effect.apply(player);
        }
        suppressHunger(player, state);
        ModNetworking.sync(player, state);
        if (addition.varietyBonus()) {
            player.displayClientMessage(Component.translatable(
                    "message.beyondfood.variety_bonus",
                    Math.round((PlayerMealState.VARIETY_BONUS_MULTIPLIER - 1.0F) * 100.0F)
            ).withStyle(net.minecraft.ChatFormatting.GREEN), true);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PlayerMealState state = stateFor(player);
        boolean changed = state.tick(player);
        suppressHunger(player, state);
        if (changed) {
            applyMaxHealth(player, state.totalHealthBonus());
        }
        if (changed || player.tickCount % 20 == 0) {
            state.save(player);
        }
        if (changed || player.tickCount % 200 == 0) {
            ModNetworking.sync(player, state);
        }
    }

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PlayerMealState state = stateFor(player);
        suppressHunger(player, state);
        applyMaxHealth(player, state.totalHealthBonus());
        state.refreshBoons(player);
        ModNetworking.sync(player, state);
    }

    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.isWasDeath()) {
            PlayerMealState previous = PlayerMealState.load(
                    event.getOriginal().getPersistentData().getCompound(PlayerMealState.ROOT_KEY)
            );
            previous.clear();
            previous.save(player);
            STATES.remove(player.getUUID());
            PlayerMealState state = stateFor(player);
            suppressHunger(player, state);
            applyMaxHealth(player, 0.0F);
            ModNetworking.sync(player, state);
        } else {
            CompoundData.copyMealData(event.getOriginal(), player);
            STATES.remove(player.getUUID());
            PlayerMealState state = stateFor(player);
            suppressHunger(player, state);
            applyMaxHealth(player, state.totalHealthBonus());
            ModNetworking.sync(player, state);
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerMealState state = STATES.remove(player.getUUID());
            if (state != null) {
                state.save(player);
            }
        }
    }

    public static void clear(ServerPlayer player) {
        PlayerMealState state = stateFor(player);
        state.clear();
        state.save(player);
        suppressHunger(player, state);
        applyMaxHealth(player, 0.0F);
        ModNetworking.sync(player, state);
    }

    public static boolean discard(ServerPlayer player, int slotIndex) {
        PlayerMealState state = stateFor(player);
        if (!state.discard(slotIndex)) {
            return false;
        }
        state.save(player);
        suppressHunger(player, state);
        applyMaxHealth(player, state.totalHealthBonus());
        ModNetworking.sync(player, state);
        player.displayClientMessage(Component.translatable("message.beyondfood.meal_discarded"), true);
        return true;
    }

    public static FoodProfile inspect(ServerPlayer player, ItemStack stack) {
        return FoodProfileResolver.resolve(
                stack,
                player.server.getRecipeManager(),
                player.serverLevel().registryAccess(),
                player
        );
    }

    public static boolean varietyBonusAvailable(ServerPlayer player, ResourceLocation itemId) {
        return stateFor(player).willReceiveVarietyBonus(itemId);
    }

    public static PlayerMealState stateFor(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), unused -> PlayerMealState.load(player));
    }

    private static void suppressHunger(ServerPlayer player, PlayerMealState state) {
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        player.getFoodData().setFoodLevel(targetHungerLevel(state));
        player.getFoodData().setSaturation(0.0F);
        player.getFoodData().setExhaustion(0.0F);
    }

    static int targetHungerLevel(PlayerMealState state) {
        return state.hasMealEffect(TAINTED_EFFECT_ID) ? TAINTED_HUNGER_SENTINEL : HUNGER_SENTINEL;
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
