package org.destroyermob.beyondfood.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.destroyermob.beyondfood.BeyondFood;

public record DiscardMealPayload(int slotIndex) implements CustomPacketPayload {
    public static final Type<DiscardMealPayload> TYPE = new Type<>(BeyondFood.id("discard_meal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DiscardMealPayload> STREAM_CODEC =
            StreamCodec.ofMember(DiscardMealPayload::write, DiscardMealPayload::read);

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(slotIndex);
    }

    private static DiscardMealPayload read(RegistryFriendlyByteBuf buffer) {
        return new DiscardMealPayload(buffer.readVarInt());
    }

    @Override
    public Type<DiscardMealPayload> type() {
        return TYPE;
    }
}
