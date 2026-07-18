package org.destroyermob.beyondfood.food;

import com.mojang.brigadier.Command;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class FoodCommands {
    private FoodCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("beyondfood")
                .then(Commands.literal("status").executes(context -> status(context.getSource().getPlayerOrException())))
                .then(Commands.literal("inspect").executes(context -> inspect(context.getSource().getPlayerOrException())))
                .then(Commands.literal("clear").executes(context -> clear(context.getSource().getPlayerOrException()))));
    }

    private static int status(ServerPlayer player) {
        PlayerMealState state = PlayerMealState.load(player);
        player.sendSystemMessage(Component.literal(String.format(
                "Beyond Food: %d/%d meals, +%.1f hearts, %.1f hearts/min",
                state.meals().size(),
                PlayerMealState.MAX_MEALS,
                state.totalHealthBonus() / 2.0F,
                state.totalRecoveryPerMinute() / 2.0F
        )).withStyle(ChatFormatting.GOLD));
        for (MealSlot meal : state.meals()) {
            player.sendSystemMessage(Component.literal(String.format(
                    " • %s: +%.1f hearts, %.1f hearts/min, %s",
                    meal.itemId(),
                    meal.healthBonus() / 2.0F,
                    meal.regenerationPerMinute() / 2.0F,
                    formatTime(meal.remainingTicks())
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
                "%s → +%.1f hearts, %.1f hearts/min for %s (%d extra effect%s)",
                profile.itemId(),
                profile.healthBonus() / 2.0F,
                profile.regenerationPerMinute() / 2.0F,
                formatTime(profile.durationTicks()),
                profile.effects().size(),
                profile.effects().size() == 1 ? "" : "s"
        )).withStyle(ChatFormatting.AQUA));
        return Command.SINGLE_SUCCESS;
    }

    private static int clear(ServerPlayer player) {
        FoodSystem.clear(player);
        player.sendSystemMessage(Component.literal("Cleared all active meals.").withStyle(ChatFormatting.YELLOW));
        return Command.SINGLE_SUCCESS;
    }

    private static String formatTime(int ticks) {
        int totalSeconds = Math.max(0, ticks / 20);
        return "%d:%02d".formatted(totalSeconds / 60, totalSeconds % 60);
    }
}
