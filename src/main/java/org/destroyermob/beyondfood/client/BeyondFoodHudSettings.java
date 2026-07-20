package org.destroyermob.beyondfood.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.Mth;
import net.neoforged.fml.loading.FMLPaths;
import org.destroyermob.beyondfood.BeyondFood;

public final class BeyondFoodHudSettings {
    public static final int SCREEN_MARGIN = 6;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final float[] SCALES = {0.75F, 1.0F, 1.25F, 1.5F};
    private static final float[] OPACITIES = {0.0F, 0.35F, 0.65F, 0.9F};
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("beyondfood-hud.json");
    private static BeyondFoodHudSettings instance = load();

    private HudDisplayProfile profile = HudDisplayProfile.DETAILED;
    private float positionX = 1.0F;
    private float positionY = 1.0F;
    private float scale = 1.0F;
    private float backgroundOpacity = 0.65F;
    private boolean showTimers = true;
    private boolean showHealth = true;
    private boolean showRecovery = true;
    private boolean showEmptySlots = false;

    public static BeyondFoodHudSettings get() {
        return instance;
    }

    public HudDisplayProfile profile() {
        return profile;
    }

    public float positionX() {
        return positionX;
    }

    public float positionY() {
        return positionY;
    }

    public float scale() {
        return scale;
    }

    public float backgroundOpacity() {
        return backgroundOpacity;
    }

    public boolean showTimers() {
        return showTimers;
    }

    public boolean showHealth() {
        return showHealth;
    }

    public boolean showRecovery() {
        return showRecovery;
    }

    public boolean showEmptySlots() {
        return showEmptySlots;
    }

    public void cycleProfile() {
        profile = profile.next();
    }

    public void cycleScale() {
        scale = nextValue(SCALES, scale);
    }

    public void cycleOpacity() {
        backgroundOpacity = nextValue(OPACITIES, backgroundOpacity);
    }

    public void toggleTimers() {
        showTimers = !showTimers;
    }

    public void cycleEffects() {
        if (showHealth && showRecovery) {
            showRecovery = false;
        } else if (showHealth) {
            showHealth = false;
            showRecovery = true;
        } else if (showRecovery) {
            showHealth = false;
            showRecovery = false;
        } else {
            showHealth = true;
            showRecovery = true;
        }
    }

    public String statsModeTranslationKey() {
        if (showHealth && showRecovery) return "screen.beyondfood.hud.stats.both";
        if (showHealth) return "screen.beyondfood.hud.stats.health";
        if (showRecovery) return "screen.beyondfood.hud.stats.recovery";
        return "screen.beyondfood.hud.stats.off";
    }

    public void toggleEmptySlots() {
        showEmptySlots = !showEmptySlots;
    }

    public void resetPosition() {
        positionX = 1.0F;
        positionY = 1.0F;
    }

    public void setPositionFromPixels(int x, int y, int screenWidth, int screenHeight, int hudWidth, int hudHeight) {
        int availableX = Math.max(1, screenWidth - hudWidth - SCREEN_MARGIN * 2);
        int availableY = Math.max(1, screenHeight - hudHeight - SCREEN_MARGIN * 2);
        positionX = Mth.clamp((float) (x - SCREEN_MARGIN) / availableX, 0.0F, 1.0F);
        positionY = Mth.clamp((float) (y - SCREEN_MARGIN) / availableY, 0.0F, 1.0F);
    }

    public int screenX(int screenWidth, int hudWidth) {
        int available = Math.max(0, screenWidth - hudWidth - SCREEN_MARGIN * 2);
        return SCREEN_MARGIN + Math.round(available * positionX);
    }

    public int screenY(int screenHeight, int hudHeight) {
        int available = Math.max(0, screenHeight - hudHeight - SCREEN_MARGIN * 2);
        return SCREEN_MARGIN + Math.round(available * positionY);
    }

    public void save() {
        normalize();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this) + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            BeyondFood.LOGGER.warn("Could not save Beyond Food HUD settings to {}", CONFIG_PATH, exception);
        }
    }

    private static BeyondFoodHudSettings load() {
        if (!Files.isRegularFile(CONFIG_PATH)) {
            return new BeyondFoodHudSettings();
        }
        try {
            BeyondFoodHudSettings loaded = GSON.fromJson(Files.readString(CONFIG_PATH, StandardCharsets.UTF_8), BeyondFoodHudSettings.class);
            if (loaded != null) {
                loaded.normalize();
                return loaded;
            }
        } catch (RuntimeException | IOException exception) {
            BeyondFood.LOGGER.warn("Could not load Beyond Food HUD settings from {}; using defaults", CONFIG_PATH, exception);
        }
        return new BeyondFoodHudSettings();
    }

    private void normalize() {
        if (profile == null) profile = HudDisplayProfile.DETAILED;
        positionX = Mth.clamp(positionX, 0.0F, 1.0F);
        positionY = Mth.clamp(positionY, 0.0F, 1.0F);
        scale = Mth.clamp(scale, 0.5F, 2.0F);
        backgroundOpacity = Mth.clamp(backgroundOpacity, 0.0F, 1.0F);
    }

    private static float nextValue(float[] values, float current) {
        for (float value : values) {
            if (value > current + 0.01F) return value;
        }
        return values[0];
    }
}
