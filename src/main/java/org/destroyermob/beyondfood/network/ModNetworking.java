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
import org.destroyermob.beyondfood.food.FoodSystem;

public final class ModNetworking {
    private static final String NETWORK_VERSION = "4";

    private ModNetworking() {
    }

    public static void register(IEventBus eventBus) {
        eventBus.addListener(ModNetworking::registerPayloadHandlers);
    }

    public static void sync(ServerPlayer player, PlayerMealState state) {
        PacketDistributor.sendToPlayer(player, new MealSyncPayload(state.views()));
    }

    public static void requestProfile(net.minecraft.world.item.ItemStack stack) {
        PacketDistributor.sendToServer(new ProfileRequestPayload(stack));
    }

    public static void discardMeal(int slotIndex) {
        PacketDistributor.sendToServer(new DiscardMealPayload(slotIndex));
    }

    private static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION).optional();
        registrar.playToClient(MealSyncPayload.TYPE, MealSyncPayload.STREAM_CODEC, ModNetworking::handleMealSync);
        registrar.playToClient(ProfileResponsePayload.TYPE, ProfileResponsePayload.STREAM_CODEC,
                ModNetworking::handleProfileResponse);
        registrar.playToServer(ProfileRequestPayload.TYPE, ProfileRequestPayload.STREAM_CODEC,
                ModNetworking::handleProfileRequest);
        registrar.playToServer(DiscardMealPayload.TYPE, DiscardMealPayload.STREAM_CODEC,
                ModNetworking::handleDiscardMeal);
    }

    private static void handleMealSync(MealSyncPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            context.enqueueWork(() -> BeyondFoodClient.updateMeals(payload.meals()));
        }
    }

    private static void handleProfileResponse(ProfileResponsePayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist.isClient()) {
            context.enqueueWork(() -> BeyondFoodClient.updateProfile(payload.profile()));
        }
    }

    private static void handleProfileRequest(ProfileRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && !payload.stack().isEmpty()) {
                PacketDistributor.sendToPlayer(player, new ProfileResponsePayload(
                        ProfileView.from(
                                FoodSystem.inspect(player, payload.stack()),
                                payload.stack(),
                                FoodSystem.varietyBonusAvailable(
                                        player,
                                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
                                                payload.stack().getItem()
                                        )
                                )
                        )));
            }
        });
    }

    private static void handleDiscardMeal(DiscardMealPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                FoodSystem.discard(player, payload.slotIndex());
            }
        });
    }
}
