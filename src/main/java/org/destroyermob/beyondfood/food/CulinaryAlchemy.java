package org.destroyermob.beyondfood.food;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.destroyermob.beyondfood.BeyondFood;

public final class CulinaryAlchemy {
    private static final Gson GSON = new GsonBuilder().create();
    private static final int MAX_TRAIT_LEVEL = 6;
    private static volatile Rules rules = Rules.empty();

    private CulinaryAlchemy() {
    }

    public static int familyCount() {
        return rules.families.size();
    }

    public static int reactionCount() {
        return rules.reactions.size();
    }

    public static boolean isIgnored(ItemStack stack) {
        return !stack.isEmpty() && rules.ignored.stream().anyMatch(selector -> selector.matches(stack));
    }

    public static CulinaryProfile ingredients(ItemStack stack) {
        if (stack.isEmpty()) {
            return CulinaryProfile.EMPTY;
        }
        Map<ResourceLocation, Integer> traits = new LinkedHashMap<>();
        List<ResourceLocation> families = new ArrayList<>();
        for (FamilyDefinition family : rules.families.values()) {
            if (!family.matches(stack)) {
                continue;
            }
            families.add(family.id());
            family.traits().forEach((trait, level) -> traits.merge(trait, level, Integer::sum));
        }
        if (families.isEmpty()) {
            return CulinaryProfile.EMPTY;
        }
        return new CulinaryProfile(
                traits,
                families,
                List.of(),
                traitBoons(traits, Set.of()),
                null,
                1.0F,
                1.0F,
                1.0F
        );
    }

    public static CulinaryProfile synthesize(
            Map<ResourceLocation, Integer> traits,
            Set<ResourceLocation> families,
            CulinaryPreparation preparation
    ) {
        PreparationTransform transform = rules.preparationTransforms.getOrDefault(
                preparation, PreparationTransform.IDENTITY);
        Map<ResourceLocation, Integer> transformedTraits = transform.apply(traits);
        ReactionDefinition reaction = rules.reactions.values().stream()
                .filter(candidate -> candidate.matches(transformedTraits, families, preparation))
                .max(Comparator.comparingInt(ReactionDefinition::priority)
                        .thenComparingInt(ReactionDefinition::specificity)
                        .thenComparing(candidate -> candidate.id().toString()))
                .orElse(null);
        Set<ResourceLocation> neutralizedTraits = reaction == null ? Set.of() : reaction.neutralizes();
        List<MealBoon> boons = new ArrayList<>(traitBoons(transformedTraits, neutralizedTraits));
        if (reaction == null) {
            return new CulinaryProfile(transformedTraits, List.copyOf(families), List.of(), boons, null,
                    transform.healthMultiplier(), transform.recoveryMultiplier(), transform.durationMultiplier());
        }
        if (reaction.boon() != null) {
            boons.add(reaction.boon());
        }
        return new CulinaryProfile(
                transformedTraits,
                List.copyOf(families),
                List.of(reaction.id()),
                boons,
                reaction.role(),
                transform.healthMultiplier() * reaction.healthMultiplier(),
                transform.recoveryMultiplier() * reaction.recoveryMultiplier(),
                transform.durationMultiplier() * reaction.durationMultiplier()
        );
    }

    public static StatMultipliers traitMultipliers(CulinaryProfile profile) {
        Set<ResourceLocation> neutralizedTraits = neutralizedTraits(profile.reactions());
        float health = 1.0F;
        float recovery = 1.0F;
        float duration = 1.0F;
        for (Map.Entry<ResourceLocation, TraitEffect> entry : rules.traitEffects.entrySet()) {
            if (profile.traits().getOrDefault(entry.getKey(), 0) <= 0
                    || neutralizedTraits.contains(entry.getKey())) {
                continue;
            }
            health *= entry.getValue().healthMultiplier();
            recovery *= entry.getValue().recoveryMultiplier();
            duration *= entry.getValue().durationMultiplier();
        }
        return new StatMultipliers(health, recovery, duration);
    }

