package org.destroyermob.beyondfood.food;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.fml.loading.FMLPaths;

public final class FoodCommands {
    private FoodCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("beyondfood")
                .then(Commands.literal("status").executes(context -> status(context.getSource().getPlayerOrException())))
                .then(Commands.literal("inspect").executes(context -> inspect(context.getSource().getPlayerOrException())))
                .then(Commands.literal("discard")
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, PlayerMealState.MAX_MEALS))
                                .executes(context -> discard(
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "slot") - 1))))
                .then(Commands.literal("clear")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> clear(context.getSource().getPlayerOrException())))
                .then(Commands.literal("audit")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> audit(context.getSource().getPlayerOrException()))
                        .then(Commands.literal("culinary")
                                .executes(context -> culinaryAudit(
                                        context.getSource().getPlayerOrException())))));
    }

    private static int status(ServerPlayer player) {
        PlayerMealState state = FoodSystem.stateFor(player);
        player.sendSystemMessage(Component.literal(String.format(
                "Beyond Food: %d/%d meals, +%.1f hearts, %.1f hearts/min",
                state.meals().size(),
                PlayerMealState.MAX_MEALS,
                state.totalHealthBonus() / 2.0F,
                state.totalRecoveryPerMinute() / 2.0F
        )).withStyle(ChatFormatting.GOLD));
        for (MealSlot meal : state.meals()) {
            player.sendSystemMessage(Component.literal(String.format(
                    " • %s: +%.1f hearts, %.1f hearts/min, %s%s",
                    meal.itemId(),
                    meal.healthBonus() / 2.0F,
                    meal.regenerationPerMinute() / 2.0F,
                    formatTime(meal.remainingTicks()),
                    meal.reactions().isEmpty() ? "" : " • " + joinIds(meal.reactions())
            )).withStyle(ChatFormatting.GRAY));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int inspect(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            player.sendSystemMessage(Component.literal("Hold a food item first.").withStyle(ChatFormatting.RED));
            return 0;
        }
        FoodProfile profile = FoodSystem.inspect(player, stack);
        player.sendSystemMessage(Component.literal(String.format(
                "%s → +%.1f hearts, %.1f hearts/min for %s (%d effect%s, traits: %s, reaction: %s)",
                profile.itemId(),
                profile.healthBonus() / 2.0F,
                profile.regenerationPerMinute() / 2.0F,
                formatTime(profile.durationTicks()),
                profile.effects().size() + profile.culinary().boons().size(),
                profile.effects().size() + profile.culinary().boons().size() == 1 ? "" : "s",
                profile.culinary().traits().isEmpty() ? "none" : profile.culinary().traits().entrySet().stream()
                        .map(entry -> entry.getKey() + "=" + entry.getValue())
                        .reduce((left, right) -> left + ";" + right).orElse("none"),
                profile.culinary().reactions().isEmpty() ? "none" : joinIds(profile.culinary().reactions())
        )).withStyle(ChatFormatting.AQUA));
        return Command.SINGLE_SUCCESS;
    }

    private static int clear(ServerPlayer player) {
        FoodSystem.clear(player);
        player.sendSystemMessage(Component.literal("Cleared all active meals.").withStyle(ChatFormatting.YELLOW));
        return Command.SINGLE_SUCCESS;
    }

    private static int discard(ServerPlayer player, int slot) {
        return FoodSystem.discard(player, slot) ? Command.SINGLE_SUCCESS : 0;
    }

    private static int audit(ServerPlayer player) {
        Path output = FMLPaths.GAMEDIR.get().resolve("beyondfood-audit.csv");
        List<String> lines = new ArrayList<>();
        lines.add("item,role,source,source_id,health_hearts,recovery_hearts_per_minute,duration_seconds,"
                + "effects,ingredient_families,traits,reactions,meal_boons");
        int count = 0;
        for (var item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (stack.getFoodProperties(player) == null && !stack.has(DataComponents.FOOD)) {
                continue;
            }
            FoodProfile profile = FoodSystem.inspect(player, stack);
            String effects = profile.effects().stream().map(effect -> effect.effectId().toString())
                    .reduce((left, right) -> left + ";" + right).orElse("");
            String traits = profile.culinary().traits().entrySet().stream()
                    .map(entry -> entry.getKey() + "=" + entry.getValue())
                    .reduce((left, right) -> left + ";" + right).orElse("");
            lines.add(String.join(",",
                    csv(profile.itemId().toString()),
                    csv(profile.role().serializedName()),
                    csv(profile.source().serializedName()),
                    csv(profile.sourceId() == null ? "" : profile.sourceId().toString()),
                    String.format(java.util.Locale.ROOT, "%.2f", profile.healthBonus() / 2.0F),
                    String.format(java.util.Locale.ROOT, "%.2f", profile.regenerationPerMinute() / 2.0F),
                    Integer.toString(profile.durationTicks() / 20),
                    csv(effects),
                    csv(joinIds(profile.culinary().families())),
                    csv(traits),
                    csv(joinIds(profile.culinary().reactions())),
                    csv(profile.culinary().boons().stream().map(boon -> boon.effectId().toString())
                            .reduce((left, right) -> left + ";" + right).orElse(""))
            ));
            count++;
        }
        try {
            Files.write(output, lines, StandardCharsets.UTF_8);
            player.sendSystemMessage(Component.translatable("command.beyondfood.audit.success", count, output.toAbsolutePath())
                    .withStyle(ChatFormatting.GREEN));
            return Command.SINGLE_SUCCESS;
        } catch (IOException exception) {
            player.sendSystemMessage(Component.translatable("command.beyondfood.audit.failed", exception.getMessage())
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
    }

    private static int culinaryAudit(ServerPlayer player) {
        Path ingredientOutput = FMLPaths.GAMEDIR.get().resolve("beyondfood-culinary-ingredients.csv");
        Path recipeOutput = FMLPaths.GAMEDIR.get().resolve("beyondfood-culinary-recipes.csv");
        List<String> recipeLines = new ArrayList<>();
        recipeLines.add("recipe,recipe_type,output,output_count,preparation,status,ingredient_families,traits,"
                + "reaction,meal_boons");
        Map<ResourceLocation, Set<ResourceLocation>> foodRecipeUses = new LinkedHashMap<>();
        int foodRecipeCount = 0;
        int reactionRecipeCount = 0;
        int recipeErrors = 0;

        for (RecipeHolder<?> holder : player.server.getRecipeManager().getRecipes()) {
            try {
                ItemStack result = holder.value().getResultItem(player.serverLevel().registryAccess());
                if (result.isEmpty() || !isFood(result, player)) {
                    continue;
                }
                foodRecipeCount++;
                for (Ingredient ingredient : holder.value().getIngredients()) {
                    ItemStack[] options = ingredient.getItems();
                    for (int index = 0; index < Math.min(256, options.length); index++) {
                        ResourceLocation ingredientId = BuiltInRegistries.ITEM.getKey(options[index].getItem());
                        foodRecipeUses.computeIfAbsent(ingredientId, unused -> new LinkedHashSet<>()).add(holder.id());
                    }
                }

                FoodProfile profile = FoodProfileResolver.resolveRecipe(
                        holder,
                        player.server.getRecipeManager(),
                        player.serverLevel().registryAccess(),
                        player
                );
                CulinaryProfile culinary = profile.culinary();
                if (culinary.hasReaction()) reactionRecipeCount++;
                String status = culinary.hasReaction() ? "reaction"
                        : culinary.hasIngredients() ? "traits_only" : "no_traits";
                ResourceLocation typeId = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType());
                recipeLines.add(String.join(",",
                        csv(holder.id().toString()),
                        csv(typeId.toString()),
                        csv(BuiltInRegistries.ITEM.getKey(result.getItem()).toString()),
                        Integer.toString(Math.max(1, result.getCount())),
                        csv(CulinaryPreparation.fromRecipe(holder.id(), holder.value()).serializedName()),
                        csv(status),
                        csv(joinIds(culinary.families())),
                        csv(formatTraits(culinary.traits())),
                        csv(joinIds(culinary.reactions())),
                        csv(culinary.boons().stream().map(boon -> boon.effectId().toString())
                                .reduce((left, right) -> left + ";" + right).orElse(""))
                ));
            } catch (RuntimeException exception) {
                recipeErrors++;
                org.destroyermob.beyondfood.BeyondFood.LOGGER.warn(
                        "Could not audit culinary recipe {}", holder.id(), exception);
            }
        }

        List<String> ingredientLines = new ArrayList<>();
        ingredientLines.add("item,is_food,status,ingredient_families,traits,food_recipe_use_count,food_recipes");
        int directItems = 0;
        int derivedItems = 0;
        int unclassifiedFoods = 0;
        int unclassifiedInputs = 0;
        int ignoredCatalysts = 0;
        int collisionItems = 0;
        for (var item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            CulinaryProfile direct = CulinaryAlchemy.ingredients(stack);
            CulinaryProfile culinary = direct;
            Set<ResourceLocation> uses = foodRecipeUses.getOrDefault(itemId, Set.of());
            if (!direct.hasIngredients() && uses.isEmpty()) {
                continue;
            }
            String status;
            if (direct.families().size() > 1) {
                status = "family_collision";
                collisionItems++;
                directItems++;
            } else if (direct.hasIngredients()) {
                status = "direct_family";
                directItems++;
            } else {
                FoodProfile resolved = FoodSystem.inspect(player, stack);
                culinary = resolved.culinary();
                if (culinary.hasIngredients()) {
                    status = "recipe_derived";
                    derivedItems++;
                } else if (CulinaryAlchemy.isIgnored(stack)) {
                    status = "ignored_catalyst";
                    ignoredCatalysts++;
                } else if (isFood(stack, player)) {
                    status = "unclassified_food";
                    unclassifiedFoods++;
                } else {
                    status = "unclassified_input";
                    unclassifiedInputs++;
                }
            }
            ingredientLines.add(String.join(",",
                    csv(itemId.toString()),
                    Boolean.toString(isFood(stack, player)),
                    csv(status),
                    csv(joinIds(culinary.families())),
                    csv(formatTraits(culinary.traits())),
                    Integer.toString(uses.size()),
                    csv(joinIds(List.copyOf(uses)))
            ));
        }

        try {
            Files.write(ingredientOutput, ingredientLines, StandardCharsets.UTF_8);
            Files.write(recipeOutput, recipeLines, StandardCharsets.UTF_8);
            player.sendSystemMessage(Component.translatable(
                    "command.beyondfood.audit.culinary.success",
                    CulinaryAlchemy.familyCount(),
                    directItems,
                    derivedItems,
                    unclassifiedFoods,
                    unclassifiedInputs,
                    ignoredCatalysts,
                    collisionItems,
                    reactionRecipeCount,
                    foodRecipeCount,
                    recipeErrors
            ).withStyle(collisionItems == 0 && recipeErrors == 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
            player.sendSystemMessage(Component.literal(ingredientOutput.toAbsolutePath().toString())
                    .withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(Component.literal(recipeOutput.toAbsolutePath().toString())
                    .withStyle(ChatFormatting.GRAY));
            return Command.SINGLE_SUCCESS;
        } catch (IOException exception) {
            player.sendSystemMessage(Component.translatable("command.beyondfood.audit.failed", exception.getMessage())
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
    }

    private static boolean isFood(ItemStack stack, ServerPlayer player) {
        return stack.getFoodProperties(player) != null || stack.has(DataComponents.FOOD);
    }

    private static String formatTraits(Map<ResourceLocation, Integer> traits) {
        return traits.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + ";" + right).orElse("");
    }

    private static String csv(String value) {
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private static String joinIds(List<net.minecraft.resources.ResourceLocation> ids) {
        return ids.stream().map(Object::toString).reduce((left, right) -> left + ";" + right).orElse("");
    }

    private static String formatTime(int ticks) {
        int totalSeconds = Math.max(0, ticks / 20);
        return "%d:%02d".formatted(totalSeconds / 60, totalSeconds % 60);
    }
}
