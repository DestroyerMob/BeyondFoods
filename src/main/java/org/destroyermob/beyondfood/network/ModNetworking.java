package org.destroyermob.beyondfood.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.destroyermob.beyondfood.client.BeyondFoodClient;
import org.destroyermob.beyondfood.food.PlayerMealState;

public final class ModNetworking {
    private static final String NETWORK_VERSION = "1";

    private ModNetworking() {
    }

    public static void register(IEventBus eventBus) {
        eventBus.addListener(ModNetworking::registerPayloadHandlers);
    }

    public static void sync(ServerPlayer player, PlayerMealState state) {
        PacketDistributor.sendToPlayer(player, new MealSyncPayload(state.views()));
    }

    private static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION).optional();
        registrar.playToClient(MealSyncPayload.TYPE, MealSyncPayload.STREAM_CODEC, ModNetworking::handleMealSync);
    }

    private static void handleMealSync(MealSyncPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            context.enqueueWork(() -> BeyondFoodClient.updateMeals(payload.meals()));
        }
    }
}
