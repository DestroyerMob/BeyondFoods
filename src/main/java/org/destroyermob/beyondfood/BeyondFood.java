package org.destroyermob.beyondfood;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.destroyermob.beyondfood.client.BeyondFoodClient;
import org.destroyermob.beyondfood.food.FoodCommands;
import org.destroyermob.beyondfood.food.CulinaryAlchemy;
import org.destroyermob.beyondfood.food.FoodProfileResolver;
import org.destroyermob.beyondfood.food.FoodSystem;
import org.destroyermob.beyondfood.network.ModNetworking;
import org.slf4j.Logger;

@Mod(BeyondFood.MOD_ID)
public final class BeyondFood {
    public static final String MOD_ID = "beyondfood";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BeyondFood(IEventBus modEventBus) {
        ModNetworking.register(modEventBus);

        NeoForge.EVENT_BUS.addListener(this::addReloadListeners);
        NeoForge.EVENT_BUS.addListener(FoodSystem::onFoodStarted);
        NeoForge.EVENT_BUS.addListener(FoodSystem::onFoodFinished);
        NeoForge.EVENT_BUS.addListener(FoodSystem::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(FoodSystem::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(FoodSystem::onPlayerLogin);
        NeoForge.EVENT_BUS.addListener(FoodSystem::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(FoodCommands::register);

        if (FMLEnvironment.dist.isClient()) {
            BeyondFoodClient.register(modEventBus);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void addReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new CulinaryAlchemy.ReloadListener());
        event.addListener(new FoodProfileResolver.ReloadListener());
    }
}
