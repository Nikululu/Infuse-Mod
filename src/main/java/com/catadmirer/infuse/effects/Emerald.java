package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.ItemUtil;
import com.catadmirer.infuse.util.Ticker;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Emerald: hero of the village, looting on swords, experience theft and multipliers, preserved
 * consumables, an experience share for trusted players, and the ten-hit food/experience lock.
 */
public class Emerald extends InfuseEffect {
    private static final String LOOTING_KEY = "infuse_emerald_looting";
    private static final Map<UUID, Long> LOCKED_UNTIL = new HashMap<>();
    private static boolean granting;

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
        enchantSword(owner, owner.getMainHandItem());
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.HERO_OF_THE_VILLAGE);

        var inventory = owner.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemUtil.removeSpecialEnchant(inventory.getItem(i), LOOTING_KEY, holder(owner, Enchantments.LOOTING));
        }
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        enchantSword(owner, owner.getMainHandItem());
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;

        long duration = Math.max(1, plugin.config().duration(this));
        owner.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE,
            (int) duration * 20, scaledInt(5) - 1, false, false));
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

    private void enchantSword(ServerPlayer owner, ItemStack item) {
        if (!ItemUtil.isSword(item)) return;

        ItemUtil.applySpecialEnchantment(item, LOOTING_KEY,
            holder(owner, Enchantments.LOOTING), scaledInt(plugin.config().emeraldLootingLevel()));
    }

    @Override
    public void onItemHeldChange(ServerPlayer player, ItemStack newItem) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        enchantSword(player, newItem);
    }

    @Override
    public void onDropItem(ServerPlayer player, ItemStack stack) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        ItemUtil.removeSpecialEnchant(stack, LOOTING_KEY, holder(player, Enchantments.LOOTING));
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (!(target instanceof ServerPlayer victim)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;

        stealExperience(attacker, victim);
    }

    /** Moves a slice of the victim's experience over to the attacker. */
    private void stealExperience(ServerPlayer attacker, ServerPlayer victim) {
        int available = victim.totalExperience;
        if (available <= 0) return;

        int perHit = plugin.config().emeraldExpPerHit();
        int taken = Math.min(available, Math.round(perHit * power()));
        if (taken <= 0) return;

        victim.giveExperiencePoints(-taken);

        int gained = Math.round(taken * plugin.config().emeraldExpPercent());
        if (gained <= 0) return;

        grantExperience(attacker, gained);
    }

    /** Grants experience without running the Emerald multiplier again. */
    public static void grantExperience(ServerPlayer player, int amount) {
        if (amount == 0) return;

        granting = true;
        try {
            player.giveExperiencePoints(amount);
        } finally {
            granting = false;
        }
    }

    public static boolean isGranting() {
        return granting;
    }

    /** Applies the Emerald multiplier to an experience gain and shares it with trusted players. */
    @Override
    public int onExperienceGain(ServerPlayer player, int amount) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return amount;
        if (plugin.regions().isEffectBlocked(player, this)) return amount;

        // The ten-hit lock stops the gain completely
        if (isExperienceLocked(player.getUUID())) return 0;

        boolean spark = CooldownManager.isEffectActive(player.getUUID(), "emerald");
        double multiplier = spark
            ? plugin.config().emeraldMultiplierUseEffect()
            : plugin.config().emeraldMultiplierStandard();

        if (spark) {
            int share = (int) (amount * plugin.config().emeraldPercentExpToShare());

            if (share > 0) {
                for (UUID trusted : plugin.trust().getTrusted(player.getUUID())) {
                    ServerPlayer other = plugin.server().getPlayerList().getPlayer(trusted);
                    if (other == null) continue;
                    if (plugin.regions().isEffectBlocked(other, this)) continue;

                    grantExperience(other, share);
                }
            }
        }

        return Math.max(0, (int) Math.round(amount * multiplier * power()));
    }

    @Override
    public void onConsume(ServerPlayer player, ItemStack stack) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        // Infuse potions are never preserved
        if (stack.is(Items.POTION)) return;

        boolean spark = CooldownManager.isEffectActive(player.getUUID(), "emerald");
        double chance = spark
            ? plugin.config().emeraldPreserveConsumablesChanceSpark()
            : plugin.config().emeraldPreserveConsumablesChancePassive();

        chance *= power();
        if (Math.random() > chance) return;

        ItemStack refund = stack.copy();
        refund.setCount(1);
        player.getInventory().add(refund);

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1F, 1F);
    }

    @Override
    public void onTenHitsTaken(ServerPlayer victim, LivingEntity attacker) {
        if (!plugin.data().hasEffect(victim.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;
        if (!(attacker instanceof ServerPlayer target)) return;
        if (plugin.regions().isEffectBlocked(target, this)) return;

        long durationMs = (long) Math.max(1, plugin.config().emeraldLockDurationSeconds() * 1000);
        LOCKED_UNTIL.put(target.getUUID(), System.currentTimeMillis() + durationMs);

        // Keeps the locked player from eating their way back to a full hunger bar
        Ticker.every(20, () -> {
            if (!isExperienceLocked(target.getUUID())) return false;
            if (target.isRemoved()) return false;

            target.getFoodData().setFoodLevel(20);
            return true;
        });
    }

    /** True while the player's experience gain is locked by this effect. */
    public static boolean isExperienceLocked(UUID uuid) {
        Long until = LOCKED_UNTIL.get(uuid);
        if (until == null) return false;

        if (until < System.currentTimeMillis()) {
            LOCKED_UNTIL.remove(uuid);
            return false;
        }

        return true;
    }

    private static net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> holder(
        ServerPlayer player, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key) {
        return player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(key);
    }

    public static void clear(UUID uuid) {
        LOCKED_UNTIL.remove(uuid);
    }
}
