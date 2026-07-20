package org.destroyermob.beyondfood.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class BeyondFoodHudEditorScreen extends Screen {
    private BeyondFoodClient.HudLayout previewLayout = BeyondFoodClient.HudLayout.empty();
    private boolean dragging;
    private double grabX;
    private double grabY;

    public BeyondFoodHudEditorScreen() {
        super(Component.translatable("screen.beyondfood.hud.title"));
    }

    @Override
    protected void init() {
        BeyondFoodHudSettings settings = BeyondFoodHudSettings.get();
        int center = width / 2;
        int firstY = 28;

        addRenderableWidget(Button.builder(profileLabel(settings), button -> {
            settings.cycleProfile();
            button.setMessage(profileLabel(settings));
        }).bounds(center - 185, firstY, 120, 20).build());
        addRenderableWidget(Button.builder(scaleLabel(settings), button -> {
            settings.cycleScale();
            button.setMessage(scaleLabel(settings));
        }).bounds(center - 60, firstY, 115, 20).build());
        addRenderableWidget(Button.builder(opacityLabel(settings), button -> {
            settings.cycleOpacity();
            button.setMessage(opacityLabel(settings));
        }).bounds(center + 60, firstY, 125, 20).build());

        addRenderableWidget(Button.builder(timerLabel(settings), button -> {
            settings.toggleTimers();
            button.setMessage(timerLabel(settings));
        }).bounds(center - 185, firstY + 24, 120, 20).build());
        addRenderableWidget(Button.builder(effectsLabel(settings), button -> {
            settings.cycleEffects();
            button.setMessage(effectsLabel(settings));
        }).bounds(center - 60, firstY + 24, 115, 20).build());
        addRenderableWidget(Button.builder(emptyLabel(settings), button -> {
            settings.toggleEmptySlots();
            button.setMessage(emptyLabel(settings));
        }).bounds(center + 60, firstY + 24, 125, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("screen.beyondfood.hud.manage"),
                        button -> minecraft.setScreen(new BeyondFoodMealScreen()))
                .bounds(center - 185, firstY + 48, 120, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.beyondfood.hud.reset"), button -> settings.resetPosition())
                .bounds(center - 60, firstY + 48, 115, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(center + 60, firstY + 48, 125, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        previewLayout = BeyondFoodClient.renderEditorPreview(graphics);
        if (!previewLayout.isEmpty()) {
            int color = dragging ? 0xFFFFD166 : 0xFF7AD9FF;
            graphics.renderOutline(
                    previewLayout.x() - 1,
                    previewLayout.y() - 1,
                    previewLayout.width() + 2,
                    previewLayout.height() + 2,
                    color
            );
        }
        graphics.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.beyondfood.hud.help"), width / 2, 18, 0xB8DFFF);
        for (var renderable : renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && previewLayout.contains(mouseX, mouseY)) {
            dragging = true;
            grabX = mouseX - previewLayout.x();
            grabY = mouseY - previewLayout.y();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && dragging && !previewLayout.isEmpty()) {
            int x = Mth.clamp((int) Math.round(mouseX - grabX), BeyondFoodHudSettings.SCREEN_MARGIN,
                    Math.max(BeyondFoodHudSettings.SCREEN_MARGIN, width - previewLayout.width() - BeyondFoodHudSettings.SCREEN_MARGIN));
            int y = Mth.clamp((int) Math.round(mouseY - grabY), BeyondFoodHudSettings.SCREEN_MARGIN,
                    Math.max(BeyondFoodHudSettings.SCREEN_MARGIN, height - previewLayout.height() - BeyondFoodHudSettings.SCREEN_MARGIN));
            BeyondFoodHudSettings.get().setPositionFromPixels(
                    x, y, width, height, previewLayout.width(), previewLayout.height());
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragging) {
            dragging = false;
            BeyondFoodHudSettings.get().save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        BeyondFoodHudSettings.get().save();
        minecraft.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component profileLabel(BeyondFoodHudSettings settings) {
        return Component.translatable("screen.beyondfood.hud.profile",
                Component.translatable(settings.profile().translationKey()));
    }

    private static Component scaleLabel(BeyondFoodHudSettings settings) {
        return Component.translatable("screen.beyondfood.hud.scale", Math.round(settings.scale() * 100.0F));
    }

    private static Component opacityLabel(BeyondFoodHudSettings settings) {
        return Component.translatable("screen.beyondfood.hud.background", Math.round(settings.backgroundOpacity() * 100.0F));
    }

    private static Component timerLabel(BeyondFoodHudSettings settings) {
        return Component.translatable("screen.beyondfood.hud.timers",
                Component.translatable(settings.showTimers() ? "options.on" : "options.off"));
    }

    private static Component effectsLabel(BeyondFoodHudSettings settings) {
        return Component.translatable("screen.beyondfood.hud.stats",
                Component.translatable(settings.statsModeTranslationKey()));
    }

    private static Component emptyLabel(BeyondFoodHudSettings settings) {
        return Component.translatable("screen.beyondfood.hud.empty_slots",
                Component.translatable(settings.showEmptySlots() ? "options.on" : "options.off"));
    }
}
