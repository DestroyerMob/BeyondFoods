package org.destroyermob.beyondfood.food;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import org.destroyermob.beyondfood.BeyondFood;

public final class FoodProfileResolver {
    private static final Gson GSON = new GsonBuilder().create();
    private static final int MAX_RECIPE_DEPTH = 6;
    private static final int MAX_INGREDIENT_OPTIONS = 128;
    private static final Map<RecipeManager, ResolverCache> CACHES = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile ProfileRules rules = ProfileRules.empty();

    private FoodProfileResolver() {
    }

    public static FoodProfile resolve(ItemStack stack, RecipeManager recipeManager, HolderLookup.Provider registries) {
        if (stack.isEmpty()) {
            return empty(BeyondFood.id("empty"));
        }
        ResolverCache cache = CACHES.computeIfAbsent(recipeManager, manager -> buildCache(manager, registries));
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return resolve(stack, itemId, cache, registries, new LinkedHashSet<>(), 0);
    }

    public static FoodProfile fallback(ItemStack stack) {
        if (stack.isEmpty()) {
            return empty(BeyondFood.id("empty"));
        }
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return applyOverrides(stack, baseProfile(stack, itemId));
    }

    private static FoodProfile resolve(
            ItemStack stack,
            ResourceLocation itemId,
            ResolverCache cache,
            HolderLookup.Provider registries,
            Set<ResourceLocation> path,
            int depth
    ) {
        FoodProfile cached = depth == 0 ? null : cache.resolved.get(itemId);
        if (cached != null) {
            return cached;
        }
        FoodProfile base = baseProfile(stack, itemId);
        if (depth >= MAX_RECIPE_DEPTH || !path.add(itemId)) {
            return applyOverrides(stack, base);
        }

        FoodProfile best = base;
        for (RecipeHolder<?> holder : cache.recipesByOutput.getOrDefault(itemId, List.of())) {
            try {
                FoodProfile candidate = deriveFromRecipe(holder.value(), itemId, cache, registries, path, depth + 1);
                if (candidate.score() > best.score()) {
                    best = candidate;
                }
            } catch (RuntimeException exception) {
                BeyondFood.LOGGER.debug("Could not derive a food profile from recipe {}", holder.id(), exception);
            }
        }
        path.remove(itemId);

        FoodProfile resolved = applyOverrides(stack, best);
        if (depth > 0) {
            cache.resolved.put(itemId, resolved);
        }
        return resolved;
    }

    private static FoodProfile deriveFromRecipe(
            Recipe<?> recipe,
            ResourceLocation outputId,
            ResolverCache cache,
            HolderLookup.Provider registries,
            Set<ResourceLocation> path,
            int depth
    ) {
        float health = 0.0F;
        float recovery = 0.0F;
        float durationTotal = 0.0F;
        int contributingIngredients = 0;
        List<ProfileEffect> effects = new ArrayList<>();

        for (Ingredient ingredient : recipe.getIngredients()) {
            FoodProfile strongest = null;
            ItemStack[] options = ingredient.getItems();
            for (int optionIndex = 0; optionIndex < Math.min(options.length, MAX_INGREDIENT_OPTIONS); optionIndex++) {
                ItemStack option = options[optionIndex];
                ResourceLocation optionId = BuiltInRegistries.ITEM.getKey(option.getItem());
                FoodProfile profile = resolve(option, optionId, cache, registries, path, depth);
                if (!profile.isEmpty() && (strongest == null || profile.score() > strongest.score())) {
                    strongest = profile;
                }
            }
            if (strongest == null) {
                continue;
            }
            health += strongest.healthBonus();
            recovery += strongest.regenerationPerMinute();
            durationTotal += strongest.durationTicks();
            contributingIngredients++;
            for (ProfileEffect effect : strongest.effects()) {
                if (effects.stream().noneMatch(existing -> existing.effectId().equals(effect.effectId()))) {
                    effects.add(effect);
                }
            }
        }

        if (contributingIngredients == 0) {
            return empty(outputId);
        }

        ItemStack result = recipe.getResultItem(registries);
        int outputCount = Math.max(1, result.getCount());
        PreparationProfile preparation = preparationFor(recipe);
        float ingredientDiminishingReturn = 1.0F / (1.0F + Math.max(0, contributingIngredients - 2) * 0.18F);
        health = health * preparation.healthMultiplier() * ingredientDiminishingReturn / outputCount;
        recovery = recovery * preparation.recoveryMultiplier() * ingredientDiminishingReturn / outputCount;
        int duration = Math.round((durationTotal / contributingIngredients) * preparation.durationMultiplier());
        return new FoodProfile(
                outputId,
                Mth.clamp(health, 0.0F, 14.0F),
                Mth.clamp(recovery, 0.0F, 18.0F),
                Mth.clamp(duration, 1200, 36000),
                effects
        );
    }

