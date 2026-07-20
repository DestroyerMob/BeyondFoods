package org.destroyermob.beyondfood.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import org.destroyermob.beyondfood.BeyondFood;

public record ProfileRequestPayload(ItemStack stack) implements CustomPacketPayload {
    public static final Type<ProfileRequestPayload> TYPE = new Type<>(BeyondFood.id("profile_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ProfileRequestPayload> STREAM_CODEC =
            StreamCodec.ofMember(ProfileRequestPayload::write, ProfileRequestPayload::read);

    public ProfileRequestPayload {
        stack = stack.copyWithCount(1);
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, stack);
    }

    private static ProfileRequestPayload read(RegistryFriendlyByteBuf buffer) {
        return new ProfileRequestPayload(ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer));
    }

    @Override
    public Type<ProfileRequestPayload> type() {
        return TYPE;
    }
}
