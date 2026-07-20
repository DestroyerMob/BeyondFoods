package org.destroyermob.beyondfood.food;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;

public enum CulinaryPreparation {
    CRAFTED("crafted"),
    BOILED("boiled"),
    BAKED("baked"),
    FRIED("fried"),
    ROASTED("roasted"),
    SMOKED("smoked"),
    FERMENTED("fermented"),
    JUICED("juiced");

    private final String serializedName;

    CulinaryPreparation(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }

    public static CulinaryPreparation parse(String value) {
        for (CulinaryPreparation preparation : values()) {
            if (preparation.serializedName.equalsIgnoreCase(value)) {
                return preparation;
            }
        }
        throw new IllegalArgumentException("Unknown culinary preparation: " + value);
    }

    public static CulinaryPreparation fromRecipe(ResourceLocation recipeId, Recipe<?> recipe) {
        ResourceLocation typeId = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        String path = typeId.getPath();
        String recipePath = recipeId.getPath();
        if (path.contains("juic") || path.contains("press")) {
            return JUICED;
        }
        if (recipe.getType() == RecipeType.SMOKING || path.contains("smok")) {
            return SMOKED;
        }
        if (recipe.getType() == RecipeType.SMELTING || recipe.getType() == RecipeType.CAMPFIRE_COOKING
                || path.contains("roast") || path.contains("grill") || path.contains("stove")) {
            return ROASTED;
        }
        if (path.contains("fry") || path.contains("frying") || path.contains("skillet")) {
            return FRIED;
        }
        if (path.contains("bake") || path.contains("baking") || path.contains("oven")
                || path.contains("toaster") || path.contains("microwave")) {
            return BAKED;
        }
        if (path.contains("ferment") || path.contains("brew") || path.contains("aging")) {
            return FERMENTED;
        }
        if (path.contains("cook") || path.contains("stew") || path.contains("pot")
                || path.contains("boil") || path.contains("soup")) {
            return BOILED;
        }
        if (recipePath.contains("juice") || recipePath.contains("juicing") || recipePath.contains("pressed")) {
            return JUICED;
        }
        return CRAFTED;
    }
}