    private static FoodProfile baseProfile(ItemStack stack, ResourceLocation itemId) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food == null) {
            return empty(itemId);
        }
        float nutrition = food.nutrition();
        float saturation = food.saturation();
        float health = Mth.clamp(1.0F + nutrition * 0.75F + saturation * 0.12F, 1.0F, 10.0F);
        float recovery = Mth.clamp(0.8F + nutrition * 0.20F + saturation * 0.35F, 1.0F, 10.0F);
        int duration = Mth.clamp(Math.round(6000.0F + nutrition * 600.0F + saturation * 120.0F), 6000, 24000);
        return new FoodProfile(itemId, health, recovery, duration, List.of());
    }

    private static FoodProfile applyOverrides(ItemStack stack, FoodProfile original) {
        FoodProfile current = original;
        for (Map.Entry<TagKey<net.minecraft.world.item.Item>, ProfileOverride> entry : rules.tags.entrySet()) {
            if (stack.is(entry.getKey())) {
                current = entry.getValue().apply(current);
            }
        }
        ProfileOverride exact = rules.exact.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        return exact == null ? current : exact.apply(current);
    }

    private static PreparationProfile preparationFor(Recipe<?> recipe) {
        ResourceLocation typeId = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        PreparationProfile configured = rules.preparations.get(typeId);
        if (configured != null) {
            return configured;
        }
        if (recipe.getType() == RecipeType.SMELTING
                || recipe.getType() == RecipeType.SMOKING
                || recipe.getType() == RecipeType.CAMPFIRE_COOKING) {
            return PreparationProfile.COOKED;
        }
        String path = typeId.getPath();
        if (path.contains("cooking") || path.contains("stew") || path.contains("pot") || path.contains("roast")) {
            return PreparationProfile.SLOW_COOKED;
        }
        if (path.contains("baking") || path.contains("frying") || path.contains("grilling")) {
            return PreparationProfile.COOKED;
        }
        return PreparationProfile.CRAFTED;
    }

    private static ResolverCache buildCache(RecipeManager manager, HolderLookup.Provider registries) {
        Map<ResourceLocation, List<RecipeHolder<?>>> recipesByOutput = new LinkedHashMap<>();
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            try {
                ItemStack result = holder.value().getResultItem(registries);
                if (!result.isEmpty()) {
                    ResourceLocation outputId = BuiltInRegistries.ITEM.getKey(result.getItem());
                    recipesByOutput.computeIfAbsent(outputId, unused -> new ArrayList<>()).add(holder);
                }
            } catch (RuntimeException exception) {
                BeyondFood.LOGGER.debug("Could not inspect recipe {} for food composition", holder.id(), exception);
            }
        }
        Map<ResourceLocation, List<RecipeHolder<?>>> immutableIndex = new LinkedHashMap<>();
        recipesByOutput.forEach((id, holders) -> immutableIndex.put(id, List.copyOf(holders)));
        return new ResolverCache(Collections.unmodifiableMap(immutableIndex), new LinkedHashMap<>());
    }

    private static FoodProfile empty(ResourceLocation id) {
        return new FoodProfile(id, 0.0F, 0.0F, 0, List.of());
    }

    private static void clearCaches() {
        CACHES.clear();
    }

    private record ResolverCache(
            Map<ResourceLocation, List<RecipeHolder<?>>> recipesByOutput,
            Map<ResourceLocation, FoodProfile> resolved
    ) {
    }

    private record ProfileRules(
            Map<ResourceLocation, ProfileOverride> exact,
            Map<TagKey<net.minecraft.world.item.Item>, ProfileOverride> tags,
            Map<ResourceLocation, PreparationProfile> preparations
    ) {
        static ProfileRules empty() {
            return new ProfileRules(Map.of(), Map.of(), Map.of());
        }
    }

    private record ProfileOverride(
            Float healthBonus,
            Float recoveryPerMinute,
            Integer durationTicks,
            List<ProfileEffect> effects
    ) {
        FoodProfile apply(FoodProfile original) {
            return new FoodProfile(
                    original.itemId(),
                    healthBonus == null ? original.healthBonus() : healthBonus,
                    recoveryPerMinute == null ? original.regenerationPerMinute() : recoveryPerMinute,
                    durationTicks == null ? original.durationTicks() : durationTicks,
                    effects.isEmpty() ? original.effects() : effects
            );
        }

        static ProfileOverride fromJson(JsonObject json) {
            Float health = json.has("health_bonus") ? GsonHelper.getAsFloat(json, "health_bonus") : null;
            Float recovery = json.has("regeneration_per_minute")
                    ? GsonHelper.getAsFloat(json, "regeneration_per_minute") : null;
            Integer duration = json.has("duration_ticks") ? GsonHelper.getAsInt(json, "duration_ticks") : null;
            List<ProfileEffect> effects = new ArrayList<>();
            JsonArray effectArray = GsonHelper.getAsJsonArray(json, "effects", new JsonArray());
            for (JsonElement element : effectArray) {
                JsonObject effect = GsonHelper.convertToJsonObject(element, "food effect");
                effects.add(new ProfileEffect(
                        ResourceLocation.parse(GsonHelper.getAsString(effect, "effect")),
                        GsonHelper.getAsInt(effect, "duration_ticks"),
                        GsonHelper.getAsInt(effect, "amplifier", 0),
                        GsonHelper.getAsFloat(effect, "chance", 1.0F)
                ));
            }
            return new ProfileOverride(health, recovery, duration, effects);
        }
    }

    public static final class ReloadListener extends SimpleJsonResourceReloadListener {
        public ReloadListener() {
            super(GSON, "beyondfood/food_profiles");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, ProfileOverride> exact = new LinkedHashMap<>();
            Map<TagKey<net.minecraft.world.item.Item>, ProfileOverride> tags = new LinkedHashMap<>();
            Map<ResourceLocation, PreparationProfile> preparations = new LinkedHashMap<>();

            for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
                try {
                    JsonObject root = GsonHelper.convertToJsonObject(entry.getValue(), "food profile file");
                    JsonObject values = GsonHelper.getAsJsonObject(root, "values", new JsonObject());
                    for (Map.Entry<String, JsonElement> value : values.entrySet()) {
                        String selector = value.getKey();
                        ProfileOverride profile = ProfileOverride.fromJson(
                                GsonHelper.convertToJsonObject(value.getValue(), "food profile"));
                        if (selector.startsWith("#")) {
                            tags.put(TagKey.create(Registries.ITEM, ResourceLocation.parse(selector.substring(1))), profile);
                        } else {
                            exact.put(ResourceLocation.parse(selector), profile);
                        }
                    }

                    JsonObject preparationJson = GsonHelper.getAsJsonObject(root, "preparations", new JsonObject());
                    for (Map.Entry<String, JsonElement> preparation : preparationJson.entrySet()) {
                        JsonObject value = GsonHelper.convertToJsonObject(preparation.getValue(), "preparation profile");
                        preparations.put(ResourceLocation.parse(preparation.getKey()), new PreparationProfile(
                                GsonHelper.getAsFloat(value, "health_multiplier", 1.0F),
                                GsonHelper.getAsFloat(value, "recovery_multiplier", 1.0F),
                                GsonHelper.getAsFloat(value, "duration_multiplier", 1.0F)
                        ));
                    }
                } catch (RuntimeException exception) {
                    BeyondFood.LOGGER.warn("Skipping invalid food profile file {}", entry.getKey(), exception);
                }
            }

            rules = new ProfileRules(
                    Collections.unmodifiableMap(new LinkedHashMap<>(exact)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(tags)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(preparations))
            );
            clearCaches();
            BeyondFood.LOGGER.info(
                    "Loaded {} exact, {} tagged, and {} preparation Beyond Food profile(s) from {} file(s)",
                    exact.size(), tags.size(), preparations.size(), resources.size());
        }
    }
}
