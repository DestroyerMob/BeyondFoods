package org.destroyermob.beyondfood.food;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.destroyermob.beyondfood.network.MealView;

public final class PlayerMealState {
    public static final int MAX_MEALS = 3;
    public static final String ROOT_KEY = "beyondfood:meals";
    private final List<MealSlot> meals;
    private float recoveryAccumulator;

    private PlayerMealState(List<MealSlot> meals, float recoveryAccumulator) {
        this.meals = new ArrayList<>(meals);
        this.recoveryAccumulator = Math.max(0.0F, recoveryAccumulator);
    }

    public static PlayerMealState load(ServerPlayer player) {
        CompoundTag root = player.getPersistentData().getCompound(ROOT_KEY);
        List<MealSlot> meals = new ArrayList<>();
        ListTag list = root.getList("slots", Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size() && meals.size() < MAX_MEALS; index++) {
            try {
                MealSlot slot = MealSlot.load(list.getCompound(index));
                if (!slot.expired()) {
                    meals.add(slot);
                }
            } catch (RuntimeException ignored) {
                // Invalid state is dropped so a stale datapack or removed item cannot strand a player.
            }
        }
        return new PlayerMealState(meals, root.getFloat("recovery_accumulator"));
    }

    public void save(ServerPlayer player) {
        CompoundTag root = new CompoundTag();
        ListTag list = new ListTag();
        for (MealSlot meal : meals) {
            list.add(meal.save());
        }
        root.put("slots", list);
        root.putFloat("recovery_accumulator", recoveryAccumulator);
        player.getPersistentData().put(ROOT_KEY, root);
    }

    public Admission admissionFor(ResourceLocation itemId) {
        if (meals.stream().anyMatch(slot -> slot.itemId().equals(itemId))) {
            return Admission.ALREADY_ACTIVE;
        }
        return meals.size() >= MAX_MEALS ? Admission.SLOTS_FULL : Admission.ALLOWED;
    }

    public boolean add(FoodProfile profile) {
        if (admissionFor(profile.itemId()) != Admission.ALLOWED) {
            return false;
        }
        meals.add(MealSlot.fromProfile(profile));
        return true;
    }

    public boolean tick(ServerPlayer player) {
        boolean changed = false;
        for (int index = meals.size() - 1; index >= 0; index--) {
            MealSlot ticked = meals.get(index).tick();
            if (ticked.expired()) {
                meals.remove(index);
                changed = true;
            } else {
                meals.set(index, ticked);
            }
        }

        float recoveryPerMinute = totalRecoveryPerMinute();
        recoveryAccumulator += recoveryPerMinute / 1200.0F;
        if (player.tickCount % 20 == 0) {
            if (player.getHealth() >= player.getMaxHealth() - 0.01F) {
                recoveryAccumulator = 0.0F;
            } else if (recoveryAccumulator > 0.0F) {
                float amount = Math.min(recoveryAccumulator, 2.0F);
                player.heal(amount);
                recoveryAccumulator -= amount;
            }
        }
        return changed;
    }

    public float totalHealthBonus() {
        float total = 0.0F;
        for (MealSlot meal : meals) {
            total += meal.healthBonus();
        }
        return total;
    }

    public float totalRecoveryPerMinute() {
        float total = 0.0F;
        for (MealSlot meal : meals) {
            total += meal.regenerationPerMinute();
        }
        return total;
    }

    public List<MealSlot> meals() {
        return List.copyOf(meals);
    }

    public List<MealView> views() {
        return meals.stream().map(MealSlot::view).toList();
    }

    public void clear() {
        meals.clear();
        recoveryAccumulator = 0.0F;
    }

    public enum Admission {
        ALLOWED,
        ALREADY_ACTIVE,
        SLOTS_FULL
    }
}
