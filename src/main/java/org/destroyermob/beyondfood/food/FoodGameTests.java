package org.destroyermob.beyondfood.food;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.destroyermob.beyondfood.BeyondFood;

@GameTestHolder(BeyondFood.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FoodGameTests {
    private FoodGameTests() {
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void fallbackRecipeAndPersistenceProfilesAreValid(GameTestHelper helper) {
        FoodProfile apple = FoodProfileResolver.fallback(new ItemStack(Items.APPLE));
        helper.assertTrue(!apple.isEmpty(), "Apple did not receive an automatic food profile");
        helper.assertTrue(apple.healthBonus() > 0.0F, "Apple did not grant temporary health");
        helper.assertTrue(apple.regenerationPerMinute() > 0.0F, "Apple did not grant recovery");
        helper.assertTrue(apple.durationTicks() >= 6000, "Apple duration was below the fallback floor");
        helper.assertTrue(apple.role() != null, "Apple did not receive a food role");
        helper.assertTrue(apple.source() == ProfileSource.FALLBACK, "Apple fallback provenance was not recorded");

        FoodProfile cookedBeef = FoodProfileResolver.resolve(
                new ItemStack(Items.COOKED_BEEF),
                helper.getLevel().getRecipeManager(),
                helper.getLevel().registryAccess()
        );
        helper.assertTrue(!cookedBeef.isEmpty(), "Cooked beef did not resolve through its food component/recipe");

        MealSlot initial = MealSlot.fromProfile(cookedBeef);
        MealSlot restored = MealSlot.load(initial.save());
        helper.assertTrue(initial.equals(restored), "Meal slot NBT did not round-trip");
        helper.assertTrue(restored.tick().remainingTicks() == restored.remainingTicks() - 1,
                "Meal slot timer did not advance exactly one tick");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void conservativeIngredientSelectionUsesMedian(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.withDefaultNamespace("apple");
        FoodProfile weak = new FoodProfile(id, 2.0F, 1.0F, 6000, List.of());
        FoodProfile middle = new FoodProfile(id, 4.0F, 3.0F, 9000, List.of());
        FoodProfile strong = new FoodProfile(id, 10.0F, 8.0F, 18000, List.of());
        FoodProfile representative = FoodProfileResolver.representativeIngredient(List.of(strong, weak, middle));
        helper.assertTrue(representative == middle,
                "Broad ingredient tags did not choose their median-valued representative");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void slotAdmissionDiscardAndDiminishingReturnsWork(GameTestHelper helper) {
        PlayerMealState state = PlayerMealState.empty();
        FoodProfile first = new FoodProfile(ResourceLocation.withDefaultNamespace("apple"),
                10.0F, 8.0F, 12000, List.of());
        FoodProfile second = new FoodProfile(ResourceLocation.withDefaultNamespace("bread"),
                8.0F, 6.0F, 12000, List.of());
        FoodProfile third = new FoodProfile(ResourceLocation.withDefaultNamespace("carrot"),
                6.0F, 4.0F, 12000, List.of());
        helper.assertTrue(state.add(first) && state.add(second) && state.add(third),
                "Three distinct meals were not admitted");
        helper.assertTrue(state.admissionFor(ResourceLocation.withDefaultNamespace("apple"))
                        == PlayerMealState.Admission.ALREADY_ACTIVE,
                "Duplicate meals were not rejected");
        helper.assertTrue(state.totalHealthBonus() < 24.0F,
                "Stacking did not apply diminishing returns");
        helper.assertTrue(state.discard(1) && state.meals().size() == 2,
                "Explicit slot discard did not remove exactly one meal");
        helper.assertTrue(!state.discard(3), "Out-of-range slot discard was accepted");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void variedMealsReceiveABoundedPersistentBonus(GameTestHelper helper) {
        ResourceLocation appleId = ResourceLocation.withDefaultNamespace("apple");
        FoodProfile apple = new FoodProfile(appleId, 10.0F, 8.0F, 12000, List.of());
        PlayerMealState state = PlayerMealState.empty();

        PlayerMealState.Addition first = state.addMeal(apple);
        MealSlot boostedApple = state.meals().getFirst();
        helper.assertTrue(first.added() && first.varietyBonus(),
                "A food absent from recent meal history did not receive the variety bonus");
        helper.assertTrue(Math.abs(boostedApple.healthBonus() - 11.0F) < 0.001F
                        && Math.abs(boostedApple.regenerationPerMinute() - 8.8F) < 0.001F
                        && boostedApple.totalTicks() == 13200,
                "The variety bonus did not increase all three core meal stats by ten percent");

        state.clear();
        PlayerMealState.Addition repeated = state.addMeal(apple);
        MealSlot normalApple = state.meals().getFirst();
        helper.assertTrue(repeated.added() && !repeated.varietyBonus()
                        && Math.abs(normalApple.healthBonus() - 10.0F) < 0.001F
                        && normalApple.totalTicks() == 12000,
                "A recently eaten food incorrectly received the variety bonus");

        for (ResourceLocation id : List.of(
                ResourceLocation.withDefaultNamespace("bread"),
                ResourceLocation.withDefaultNamespace("carrot"),
                ResourceLocation.withDefaultNamespace("potato"),
                ResourceLocation.withDefaultNamespace("cooked_beef"),
                ResourceLocation.withDefaultNamespace("melon_slice"),
                ResourceLocation.withDefaultNamespace("beetroot"),
                ResourceLocation.withDefaultNamespace("pumpkin_pie"),
                ResourceLocation.withDefaultNamespace("baked_potato"),
                ResourceLocation.withDefaultNamespace("cooked_chicken")
        )) {
            state.clear();
            helper.assertTrue(state.add(new FoodProfile(id, 2.0F, 1.0F, 6000, List.of())),
                    "A rotation meal could not be added");
        }

        PlayerMealState restored = PlayerMealState.load(state.save());
        helper.assertTrue(restored.recentFoods().equals(state.recentFoods())
                        && restored.willReceiveVarietyBonus(appleId),
                "Recent meal history did not round-trip or expire after nine other meals");
        restored.clear();
        helper.assertTrue(restored.addMeal(apple).varietyBonus(),
                "A food did not regain its variety bonus after leaving recent meal history");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void roleAndProvenancePersistInMealState(GameTestHelper helper) {
        ResourceLocation reactionId = BeyondFood.id("moonlit_focus");
        MealBoon boon = new MealBoon(reactionId,
                ResourceLocation.withDefaultNamespace("night_vision"), 0);
        CulinaryProfile culinary = new CulinaryProfile(
                Map.of(BeyondFood.id("keen"), 2, BeyondFood.id("umbral"), 2),
                List.of(BeyondFood.id("carrot"), BeyondFood.id("mushroom")),
                List.of(reactionId),
                List.of(boon),
                FoodRole.UTILITY,
                1.0F,
                1.0F,
                1.0F
        );
        FoodProfile profile = new FoodProfile(
                ResourceLocation.withDefaultNamespace("cooked_beef"),
                8.0F,
                3.0F,
                10000,
                List.of(),
                FoodRole.HEARTY,
                ProfileSource.RECIPE,
                ResourceLocation.withDefaultNamespace("cooked_beef_from_smelting"),
                culinary
        );
        MealSlot initial = MealSlot.fromProfile(profile);
        MealSlot restored = MealSlot.load(initial.save());
        helper.assertTrue(restored.role() == FoodRole.HEARTY, "Meal role did not survive NBT round-trip");
        helper.assertTrue(restored.reactions().equals(List.of(reactionId)),
                "Culinary reaction did not survive NBT round-trip");
        helper.assertTrue(restored.boons().equals(List.of(boon)),
                "Meal-bound boon did not survive NBT round-trip");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void sharedFamilySelectorsContributeOnlyOnce(GameTestHelper helper) {
        CulinaryProfile carrot = CulinaryAlchemy.ingredients(new ItemStack(Items.CARROT));
        helper.assertTrue(carrot.families().equals(List.of(BeyondFood.id("carrot"))),
                "Carrot did not resolve to exactly one shared ingredient family");
        helper.assertTrue(carrot.traits().getOrDefault(BeyondFood.id("keen"), 0) == 2,
                "Overlapping exact and common-tag selectors duplicated carrot traits");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void culinaryReactionSelectionIsDeterministic(GameTestHelper helper) {
        CulinaryProfile synthesis = CulinaryAlchemy.synthesize(
                Map.of(BeyondFood.id("keen"), 2, BeyondFood.id("umbral"), 2,
                        BeyondFood.id("sweet"), 4, BeyondFood.id("soothing"), 4),
                Set.of(BeyondFood.id("carrot"), BeyondFood.id("mushroom"), BeyondFood.id("honey")),
                CulinaryPreparation.CRAFTED
        );
        helper.assertTrue(synthesis.reactions().equals(List.of(BeyondFood.id("moonlit_focus"))),
                "Highest-priority matching culinary reaction was not selected");
        helper.assertTrue(synthesis.boons().size() == 1
                        && synthesis.boons().getFirst().effectId().equals(
                                ResourceLocation.withDefaultNamespace("night_vision")),
                "Selected culinary reaction did not produce its meal-bound boon");
        CulinaryProfile singleFamily = CulinaryAlchemy.synthesize(
                Map.of(BeyondFood.id("keen"), 2, BeyondFood.id("umbral"), 2),
                Set.of(BeyondFood.id("chorus_fruit")),
                CulinaryPreparation.CRAFTED
        );
        helper.assertTrue(singleFamily.reactions().isEmpty(),
                "A single ingredient family incorrectly created a combination reaction");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void preparationTransformsAndTaintedFoodsBehaveIntentionally(GameTestHelper helper) {
        CulinaryProfile juicedApple = CulinaryAlchemy.synthesize(
                Map.of(BeyondFood.id("fresh"), 2, BeyondFood.id("sweet"), 1,
                        BeyondFood.id("sustaining"), 2),
                Set.of(BeyondFood.id("apple")),
                CulinaryPreparation.JUICED
        );
        helper.assertTrue(juicedApple.families().equals(List.of(BeyondFood.id("apple"))),
                "Juicing replaced the source ingredient family");
        helper.assertTrue(juicedApple.traits().getOrDefault(BeyondFood.id("fresh"), 0) == 3,
                "Juicing did not strengthen the fresh trait");
        helper.assertTrue(juicedApple.traits().getOrDefault(BeyondFood.id("cleansing"), 0) == 1,
                "Juicing did not add a cleansing trait");
        helper.assertTrue(juicedApple.traits().getOrDefault(BeyondFood.id("sustaining"), 0) == 1,
                "Juicing did not reduce the sustaining trait");
        helper.assertTrue(Math.abs(juicedApple.recoveryMultiplier() - 1.4F) < 0.001F
                        && Math.abs(juicedApple.durationMultiplier() - 0.8F) < 0.001F,
                "Juicing did not apply its configured recovery and duration tradeoff");

        CulinaryProfile rottenFlesh = CulinaryAlchemy.ingredients(new ItemStack(Items.ROTTEN_FLESH));
        CulinaryProfile spiderEye = CulinaryAlchemy.ingredients(new ItemStack(Items.SPIDER_EYE));
        helper.assertTrue(rottenFlesh.families().equals(List.of(BeyondFood.id("rotten_flesh"))),
                "Rotten flesh did not retain its distinct family");
        helper.assertTrue(spiderEye.families().equals(List.of(BeyondFood.id("spider_eye"))),
                "Spider eye did not retain its distinct family");
        helper.assertTrue(!rottenFlesh.families().equals(spiderEye.families()),
                "Different hostile-organ ingredients were incorrectly unified");
        helper.assertTrue(rottenFlesh.traits().getOrDefault(BeyondFood.id("tainted"), 0) == 3,
                "Rotten flesh did not receive the shared tainted trait");
        helper.assertTrue(rottenFlesh.boons().size() == 1
                        && rottenFlesh.boons().getFirst().id().equals(BeyondFood.id("tainted"))
                        && rottenFlesh.boons().getFirst().effectId().equals(
                                ResourceLocation.withDefaultNamespace("slowness"))
                        && !rottenFlesh.boons().getFirst().beneficial(),
                "Raw Tainted food did not receive its configured movement affliction");
        CulinaryAlchemy.StatMultipliers rawPenalty = CulinaryAlchemy.traitMultipliers(rottenFlesh);
        helper.assertTrue(rawPenalty.health() < 1.0F && rawPenalty.recovery() < rawPenalty.health(),
                "Raw tainted food did not receive its configured culinary penalty");

        CulinaryProfile purged = CulinaryAlchemy.synthesize(
                Map.of(BeyondFood.id("tainted"), 3, BeyondFood.id("cleansing"), 2),
                Set.of(BeyondFood.id("rotten_flesh"), BeyondFood.id("garlic")),
                CulinaryPreparation.BOILED
        );
        helper.assertTrue(purged.reactions().equals(List.of(BeyondFood.id("purged_essence"))),
                "Cleansing and cooking did not detoxify a tainted ingredient");
        helper.assertTrue(CulinaryAlchemy.traitMultipliers(purged).isIdentity(),
                "Purged Essence did not neutralize the tainted stat penalty");
        helper.assertTrue(purged.boons().stream().noneMatch(boon -> boon.id().equals(BeyondFood.id("tainted"))),
                "Purged Essence did not neutralize the tainted movement affliction");

        FoodProfile rawRottenFlesh = FoodProfileResolver.fallback(new ItemStack(Items.ROTTEN_FLESH));
        helper.assertTrue(rawRottenFlesh.regenerationPerMinute() < 1.0F,
                "The tainted penalty was not applied to the final raw food profile");
        PlayerMealState taintedState = PlayerMealState.empty();
        helper.assertTrue(taintedState.add(rawRottenFlesh)
                        && taintedState.hasMealEffect(BeyondFood.id("tainted")),
                "An active Tainted meal did not expose its hunger-gating state");
        helper.assertTrue(FoodSystem.targetHungerLevel(taintedState) == 6,
                "An active Tainted meal did not use the vanilla no-sprint hunger threshold");
        MealSlot restoredTaintedSlot = MealSlot.load(MealSlot.fromProfile(rawRottenFlesh).save());
        helper.assertTrue(restoredTaintedSlot.boons().equals(rawRottenFlesh.culinary().boons())
                        && !restoredTaintedSlot.boons().getFirst().beneficial(),
                "The tainted movement affliction did not survive meal persistence");

        FoodProfile purgedFood = new FoodProfile(
                BeyondFood.id("purged_test"),
                4.0F,
                4.0F,
                6000,
                List.of(),
                FoodRole.RESTORATIVE,
                ProfileSource.RECIPE,
                BeyondFood.id("purged_test"),
                purged
        );
        PlayerMealState purgedState = PlayerMealState.empty();
        helper.assertTrue(purgedState.add(purgedFood)
                        && FoodSystem.targetHungerLevel(purgedState) == 17,
                "Purged Essence did not retain the normal hunger sentinel");
        helper.assertTrue(taintedState.discard(0)
                        && FoodSystem.targetHungerLevel(taintedState) == 17,
                "Discarding the Tainted meal did not restore the normal hunger sentinel");
        helper.assertTrue(taintedState.add(rawRottenFlesh),
                "The Tainted test meal could not be restored after discard");
        taintedState.clear();
        helper.assertTrue(FoodSystem.targetHungerLevel(taintedState) == 17,
                "Clearing Tainted meals did not restore the normal hunger sentinel");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void expandedCatalogueKeepsDistinctIngredientsDistinct(GameTestHelper helper) {
        CulinaryProfile cod = CulinaryAlchemy.ingredients(new ItemStack(Items.COD));
        CulinaryProfile salmon = CulinaryAlchemy.ingredients(new ItemStack(Items.SALMON));
        CulinaryProfile brownMushroom = CulinaryAlchemy.ingredients(new ItemStack(Items.BROWN_MUSHROOM));
        CulinaryProfile redMushroom = CulinaryAlchemy.ingredients(new ItemStack(Items.RED_MUSHROOM));
        CulinaryProfile crimsonFungus = CulinaryAlchemy.ingredients(new ItemStack(Items.CRIMSON_FUNGUS));
        CulinaryProfile warpedFungus = CulinaryAlchemy.ingredients(new ItemStack(Items.WARPED_FUNGUS));
        CulinaryProfile netherWart = CulinaryAlchemy.ingredients(new ItemStack(Items.NETHER_WART));
        helper.assertTrue(cod.families().equals(List.of(BeyondFood.id("cod"))),
                "Cod did not resolve to its own normalized ingredient family");
        helper.assertTrue(salmon.families().equals(List.of(BeyondFood.id("salmon"))),
                "Salmon did not resolve to its own normalized ingredient family");
        helper.assertTrue(!cod.families().equals(salmon.families()),
                "Distinct fish ingredients were incorrectly unified");
        helper.assertTrue(!brownMushroom.families().equals(redMushroom.families()),
                "Distinct mushroom ingredients were incorrectly unified");
        helper.assertTrue(crimsonFungus.families().equals(List.of(BeyondFood.id("crimson_fungus"))),
                "Crimson fungus did not resolve to its distinct ingredient family");
        helper.assertTrue(warpedFungus.families().equals(List.of(BeyondFood.id("warped_fungus"))),
                "Warped fungus did not resolve to its distinct ingredient family");
        helper.assertTrue(!crimsonFungus.families().equals(warpedFungus.families()),
                "Distinct Nether fungi were incorrectly unified");
        helper.assertTrue(netherWart.families().equals(List.of(BeyondFood.id("nether_wart"))),
                "Nether wart did not resolve as a legitimate culinary ingredient");
        helper.assertTrue(CulinaryAlchemy.familyCount() >= 234,
                "Expanded culinary ingredient catalogue did not load completely");
        helper.assertTrue(CulinaryAlchemy.reactionCount() == 8,
                "Culinary reaction catalogue did not load completely");
        helper.assertTrue(CulinaryAlchemy.isIgnored(new ItemStack(Items.BOWL)),
                "Reusable recipe containers were not classified as ignored catalysts");
        helper.assertTrue(CulinaryAlchemy.isIgnored(new ItemStack(Items.RED_DYE)),
                "Non-food recipe intermediates were not classified as ignored catalysts");
        FoodProfile redDye = FoodProfileResolver.resolve(
                new ItemStack(Items.RED_DYE),
                helper.getLevel().getRecipeManager(),
                helper.getLevel().registryAccess()
        );
        helper.assertTrue(!redDye.culinary().hasIngredients(),
                "An ignored dye inherited culinary traits from its manufacturing recipe");
        helper.assertTrue(!CulinaryAlchemy.isIgnored(new ItemStack(Items.MILK_BUCKET)),
                "A legitimate culinary ingredient was incorrectly ignored as a catalyst");
        helper.succeed();
    }

    @GameTest(template = "food_profiles", timeoutTicks = 20)
    public static void conversionRecipesCannotAmplifyDirectIngredientTraits(GameTestHelper helper) {
        FoodProfile wheat = FoodProfileResolver.resolve(
                new ItemStack(Items.WHEAT),
                helper.getLevel().getRecipeManager(),
                helper.getLevel().registryAccess()
        );
        FoodProfile bread = FoodProfileResolver.resolve(
                new ItemStack(Items.BREAD),
                helper.getLevel().getRecipeManager(),
                helper.getLevel().registryAccess()
        );
        helper.assertTrue(wheat.culinary().traits().getOrDefault(BeyondFood.id("sustaining"), 0) == 2,
                "Direct wheat traits were amplified through a conversion recipe");
        helper.assertTrue(bread.culinary().families().equals(List.of(BeyondFood.id("wheat"))),
                "Repeated wheat slots did not collapse to one ingredient family; got "
                        + bread.culinary().families());
        helper.assertTrue(bread.culinary().traits().getOrDefault(BeyondFood.id("sustaining"), 0) == 2,
                "Repeated wheat slots multiplied bread's sustaining trait");
        helper.assertTrue(FoodProfileResolver.mergeTraitLevels(2, 2) == 3,
                "Distinct equal-strength trait sources did not merge with a diminishing gain");
        helper.assertTrue(FoodProfileResolver.mergeTraitLevels(6, 3) == 6,
                "Saturating trait composition exceeded its hard cap");
        helper.succeed();
    }
}