    private static List<MealBoon> traitBoons(
            Map<ResourceLocation, Integer> traits,
            Set<ResourceLocation> neutralizedTraits
    ) {
        List<MealBoon> boons = new ArrayList<>();
        for (Map.Entry<ResourceLocation, TraitEffect> entry : rules.traitEffects.entrySet()) {
            if (traits.getOrDefault(entry.getKey(), 0) <= 0 || neutralizedTraits.contains(entry.getKey())) {
                continue;
            }
            MealBoon boon = entry.getValue().mealEffect(entry.getKey());
            if (boon != null) {
                boons.add(boon);
            }
        }
        return List.copyOf(boons);
    }

    private static Set<ResourceLocation> neutralizedTraits(List<ResourceLocation> reactionIds) {
        Set<ResourceLocation> neutralized = new LinkedHashSet<>();
        for (ResourceLocation reactionId : reactionIds) {
            ReactionDefinition reaction = rules.reactions.get(reactionId);
            if (reaction != null) {
                neutralized.addAll(reaction.neutralizes());
            }
        }
        return Collections.unmodifiableSet(neutralized);
    }

    public record StatMultipliers(float health, float recovery, float duration) {
        public boolean isIdentity() {
            return health == 1.0F && recovery == 1.0F && duration == 1.0F;
        }
    }

    static ResourceLocation parseId(String value) {
        return value.indexOf(':') >= 0 ? ResourceLocation.parse(value) : BeyondFood.id(value);
    }

    private record Rules(
            Map<ResourceLocation, FamilyDefinition> families,
            Map<ResourceLocation, ReactionDefinition> reactions,
            Map<CulinaryPreparation, PreparationTransform> preparationTransforms,
            Map<ResourceLocation, TraitEffect> traitEffects,
            List<IngredientSelector> ignored
    ) {
        static Rules empty() {
            return new Rules(Map.of(), Map.of(), Map.of(), Map.of(), List.of());
        }
    }

    private record PreparationTransform(
            Map<ResourceLocation, Integer> additions,
            Map<ResourceLocation, Integer> reductions,
            float healthMultiplier,
            float recoveryMultiplier,
            float durationMultiplier
    ) {
        static final PreparationTransform IDENTITY = new PreparationTransform(
                Map.of(), Map.of(), 1.0F, 1.0F, 1.0F);

        Map<ResourceLocation, Integer> apply(Map<ResourceLocation, Integer> original) {
            Map<ResourceLocation, Integer> transformed = new LinkedHashMap<>(original);
            additions.forEach((trait, level) -> transformed.merge(
                    trait, level, (existing, incoming) -> Math.min(MAX_TRAIT_LEVEL, existing + incoming)));
            reductions.forEach((trait, level) -> transformed.computeIfPresent(
                    trait, (unused, existing) -> Math.max(0, existing - level)));
            transformed.values().removeIf(level -> level <= 0);
            return Collections.unmodifiableMap(transformed);
        }

        static PreparationTransform fromJson(JsonObject json) {
            return new PreparationTransform(
                    readLevels(GsonHelper.getAsJsonObject(json, "add", new JsonObject()), "trait addition"),
                    readLevels(GsonHelper.getAsJsonObject(json, "subtract", new JsonObject()), "trait reduction"),
                    Math.max(0.0F, GsonHelper.getAsFloat(json, "health_multiplier", 1.0F)),
                    Math.max(0.0F, GsonHelper.getAsFloat(json, "recovery_multiplier", 1.0F)),
                    Math.max(0.0F, GsonHelper.getAsFloat(json, "duration_multiplier", 1.0F))
            );
        }
    }

    private record TraitEffect(
            float healthMultiplier,
            float recoveryMultiplier,
            float durationMultiplier,
            ResourceLocation effectId,
            int amplifier
    ) {
        MealBoon mealEffect(ResourceLocation traitId) {
            return effectId == null ? null : new MealBoon(traitId, effectId, amplifier, false);
        }

        static TraitEffect fromJson(JsonObject json) {
            return new TraitEffect(
                    Math.max(0.0F, GsonHelper.getAsFloat(json, "health_multiplier", 1.0F)),
                    Math.max(0.0F, GsonHelper.getAsFloat(json, "recovery_multiplier", 1.0F)),
                    Math.max(0.0F, GsonHelper.getAsFloat(json, "duration_multiplier", 1.0F)),
                    json.has("effect") ? ResourceLocation.parse(GsonHelper.getAsString(json, "effect")) : null,
                    Math.max(0, GsonHelper.getAsInt(json, "amplifier", 0))
            );
        }
    }

