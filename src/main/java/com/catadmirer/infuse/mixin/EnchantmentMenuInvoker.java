package com.catadmirer.infuse.mixin;

import java.util.List;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Gives access to the private enchantment roll of the enchanting table. */
@Mixin(EnchantmentMenu.class)
public interface EnchantmentMenuInvoker {
    @Invoker("getEnchantmentList")
    List<EnchantmentInstance> infuse$getEnchantmentList(HolderGetter.Provider provider, ItemStack stack, int slot, int cost);
}
