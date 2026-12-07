package net.anas.maxenchant.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.anas.maxenchant.EnchantRequest;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

public class MaxEnchantClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping enchant = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.maxenchant.enchant", InputConstants.KEY_J, KeyMapping.Category.GAMEPLAY),
                KeyMappingContext.IN_GAME);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (enchant.consumeClick()) {
                if (client.player == null || client.getConnection() == null) return;
                if (ClientPlayNetworking.canSend(EnchantRequest.TYPE)) {
                    ClientPlayNetworking.send(EnchantRequest.INSTANCE);
                } else {
                    client.player.sendOverlayMessage(Component.translatable("message.maxenchant.unsupported"));
                }
            }
        });
    }
}