    private record FamilyDefinition(
            ResourceLocation id,
            List<IngredientSelector> selectors,
            Map<ResourceLocation, Integer> traits
    ) {
        boolean matches(ItemStack stack) {
            return selectors.stream().anyMatch(selector -> selector.matches(stack));
        }

        static FamilyDefinition fromJson(ResourceLocation id, JsonObject json) {
            List<IngredientSelector> selectors = new ArrayList<>();
            JsonArray selectorJson = GsonHelper.getAsJsonArray(json, "selectors");
            for (JsonElement element : selectorJson) {
                selectors.add(IngredientSelector.parse(GsonHelper.convertToString(element, "ingredient selector")));
            }
            if (selectors.isEmpty()) {
                throw new IllegalArgumentException("Ingredient family " + id + " has no selectors");
            }
            return new FamilyDefinition(id, List.copyOf(selectors), readLevels(
                    GsonHelper.getAsJsonObject(json, "traits"), "trait"));
        }
    }

    private record IngredientSelector(ResourceLocation itemId, TagKey<Item> tag) {
        static IngredientSelector parse(String selector) {
            if (selector.startsWith("#")) {
                return new IngredientSelector(null,
                        TagKey.create(Registries.ITEM, ResourceLocation.parse(selector.substring(1))));
            }
            return new IngredientSelector(ResourceLocation.parse(selector), null);
        }

        boolean matches(ItemStack stack) {
            return tag == null
                    ? BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(itemId)
                    : stack.is(tag);
        }
    }

    private record ReactionDefinition(
            ResourceLocation id,
            Map<ResourceLocation, Integer> requirements,
            Set<CulinaryPreparation> preparations,
            MealBoon boon,
            FoodRole role,
            int priority,
            int minFamilies,
            Set<ResourceLocation> neutralizes,
            float healthMultiplier,
            float recoveryMultiplier,
            float durationMultiplier
    ) {
        boolean matches(
                Map<ResourceLocation, Integer> traits,
                Set<ResourceLocation> families,
                CulinaryPreparation preparation
        ) {
            if (families.size() < minFamilies) {
                return false;
            }
            if (!preparations.isEmpty() && !preparations.contains(preparation)) {
                return false;
            }
            return requirements.entrySet().stream()
                    .allMatch(entry -> traits.getOrDefault(entry.getKey(), 0) >= entry.getValue());
        }

        int specificity() {
            return requirements.values().stream().mapToInt(Integer::intValue).sum();
        }

        static ReactionDefinition fromJson(ResourceLocation id, JsonObject json) {
            Map<ResourceLocation, Integer> requirements = readLevels(
                    GsonHelper.getAsJsonObject(json, "requires"), "reaction requirement");
            if (requirements.isEmpty()) {
                throw new IllegalArgumentException("Culinary reaction " + id + " has no requirements");
            }
            Set<CulinaryPreparation> preparations = EnumSet.noneOf(CulinaryPreparation.class);
            JsonArray preparationJson = GsonHelper.getAsJsonArray(json, "preparations", new JsonArray());
            for (JsonElement element : preparationJson) {
                preparations.add(CulinaryPreparation.parse(
                        GsonHelper.convertToString(element, "culinary preparation")));
            }
            MealBoon boon = null;
            if (json.has("boon")) {
                JsonObject boonJson = GsonHelper.getAsJsonObject(json, "boon");
                boon = new MealBoon(
                        id,
                        ResourceLocation.parse(GsonHelper.getAsString(boonJson, "effect")),
                        GsonHelper.getAsInt(boonJson, "amplifier", 0)
                );
            }
            FoodRole role = json.has("role") ? FoodRole.parse(GsonHelper.getAsString(json, "role")) : null;
            Set<ResourceLocation> neutralizes = new LinkedHashSet<>();
            JsonArray neutralizesJson = GsonHelper.getAsJsonArray(json, "neutralizes", new JsonArray());
            for (JsonElement element : neutralizesJson) {
                neutralizes.add(parseId(GsonHelper.convertToString(element, "neutralized trait")));
            }
            return new ReactionDefinition(
                    id,
                    requirements,
                    Collections.unmodifiableSet(new LinkedHashSet<>(preparations)),
                    boon,
                    role,
                    GsonHelper.getAsInt(json, "priority", 0),
                    Math.max(1, GsonHelper.getAsInt(json, "min_families", 2)),
                    Collections.unmodifiableSet(neutralizes),
                    GsonHelper.getAsFloat(json, "health_multiplier", 1.0F),
                    GsonHelper.getAsFloat(json, "recovery_multiplier", 1.0F),
                    GsonHelper.getAsFloat(json, "duration_multiplier", 1.0F)
            );
        }
    }

