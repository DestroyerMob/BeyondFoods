package org.destroyermob.beyondfood.food;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
}
