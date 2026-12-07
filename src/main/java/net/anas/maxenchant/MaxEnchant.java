package net.anas.maxenchant;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.Set;

public class MaxEnchant implements ModInitializer {
	public static final String MOD_ID = "maxenchant";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> WhitelistConfig.reload());
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
			if (success) WhitelistConfig.reload();
		});
		PayloadTypeRegistry.serverboundPlay().register(EnchantRequest.TYPE, EnchantRequest.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(EnchantRequest.TYPE, (request, context) -> {
			ServerPlayer player = context.player();
			if (!player.isAlive() || player.isSpectator()) return;
			int changed = enchantHeldItem(player);
			Component message = switch (changed) {
				case -1 -> Component.translatable("maxenchant.need_space");
				case 0 -> Component.translatable("maxenchant.no_changes");
				default -> Component.translatable("maxenchant.applied", changed);
			};
			player.sendOverlayMessage(message);
		});
	}

	// Returns the number of enchantments changed, or -1 if the rest of the stack needs a slot.
	public static int enchantHeldItem(ServerPlayer player) {
		ItemStack held = player.getMainHandItem();
		if (held.isEmpty() || player.isSpectator() || !player.isAlive()) return 0;

		boolean plainBook = held.is(Items.BOOK);
		boolean book = plainBook || held.is(Items.ENCHANTED_BOOK);
		ItemStack result = plainBook ? held.transmuteCopy(Items.ENCHANTED_BOOK, 1) : held;
		if (!EnchantmentHelper.canStoreEnchantments(result)) return 0;

		var registry = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		var preferred = player.getRandom().nextBoolean() ? Enchantments.SILK_TOUCH : Enchantments.FORTUNE;
		var candidates = registry.listElements()
				.filter(entry -> WhitelistConfig.allows(entry.key().identifier()))
				.filter(entry -> book || entry.value().canEnchant(held))
				.sorted(Comparator.comparing((Holder.Reference<Enchantment> entry) -> !entry.is(preferred))
						.thenComparing(entry -> entry.key().identifier()))
				.toList();

		var selected = new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(result));
		int changed = 0;
		for (var candidate : candidates) {
			int current = selected.getLevel(candidate);
			int max = candidate.value().getMaxLevel();
			if (current >= max || (current == 0 && !canCombine(candidate, selected.keySet()))) continue;
			selected.upgrade(candidate, max);
			changed++;
		}
		if (changed == 0) return 0;

		if (held.getCount() > 1) {
			int slot = player.getInventory().getFreeSlot();
			if (slot < 0) return -1;
			if (!plainBook) result = held.copyWithCount(1);
			player.getInventory().setItem(slot, held.copyWithCount(held.getCount() - 1));
		}
		EnchantmentHelper.setEnchantments(result, selected.toImmutable());
		if (result != held) player.setItemInHand(InteractionHand.MAIN_HAND, result);
		return changed;
	}

	private static boolean canCombine(Holder<Enchantment> candidate, Set<Holder<Enchantment>> existing) {
		for (var other : existing) {
			if (!Enchantment.areCompatible(candidate, other)
					|| (candidate.is(Enchantments.SILK_TOUCH) && other.is(Enchantments.FORTUNE))
					|| (candidate.is(Enchantments.FORTUNE) && other.is(Enchantments.SILK_TOUCH))) return false;
		}
		return true;
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
