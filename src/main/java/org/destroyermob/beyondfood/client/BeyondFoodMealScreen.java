package org.destroyermob.beyondfood.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.destroyermob.beyondfood.network.MealView;

public final class BeyondFoodMealScreen extends Screen {
    private int selectedSlot = -1;
    private Button confirmButton;

    public BeyondFoodMealScreen() {
        super(Component.translatable("screen.beyondfood.meals.title"));
    }

    @Override
    protected void init() {
        List<MealView> meals = BeyondFoodClient.activeMeals();
        int center = width / 2;
        int firstY = 46;
        for (int slot = 0; slot < 3; slot++) {
            final int selected = slot;
            Component label;
            if (slot < meals.size()) {
                MealView meal = meals.get(slot);
                ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(meal.itemId()));
                label = meal.reactions().isEmpty()
                        ? Component.translatable("screen.beyondfood.meals.slot",
                                slot + 1, icon.getHoverName(), formatTime(meal.remainingTicks()))
                        : Component.translatable("screen.beyondfood.meals.slot_reaction",
                                slot + 1, icon.getHoverName(), formatTime(meal.remainingTicks()),
                                Component.translatable(BeyondFoodClient.reactionTranslationKey(
                                        meal.reactions().getFirst())));
            } else {
                label = Component.translatable("screen.beyondfood.meals.empty", slot + 1);
            }
            Button button = Button.builder(label, clicked -> selectSlot(selected))
                    .bounds(center - 150, firstY + slot * 25, 300, 20).build();
            button.active = slot < meals.size();
            addRenderableWidget(button);
        }

        confirmButton = Button.builder(Component.translatable("screen.beyondfood.meals.select"), button -> confirmDiscard())
                .bounds(center - 150, firstY + 84, 146, 20).build();
        confirmButton.active = false;
        addRenderableWidget(confirmButton);
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK,
                        button -> minecraft.setScreen(new BeyondFoodHudEditorScreen()))
                .bounds(center + 4, firstY + 84, 146, 20).build());
    }

    private void selectSlot(int slot) {
        selectedSlot = slot;
        List<MealView> meals = BeyondFoodClient.activeMeals();
        if (slot >= 0 && slot < meals.size()) {
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(meals.get(slot).itemId()));
            confirmButton.setMessage(Component.translatable("screen.beyondfood.meals.confirm", icon.getHoverName()));
            confirmButton.active = true;
        }
    }

    private void confirmDiscard() {
        if (selectedSlot >= 0) {
            BeyondFoodClient.discardMeal(selectedSlot);
            minecraft.setScreen(null);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 16, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.beyondfood.meals.help"),
                width / 2, 29, 0xB8DFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String formatTime(int ticks) {
        int seconds = Math.max(0, (ticks + 19) / 20);
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }
}
