package net.anas.maxenchant;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** One key press puts every good enchantment on the held item. */
public final class MaxEnchant implements ModInitializer {
    public static final String MOD_ID = "maxenchant";

    private static final TagKey<Enchantment> BENEFICIAL = tag("beneficial");
    /** Enchantments that exclude each other in the game, but not here. */
    private static final TagKey<Enchantment> STACKABLE = tag("stackable");

    /** Ids, or * for everything in the tag. Nothing is allowed until the settings file was read. */
    static Set<String> whitelist = Set.of();

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> readWhitelist());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> readWhitelist());
        PayloadTypeRegistry.serverboundPlay().register(EnchantRequest.TYPE, EnchantRequest.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EnchantRequest.TYPE, (request, context) -> {
            if (context.player().isAlive() && !context.player().isSpectator()) {
                context.player().sendOverlayMessage(enchantHeldItem(context.player()));
            }
        });
    }

    /** Servers can narrow the tag down in a file. Without the file everything in the tag is allowed. */
    private static void readWhitelist() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("maxenchant.json");
        try {
            whitelist = Files.notExists(file) ? Set.of("*") : JsonParser.parseString(Files.readString(file)).getAsJsonObject()
                    .getAsJsonArray("whitelist").asList().stream().map(JsonElement::getAsString).collect(Collectors.toSet());
        } catch (Exception e) {
            LoggerFactory.getLogger(MOD_ID).error("Cannot read {}, the list stays as it was", file, e);
        }
    }

    /** Returns what to tell the player. */
    static Component enchantHeldItem(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        ItemStack item = held.is(Items.BOOK) ? held.transmuteCopy(Items.ENCHANTED_BOOK, 1) : held.copyWithCount(1);
        if (!EnchantmentHelper.canStoreEnchantments(item)) {
            return Component.translatable("maxenchant.no_changes");
        }
        List<Holder.Reference<Enchantment>> wanted = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(it -> it.is(BENEFICIAL) && !it.is(EnchantmentTags.CURSE))
                .filter(it -> whitelist.contains("*") || whitelist.contains(it.key().identifier().toString()))
                .filter(it -> item.is(Items.ENCHANTED_BOOK) || it.value().canEnchant(item))
                .sorted(Comparator.comparing(it -> it.key().identifier()))
                .toList();

        var enchantments = new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(item));
        int raised = raise(enchantments, wanted);
        Component message = raised > 0 ? Component.translatable("maxenchant.applied", raised) : swap(enchantments, wanted);
        if (message == null) {
            return Component.translatable("maxenchant.no_changes");
        }
        EnchantmentHelper.setEnchantments(item, enchantments.toImmutable());
        ItemStack rest = held.copyWithCount(held.getCount() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        player.getInventory().placeItemBackInInventory(rest, Prediction.SERVER_ONLY);
        return message;
    }

    private static int raise(ItemEnchantments.Mutable enchantments, Collection<? extends Holder<Enchantment>> wanted) {
        int raised = 0;
        for (var it : wanted) {
            int level = enchantments.getLevel(it);
            int max = it.value().getMaxLevel();
            if (level < max && (level > 0 || enchantments.keySet().stream().noneMatch(other -> exclude(it, other)))) {
                enchantments.set(it, max);
                raised++;
            }
        }
        return raised;
    }

    /**
     * The item is full, but Silk Touch had to stay out because of Fortune: now they change places. Only what the next key
     * press can bring back is taken off.
     * shortcut: goes back and forth between two sets, a third one of a data pack is never reached
     */
    private static Component swap(ItemEnchantments.Mutable enchantments, List<Holder.Reference<Enchantment>> wanted) {
        var in = wanted.stream().filter(it -> enchantments.getLevel(it) == 0)
                .filter(it -> enchantments.keySet().stream().filter(other -> exclude(it, other))
                        .allMatch(other -> wanted.contains(other) && enchantments.getLevel(other) <= other.value().getMaxLevel()))
                .toList();
        if (in.isEmpty()) {
            return null;
        }
        var out = enchantments.keySet().stream().filter(other -> in.stream().anyMatch(it -> exclude(it, other))).toList();
        enchantments.removeIf(out::contains);
        raise(enchantments, in);
        return Component.translatable("maxenchant.swapped", names(in.stream().filter(it -> enchantments.getLevel(it) > 0).toList()), names(out));
    }

    private static boolean exclude(Holder<Enchantment> one, Holder<Enchantment> other) {
        return !Enchantment.areCompatible(one, other) && !(one.is(STACKABLE) && other.is(STACKABLE));
    }

    private static Component names(Collection<? extends Holder<Enchantment>> enchantments) {
        return ComponentUtils.formatList(enchantments.stream().map(it -> it.value().description()).toList(), Component.literal(", "));
    }

    private static TagKey<Enchantment> tag(String name) {
        return TagKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(MOD_ID, name));
    }
}
