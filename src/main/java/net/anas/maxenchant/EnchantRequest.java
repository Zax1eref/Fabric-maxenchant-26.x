package net.anas.maxenchant;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record EnchantRequest() implements CustomPacketPayload {
    public static final EnchantRequest INSTANCE = new EnchantRequest();
    public static final Type<EnchantRequest> TYPE = new Type<>(MaxEnchant.id("enchant_held_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EnchantRequest> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<EnchantRequest> type() {
        return TYPE;
    }
}
