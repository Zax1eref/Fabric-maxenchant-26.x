package net.anas.maxenchant;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.Set;
import java.util.stream.Collectors;

import static net.minecraft.world.item.enchantment.Enchantments.*;

public class MaxEnchantTest {
    @GameTest
    public void pressingAgainSwaps(GameTestHelper helper) {
        press(helper, Items.DIAMOND_PICKAXE, "efficiency 5, fortune 3, mending 1, unbreaking 3", "efficiency 5, mending 1, silk_touch 1, unbreaking 3",
                "efficiency 5, fortune 3, mending 1, unbreaking 3");
        press(helper, Items.TRIDENT, "channeling 1, impaling 5, loyalty 3, mending 1, unbreaking 3", "impaling 5, mending 1, riptide 3, unbreaking 3",
                "channeling 1, impaling 5, loyalty 3, mending 1, unbreaking 3");
        helper.succeed();
    }

    @GameTest
    public void whatExcludesEachOtherStacks(GameTestHelper helper) {
        String helmet = "aqua_affinity 1, blast_protection 4, fire_protection 4, mending 1, projectile_protection 4, protection 4, respiration 3, thorns 3, unbreaking 3";
        press(helper, Items.DIAMOND_HELMET, helmet, helmet);
        press(helper, Items.DIAMOND_BOOTS, "blast_protection 4, depth_strider 3, feather_falling 4, fire_protection 4, frost_walker 2, mending 1, projectile_protection 4, protection 4, soul_speed 3, thorns 3, unbreaking 3");
        press(helper, Items.BOW, "flame 1, infinity 1, mending 1, power 5, punch 2, unbreaking 3");
        press(helper, Items.CROSSBOW, "mending 1, multishot 1, piercing 4, quick_charge 3, unbreaking 3");
        press(helper, Items.MACE, "bane_of_arthropods 5, breach 4, density 5, fire_aspect 2, mending 1, smite 5, unbreaking 3, wind_burst 3");
        press(helper, Items.DIRT, "");
        press(helper, Items.AIR, "");
        helper.succeed();
    }

    @GameTest
    public void whatIsThereStays(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MaxEnchant.whitelist = Set.of("*");
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        enchant(helper, pick, SILK_TOUCH, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        MaxEnchant.enchantHeldItem(player);
        equal(helper, read(player), "efficiency 5, mending 1, silk_touch 1, unbreaking 3");

        // a level that this mod cannot give back is not taken away
        enchant(helper, pick = new ItemStack(Items.IRON_PICKAXE), FORTUNE, 10);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        MaxEnchant.enchantHeldItem(player);
        MaxEnchant.enchantHeldItem(player);
        equal(helper, read(player), "efficiency 5, fortune 10, mending 1, unbreaking 3");
        done(helper, player);
    }

    @GameTest
    public void oneBookOfAPile(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MaxEnchant.whitelist = Set.of("*");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOOK, 5));
        MaxEnchant.enchantHeldItem(player);
        equal(helper, player.getMainHandItem().getItem(), Items.ENCHANTED_BOOK);
        equal(helper, player.getMainHandItem().getCount(), 1);
        equal(helper, EnchantmentHelper.getEnchantmentsForCrafting(player.getMainHandItem()).size(), 39); // all 41 but Silk Touch and Riptide
        equal(helper, player.getInventory().countItem(Items.BOOK), 4);
        done(helper, player);
    }

    private static void press(GameTestHelper helper, Item item, String... results) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MaxEnchant.whitelist = Set.of("*");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        for (String result : results) {
            MaxEnchant.enchantHeldItem(player);
            equal(helper, read(player), result);
        }
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void enchant(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> enchantment, int level) {
        stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), level);
    }

    private static String read(ServerPlayer player) {
        return EnchantmentHelper.getEnchantmentsForCrafting(player.getMainHandItem()).entrySet().stream()
                .map(it -> it.getKey().unwrapKey().orElseThrow().identifier().getPath() + " " + it.getIntValue()).sorted().collect(Collectors.joining(", "));
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void equal(GameTestHelper helper, Object found, Object wanted) {
        if (!found.equals(wanted)) {
            throw helper.assertionException(Component.literal("found " + found + ", wanted " + wanted));
        }
    }
}
