package com.catadmirer.infuse.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Item helpers replacing the Bukkit tag/enchantment utilities. */
public final class ItemUtil {
    private ItemUtil() {
    }

    public static boolean isSword(ItemStack item) {
        return item != null && item.is(ItemTags.SWORDS);
    }

    public static boolean isPickaxe(ItemStack item) {
        return item != null && item.is(ItemTags.PICKAXES);
    }

    public static boolean isAxe(ItemStack item) {
        return item != null && item.is(ItemTags.AXES);
    }

    public static boolean isShovel(ItemStack item) {
        return item != null && item.is(ItemTags.SHOVELS);
    }

    public static boolean isHoe(ItemStack item) {
        return item != null && item.is(ItemTags.HOES);
    }

    public static boolean isTool(ItemStack item) {
        return isPickaxe(item) || isAxe(item) || isShovel(item) || isHoe(item);
    }

    /**
     * Applies an enchantment and remembers the level that was previously on the item so it can be
     * restored by {@link #removeSpecialEnchant(ItemStack, String, net.minecraft.core.Holder)}.
     */
    public static void applySpecialEnchantment(ItemStack item, String key, net.minecraft.core.Holder<Enchantment> enchantment, int newLevel) {
        CustomData data = item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (data.copyTag().contains(key)) return;

        int currentLevel = item.getEnchantments().getLevel(enchantment);
        if (currentLevel >= newLevel) return;

        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.putInt(key, currentLevel));

        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(item.getEnchantments());
        mutable.set(enchantment, newLevel);
        item.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
    }

    public static void removeSpecialEnchant(ItemStack item, String key, net.minecraft.core.Holder<Enchantment> enchantment) {
        CustomData data = item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (!data.copyTag().contains(key)) return;

        int oldLevel = data.copyTag().getInt(key).orElse(0);

        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.remove(key));

        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(item.getEnchantments());
        mutable.set(enchantment, oldLevel);
        item.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
    }
}
