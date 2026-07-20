package org.destroyermob.beyondfood.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.destroyermob.beyondfood.BeyondFood;

public record ProfileResponsePayload(ProfileView profile) implements CustomPacketPayload {
    public static final Type<ProfileResponsePayload> TYPE = new Type<>(BeyondFood.id("profile_response"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ProfileResponsePayload> STREAM_CODEC =
            StreamCodec.ofMember(ProfileResponsePayload::write, ProfileResponsePayload::read);

    private void write(RegistryFriendlyByteBuf buffer) {
        profile.write(buffer);
    }

    private static ProfileResponsePayload read(RegistryFriendlyByteBuf buffer) {
        return new ProfileResponsePayload(ProfileView.read(buffer));
    }

    @Override
    public Type<ProfileResponsePayload> type() {
        return TYPE;
    }
}
