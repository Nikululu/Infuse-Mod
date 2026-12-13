package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.ItemUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/** Haste: permanent mining enchantments on the held tool plus a temporary haste burst. */
public class Haste extends InfuseEffect {
    private static final String FORTUNE_KEY = "infuse_haste_fortune";
    private static final String EFFICIENCY_KEY = "infuse_haste_efficiency";
    private static final String UNBREAKING_KEY = "infuse_haste_unbreaking";

    public Haste() {
        this(false);
    }

    public Haste(boolean augmented) {
        super("haste", EffectConstants.Id.HASTE, augmented,
            EffectConstants.PotionColor.HASTE, EffectConstants.RitualColor.HASTE,
            EffectConstants.Background.HASTE);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        // Take the borrowed enchantments off every item the owner carries
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            stripTool(owner.getInventory().getItem(i));
        }

        owner.getInventory().setChanged();
        owner.containerMenu.broadcastChanges();
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        enchantIfTool(owner, owner.getMainHandItem());
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;

        owner.addEffect(new MobEffectInstance(MobEffects.HASTE, 20 * 15, scaledInt(3) - 1, false, true));
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Haste();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Haste(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_HASTE_NAME : Message.MessageType.HASTE_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_HASTE_LORE : Message.MessageType.HASTE_LORE);
    }

    @Override
    public void onItemHeldChange(ServerPlayer player, ItemStack newItem) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        enchantIfTool(player, newItem);
    }

    @Override
    public void onDropItem(ServerPlayer player, ItemStack stack) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        stripTool(stack);
    }

    private void enchantIfTool(ServerPlayer owner, ItemStack item) {
        if (item.isEmpty() || !ItemUtil.isTool(item)) return;

        ItemUtil.applySpecialEnchantment(item, FORTUNE_KEY, holder(Enchantments.FORTUNE, owner), scaledInt(plugin.config().hasteFortuneLevel()));
        ItemUtil.applySpecialEnchantment(item, EFFICIENCY_KEY, holder(Enchantments.EFFICIENCY, owner), scaledInt(plugin.config().hasteEfficiencyLevel()));
        ItemUtil.applySpecialEnchantment(item, UNBREAKING_KEY, holder(Enchantments.UNBREAKING, owner), scaledInt(plugin.config().hasteUnbreakingLevel()));
    }

    /** Removes the enchantments this effect added from an item. */
    public static void stripTool(ItemStack item) {
        if (item == null || item.isEmpty()) return;

        var registryAccess = com.catadmirer.infuse.Infuse.getInstance().server().registryAccess();

        ItemUtil.removeSpecialEnchant(item, EFFICIENCY_KEY, registryAccess.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY));
        ItemUtil.removeSpecialEnchant(item, FORTUNE_KEY, registryAccess.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE));
        ItemUtil.removeSpecialEnchant(item, UNBREAKING_KEY, registryAccess.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING));
    }

    private static net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> holder(
        net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key, ServerPlayer player) {
        return player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(key);
    }
}
