package org.destroyermob.beyondfood.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.food.FoodProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import org.destroyermob.beyondfood.BeyondFood;
import org.destroyermob.beyondfood.food.FoodProfile;
import org.destroyermob.beyondfood.food.FoodProfileResolver;
import org.destroyermob.beyondfood.network.MealView;
import org.lwjgl.glfw.GLFW;

public final class BeyondFoodClient {
    private static final ResourceLocation EFFECT_BACKGROUND =
            ResourceLocation.withDefaultNamespace("hud/effect_background");
    private static final ResourceLocation EFFECT_BACKGROUND_AMBIENT =
            ResourceLocation.withDefaultNamespace("hud/effect_background_ambient");
    private static final KeyMapping EDIT_HUD = new KeyMapping(
            "key.beyondfood.edit_hud",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            "key.categories.beyondfood"
    );
    private static volatile List<MealView> activeMeals = List.of();

    private BeyondFoodClient() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(BeyondFoodClient::registerGuiLayers);
        modEventBus.addListener(BeyondFoodClient::registerKeyMappings);
        NeoForge.EVENT_BUS.addListener(BeyondFoodClient::addFoodTooltip);
        NeoForge.EVENT_BUS.addListener(BeyondFoodClient::onFoodStarted);
        NeoForge.EVENT_BUS.addListener(BeyondFoodClient::onClientTick);
    }

    public static void updateMeals(List<MealView> meals) {
        activeMeals = List.copyOf(meals);
    }

    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        // Hunger still exists internally as a sprint sentinel, but has no useful player-facing display.
        event.replaceLayer(VanillaGuiLayers.FOOD_LEVEL, (graphics, deltaTracker) -> {
        });
        event.registerAbove(
                VanillaGuiLayers.FOOD_LEVEL,
                BeyondFood.id("meal_hud"),
                BeyondFoodClient::renderMeals
        );
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(EDIT_HUD);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (EDIT_HUD.consumeClick()) {
            if (minecraft.screen == null) {
                minecraft.setScreen(new BeyondFoodHudEditorScreen());
            }
        }
    }

    private static void onFoodStarted(LivingEntityUseItemEvent.Start event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getEntity() != minecraft.player) {
            return;
        }
        ItemStack food = event.getItem();
        FoodProperties properties = food.getFoodProperties(minecraft.player);
        if (properties == null && !food.has(DataComponents.FOOD)) {
            return;
        }

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(food.getItem());
        boolean alreadyActive = activeMeals.stream().anyMatch(meal -> meal.itemId().equals(itemId));
        if (!alreadyActive && activeMeals.size() < 3) {
            return;
        }

        event.setCanceled(true);
        event.setDuration(0);
        minecraft.player.displayClientMessage(alreadyActive
                ? Component.translatable("message.beyondfood.already_active", food.getHoverName())
                : Component.translatable("message.beyondfood.slots_full"), true);
    }

    private static void renderMeals(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null
                || minecraft.options.hideGui
                || minecraft.player.isCreative()
                || minecraft.player.isSpectator()) {
            return;
        }
        renderHud(graphics, minecraft, activeMeals, false);
    }

    static HudLayout renderEditorPreview(GuiGraphics graphics) {
        return renderHud(graphics, Minecraft.getInstance(), editorMeals(), true);
    }

    private static HudLayout renderHud(
            GuiGraphics graphics,
            Minecraft minecraft,
            List<MealView> sourceMeals,
            boolean editing
    ) {
        BeyondFoodHudSettings settings = BeyondFoodHudSettings.get();
        HudDisplayProfile profile = settings.profile();
        if (profile == HudDisplayProfile.HIDDEN && !editing) {
            return HudLayout.empty();
        }

        List<MealView> meals = displayMeals(sourceMeals, settings.showEmptySlots(), editing);
        if (meals.isEmpty() && !editing) {
            return HudLayout.empty();
        }

        Dimensions logical = dimensions(profile, meals.size(), settings.showTimers(), settings.showHealth(),
                settings.showRecovery());
        float scale = settings.scale();
        int renderedWidth = Math.max(1, Math.round(logical.width() * scale));
        int renderedHeight = Math.max(1, Math.round(logical.height() * scale));
        int x = settings.screenX(graphics.guiWidth(), renderedWidth);
        int y = settings.screenY(graphics.guiHeight(), renderedHeight);

        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        switch (profile) {
            case DETAILED -> renderDetailed(graphics, minecraft, meals, logical, settings);
            case COMPACT -> renderCompact(graphics, minecraft, meals, logical, settings);
            case MINIMAL -> renderMinimal(graphics, minecraft, meals, logical, settings);
            case HIDDEN -> renderHiddenPreview(graphics, minecraft, logical, settings);
        }
        graphics.pose().popPose();
        return new HudLayout(x, y, renderedWidth, renderedHeight);
    }

    private static List<MealView> displayMeals(List<MealView> source, boolean showEmptySlots, boolean editing) {
        List<MealView> result = new ArrayList<>(3);
        for (MealView meal : source) {
            if (result.size() == 3) break;
            result.add(meal);
        }
        if (showEmptySlots || editing) {
            while (result.size() < 3) result.add(null);
        }
        return result;
    }

    private static List<MealView> editorMeals() {
        List<MealView> result = new ArrayList<>(activeMeals);
        List<MealView> examples = List.of(
                new MealView(ResourceLocation.withDefaultNamespace("apple"), 5.0F, 3.0F, 7460, 12000),
                new MealView(ResourceLocation.withDefaultNamespace("cooked_beef"), 8.0F, 5.0F, 3580, 10000),
                new MealView(ResourceLocation.withDefaultNamespace("golden_carrot"), 3.0F, 7.0F, 9120, 14000)
        );
        for (MealView example : examples) {
            if (result.size() == 3) break;
            result.add(example);
        }
        if (result.size() > 3) return new ArrayList<>(result.subList(0, 3));
        return result;
    }

    private static Dimensions dimensions(
            HudDisplayProfile profile,
            int mealCount,
            boolean showTimers,
            boolean showHealth,
            boolean showRecovery
    ) {
        int count = Math.max(1, mealCount);
        return switch (profile) {
            case DETAILED -> {
                int width = 23;
                if (showTimers) width += 35;
                if (showHealth) width += 37;
                if (showRecovery) width += 43;
                yield new Dimensions(Math.max(48, width), count * 19 + 3);
            }
            case COMPACT -> new Dimensions(count * 36 + 3, showTimers ? 33 : 22);
            case MINIMAL -> new Dimensions(count * 20 + 3, 22);
            case HIDDEN -> new Dimensions(82, 20);
        };
    }

    private static void renderDetailed(
            GuiGraphics graphics,
            Minecraft minecraft,
            List<MealView> meals,
            Dimensions size,
            BeyondFoodHudSettings settings
    ) {
        renderPanel(graphics, size, settings.backgroundOpacity());
        for (int index = 0; index < meals.size(); index++) {
            int rowY = 2 + index * 19;
            if ((index & 1) != 0) {
                graphics.fill(1, rowY - 1, size.width() - 1, rowY + 18,
                        colorWithAlpha(0x16201C, Math.round(settings.backgroundOpacity() * 80.0F)));
            }
            MealView meal = meals.get(index);
            renderFoodIcon(graphics, meal, 2, rowY);
            int cursor = 22;
            if (settings.showTimers()) {
                String timer = meal == null ? "--:--" : formatTimer(meal.remainingTicks());
                drawCentered(graphics, minecraft, timer, cursor, rowY + 5, 32,
                        meal == null ? 0xFF777777 : 0xFFFFFFFF);
                cursor += 35;
            }
            if (settings.showHealth()) {
                renderEffectIcon(graphics, minecraft, MobEffects.HEALTH_BOOST, cursor, rowY + 3);
                String value = meal == null ? "--" : String.format(Locale.ROOT, "+%.1f", meal.healthBonus() / 2.0F);
                graphics.drawString(minecraft.font, value, cursor + 13, rowY + 5,
                        meal == null ? 0xFF777777 : 0xFFF2C879, true);
                cursor += 37;
            }
            if (settings.showRecovery()) {
                renderEffectIcon(graphics, minecraft, MobEffects.REGENERATION, cursor, rowY + 3);
                String value = meal == null ? "--" : String.format(Locale.ROOT, "%.1f/m",
                        meal.regenerationPerMinute() / 2.0F);
                graphics.drawString(minecraft.font, value, cursor + 13, rowY + 5,
                        meal == null ? 0xFF777777 : 0xFF8FE388, true);
            }
        }
    }

    private static void renderCompact(
            GuiGraphics graphics,
            Minecraft minecraft,
            List<MealView> meals,
            Dimensions size,
            BeyondFoodHudSettings settings
    ) {
        renderPanel(graphics, size, settings.backgroundOpacity());
        for (int index = 0; index < meals.size(); index++) {
            int columnX = 2 + index * 36;
            renderFoodIcon(graphics, meals.get(index), columnX + 8, 2);
            if (settings.showTimers()) {
                String timer = meals.get(index) == null ? "--:--" : formatTimer(meals.get(index).remainingTicks());
                drawCentered(graphics, minecraft, timer, columnX, 22, 34,
                        meals.get(index) == null ? 0xFF777777 : 0xFFFFFFFF);
            }
        }
    }

    private static void renderMinimal(
            GuiGraphics graphics,
            Minecraft minecraft,
            List<MealView> meals,
            Dimensions size,
            BeyondFoodHudSettings settings
    ) {
        renderPanel(graphics, size, settings.backgroundOpacity());
        for (int index = 0; index < meals.size(); index++) {
            renderFoodIcon(graphics, meals.get(index), 2 + index * 20, 2);
        }
    }

    private static void renderHiddenPreview(
            GuiGraphics graphics,
            Minecraft minecraft,
            Dimensions size,
            BeyondFoodHudSettings settings
    ) {
        renderPanel(graphics, size, Math.max(0.35F, settings.backgroundOpacity()));
        drawCentered(graphics, minecraft, "HUD hidden", 0, 6, size.width(), 0xFFAAAAAA);
    }

    private static void renderFoodIcon(GuiGraphics graphics, MealView meal, int x, int y) {
        if (meal == null) {
            graphics.setColor(1.0F, 1.0F, 1.0F, 0.35F);
            graphics.blitSprite(EFFECT_BACKGROUND_AMBIENT, x, y, 18, 18);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            return;
        }
        graphics.blitSprite(EFFECT_BACKGROUND, x, y, 18, 18);
        ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(meal.itemId()));
        graphics.renderItem(icon, x + 1, y + 1);
    }

    private static void renderEffectIcon(
            GuiGraphics graphics,
            Minecraft minecraft,
            Holder<MobEffect> effect,
            int x,
            int y
    ) {
        graphics.blitSprite(EFFECT_BACKGROUND, x, y, 12, 12);
        TextureAtlasSprite sprite = minecraft.getMobEffectTextures().get(effect);
        graphics.blit(x + 1, y + 1, 0, 10, 10, sprite);
    }

    private static void renderPanel(GuiGraphics graphics, Dimensions size, float opacity) {
        int outerAlpha = Math.round(opacity * 235.0F);
        int innerAlpha = Math.round(opacity * 170.0F);
        if (outerAlpha <= 0) return;
        graphics.fill(0, 0, size.width(), size.height(), colorWithAlpha(0x080A09, outerAlpha));
        if (size.width() > 2 && size.height() > 2) {
            graphics.fill(1, 1, size.width() - 1, size.height() - 1,
                    colorWithAlpha(0x202622, innerAlpha));
        }
    }

    private static int colorWithAlpha(int rgb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    private static void drawCentered(
            GuiGraphics graphics,
            Minecraft minecraft,
            String text,
            int x,
            int y,
            int width,
            int color
    ) {
        graphics.drawString(minecraft.font, text, x + (width - minecraft.font.width(text)) / 2, y, color, true);
    }

    private static String formatTimer(int ticks) {
        int seconds = Math.max(0, (ticks + 19) / 20);
        if (seconds >= 3600) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
        }
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private static void addFoodTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.getFoodProperties(event.getEntity()) == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        FoodProfile profile;
        if (minecraft.level != null) {
            profile = FoodProfileResolver.resolve(
                    stack,
                    minecraft.level.getRecipeManager(),
                    event.getContext().registries()
            );
        } else {
            profile = FoodProfileResolver.fallback(stack);
        }
        int seconds = profile.durationTicks() / 20;
        event.getToolTip().add(Component.literal(String.format(
                Locale.ROOT,
                "+%.1f hearts | %.1f hearts/min | %d:%02d",
                profile.healthBonus() / 2.0F,
                profile.regenerationPerMinute() / 2.0F,
                seconds / 60,
                seconds % 60
        )).withStyle(ChatFormatting.GOLD));
    }

    record HudLayout(int x, int y, int width, int height) {
        static HudLayout empty() {
            return new HudLayout(0, 0, 0, 0);
        }

        boolean isEmpty() {
            return width <= 0 || height <= 0;
        }

        boolean contains(double mouseX, double mouseY) {
            return !isEmpty() && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record Dimensions(int width, int height) {
    }
}
