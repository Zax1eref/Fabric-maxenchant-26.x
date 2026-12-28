package net.anas.maxenchant;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** The key was pressed. What happens then is up to the server. */
public record EnchantRequest() implements CustomPacketPayload {
    public static final Type<EnchantRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MaxEnchant.MOD_ID, "enchant_held_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EnchantRequest> CODEC = StreamCodec.unit(new EnchantRequest());

    @Override
    public Type<EnchantRequest> type() {
        return TYPE;
    }
}