    private static Map<ResourceLocation, Integer> readLevels(JsonObject json, String description) {
        Map<ResourceLocation, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            int level = GsonHelper.convertToInt(entry.getValue(), description);
            if (level <= 0) {
                throw new IllegalArgumentException(description + " levels must be positive");
            }
            result.put(parseId(entry.getKey()), level);
        }
        return Collections.unmodifiableMap(result);
    }

    public static final class ReloadListener extends SimpleJsonResourceReloadListener {
        public ReloadListener() {
            super(GSON, "beyondfood/culinary_alchemy");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, FamilyDefinition> families = new LinkedHashMap<>();
            Map<ResourceLocation, ReactionDefinition> reactions = new LinkedHashMap<>();
            Map<CulinaryPreparation, PreparationTransform> preparationTransforms = new LinkedHashMap<>();
            Map<ResourceLocation, TraitEffect> traitEffects = new LinkedHashMap<>();
            Set<IngredientSelector> ignored = new LinkedHashSet<>();
            for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
                try {
                    JsonObject root = GsonHelper.convertToJsonObject(entry.getValue(), "culinary alchemy file");
                    JsonObject familyJson = GsonHelper.getAsJsonObject(root, "families", new JsonObject());
                    for (Map.Entry<String, JsonElement> family : familyJson.entrySet()) {
                        ResourceLocation id = parseId(family.getKey());
                        families.put(id, FamilyDefinition.fromJson(id,
                                GsonHelper.convertToJsonObject(family.getValue(), "ingredient family")));
                    }
                    JsonObject reactionJson = GsonHelper.getAsJsonObject(root, "reactions", new JsonObject());
                    for (Map.Entry<String, JsonElement> reaction : reactionJson.entrySet()) {
                        ResourceLocation id = parseId(reaction.getKey());
                        reactions.put(id, ReactionDefinition.fromJson(id,
                                GsonHelper.convertToJsonObject(reaction.getValue(), "culinary reaction")));
                    }
                    JsonObject transformJson = GsonHelper.getAsJsonObject(
                            root, "preparation_transforms", new JsonObject());
                    for (Map.Entry<String, JsonElement> transform : transformJson.entrySet()) {
                        preparationTransforms.put(
                                CulinaryPreparation.parse(transform.getKey()),
                                PreparationTransform.fromJson(GsonHelper.convertToJsonObject(
                                        transform.getValue(), "preparation transform"))
                        );
                    }
                    JsonObject traitEffectJson = GsonHelper.getAsJsonObject(
                            root, "trait_effects", new JsonObject());
                    for (Map.Entry<String, JsonElement> traitEffect : traitEffectJson.entrySet()) {
                        traitEffects.put(
                                parseId(traitEffect.getKey()),
                                TraitEffect.fromJson(GsonHelper.convertToJsonObject(
                                        traitEffect.getValue(), "trait effect"))
                        );
                    }
                    JsonArray ignoredJson = GsonHelper.getAsJsonArray(root, "ignored", new JsonArray());
                    for (JsonElement ignoredSelector : ignoredJson) {
                        ignored.add(IngredientSelector.parse(
                                GsonHelper.convertToString(ignoredSelector, "ignored culinary selector")));
                    }
                } catch (RuntimeException exception) {
                    BeyondFood.LOGGER.warn("Skipping invalid culinary alchemy file {}", entry.getKey(), exception);
                }
            }
            rules = new Rules(
                    Collections.unmodifiableMap(new LinkedHashMap<>(families)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(reactions)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(preparationTransforms)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(traitEffects)),
                    List.copyOf(ignored)
            );
            FoodProfileResolver.clearCaches();
            BeyondFood.LOGGER.info(
                    "Loaded {} ingredient families, {} culinary reactions, {} preparation transforms, {} trait effects, and {} ignored catalyst selectors from {} file(s)",
                    families.size(), reactions.size(), preparationTransforms.size(), traitEffects.size(),
                    ignored.size(), resources.size());
        }
    }
}
