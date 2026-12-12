package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.ItemUtil;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.player.Player;

/** Emerald: hero of the village, looting, experience theft and an experience lock on ten hits. */
public class Emerald extends InfuseEffect {
    private static final String LOOTING_KEY = "infuse_emerald_looting";
    private static final Map<UUID, Integer> lockedTicks = new HashMap<>();

    public Emerald() {
        this(false);
    }

    public Emerald(boolean augmented) {
        super("emerald", EffectConstants.Id.EMERALD, augmented,
            EffectConstants.PotionColor.EMERALD, EffectConstants.RitualColor.EMERALD,
            EffectConstants.Background.EMERALD);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        owner.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, -1, 0, false, false));

        ItemStack mainHand = owner.getMainHandItem();
        if (ItemUtil.isSword(mainHand)) {
            ItemUtil.applySpecialEnchantment(mainHand, LOOTING_KEY,
                holder(owner, Enchantments.LOOTING), scaledInt(plugin.config().emeraldLootingLevel()));
        }
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.HERO_OF_THE_VILLAGE);
        lockedTicks.remove(owner.getUUID());

        var inventory = owner.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemUtil.removeSpecialEnchant(inventory.getItem(i), LOOTING_KEY, holder(owner, Enchantments.LOOTING));
        }
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        Integer ticks = lockedTicks.get(owner.getUUID());
        if (ticks != null) {
            if (ticks <= 0) {
                lockedTicks.remove(owner.getUUID());
            } else {
                lockedTicks.put(owner.getUUID(), ticks - 20);
                owner.getFoodData().setFoodLevel(20);
            }
        }

        ItemStack mainHand = owner.getMainHandItem();
        if (ItemUtil.isSword(mainHand)) {
            ItemUtil.applySpecialEnchantment(mainHand, LOOTING_KEY,
                holder(owner, Enchantments.LOOTING), scaledInt(plugin.config().emeraldLootingLevel()));
        }
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;

        long duration = Math.max(1, plugin.config().duration(this));
        owner.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, (int) duration * 20, 4, false, false));
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Emerald();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Emerald(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_EMERALD_NAME : Message.MessageType.EMERALD_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_EMERALD_LORE : Message.MessageType.EMERALD_LORE);
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        consumeStolenExperience(attacker, target);
    }

    /** Moves experience from the victim to the attacker. */
    public void consumeStolenExperience(ServerPlayer attacker, LivingEntity target) {
        if (!(target instanceof Player victim)) return;

        int available = victim.totalExperience;
        if (available <= 0) return;

        int fixed = plugin.config().emeraldExpPerHit();
        float percent = plugin.config().emeraldExpPercent();
        int stolen = Math.min(available, Math.max(0, (int) ((available * percent + fixed) * power())));
        if (stolen <= 0) return;

        victim.giveExperiencePoints(-stolen);

        int share = (int) (stolen * plugin.config().emeraldPercentExpToShare());
        attacker.giveExperiencePoints(Math.max(1, share));
    }
    @Override
    public void onTenHitsTaken(ServerPlayer victim, LivingEntity attacker) {
        if (!plugin.data().hasEffect(victim.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;

        int ticks = (int) Math.max(1, plugin.config().emeraldLockDurationSeconds() * 20);
        lockedTicks.put(attacker.getUUID(), ticks);
    }

    @Override
    public void onItemHeldChange(ServerPlayer player, ItemStack newItem) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (!ItemUtil.isSword(newItem)) return;

        ItemUtil.applySpecialEnchantment(newItem, LOOTING_KEY,
            holder(player, Enchantments.LOOTING), scaledInt(plugin.config().emeraldLootingLevel()));
    }

    @Override
    public void onDropItem(ServerPlayer player, ItemStack stack) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        ItemUtil.removeSpecialEnchant(stack, LOOTING_KEY, holder(player, Enchantments.LOOTING));
    }

    /** True while the victim's experience gain is locked by this effect. */
    public static boolean isExperienceLocked(UUID uuid) {
        return lockedTicks.containsKey(uuid);
    }

    private static net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> holder(
        ServerPlayer player, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key) {
        return player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(key);
    }

    public static void clear(UUID uuid) {
        lockedTicks.remove(uuid);
    }
}
