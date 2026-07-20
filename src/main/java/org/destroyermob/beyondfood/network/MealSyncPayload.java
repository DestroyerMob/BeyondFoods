package org.destroyermob.beyondfood.network;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.destroyermob.beyondfood.BeyondFood;
import org.destroyermob.beyondfood.food.FoodRole;

public record MealSyncPayload(List<MealView> meals) implements CustomPacketPayload {
    public static final Type<MealSyncPayload> TYPE = new Type<>(BeyondFood.id("meal_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MealSyncPayload> STREAM_CODEC =
            StreamCodec.ofMember(MealSyncPayload::write, MealSyncPayload::read);

    public MealSyncPayload {
        meals = List.copyOf(meals);
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(meals.size());
        for (MealView meal : meals) {
            buffer.writeResourceLocation(meal.itemId());
            buffer.writeFloat(meal.healthBonus());
            buffer.writeFloat(meal.regenerationPerMinute());
            buffer.writeVarInt(meal.remainingTicks());
            buffer.writeVarInt(meal.totalTicks());
            buffer.writeEnum(meal.role());
            writeIds(buffer, meal.reactions());
            writeIds(buffer, meal.boonEffects());
        }
    }

    private static MealSyncPayload read(RegistryFriendlyByteBuf buffer) {
        int size = Math.min(3, buffer.readVarInt());
        List<MealView> meals = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            meals.add(new MealView(
                    buffer.readResourceLocation(),
                    buffer.readFloat(),
                    buffer.readFloat(),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readEnum(FoodRole.class),
                    readIds(buffer),
                    readIds(buffer)
            ));
        }
        return new MealSyncPayload(meals);
    }

    private static void writeIds(RegistryFriendlyByteBuf buffer, List<net.minecraft.resources.ResourceLocation> ids) {
        buffer.writeVarInt(ids.size());
        ids.forEach(buffer::writeResourceLocation);
    }

    private static List<net.minecraft.resources.ResourceLocation> readIds(RegistryFriendlyByteBuf buffer) {
        int encodedSize = buffer.readVarInt();
        List<net.minecraft.resources.ResourceLocation> ids = new ArrayList<>(Math.min(16, encodedSize));
        for (int index = 0; index < encodedSize; index++) {
            net.minecraft.resources.ResourceLocation id = buffer.readResourceLocation();
            if (index < 16) ids.add(id);
        }
        return ids;
    }

    @Override
    public Type<MealSyncPayload> type() {
        return TYPE;
    }
}
