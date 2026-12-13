package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.events.DamageContext;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.ItemUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/** Strength: bonus damage scaling with missing health, shield disabling and piercing arrows. */
public class Strength extends InfuseEffect {
    public Strength() {
        this(false);
    }

    public Strength(boolean augmented) {
        super("strength", EffectConstants.Id.STRENGTH, augmented,
            EffectConstants.PotionColor.STRENGTH, EffectConstants.RitualColor.STRENGTH,
            EffectConstants.Background.STRENGTH);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        startSpark(owner, slot);
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Strength();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Strength(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_STRENGTH_NAME : Message.MessageType.STRENGTH_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_STRENGTH_LORE : Message.MessageType.STRENGTH_LORE);
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        // Missing-health damage bonus
        double maxHealth = attacker.getMaxHealth();
        ctx.addDamage((maxHealth - attacker.getHealth()) * 0.3 * power());

        // Spark auto-crit
        if (!ctx.critical()
            && com.catadmirer.infuse.managers.CooldownManager.isEffectActive(attacker.getUUID(), "strength")
            && !plugin.regions().isEffectBlocked(target instanceof ServerPlayer p ? p : attacker, this)) {
            ctx.multiplyDamage(1 + 0.5 * power());
            attacker.crit(target);
        }

        // Non-player targets take double damage
        if (!(target instanceof Player)) {
            ctx.multiplyDamage(1 + power());
        }
    }

    @Override
    public void onBowShoot(ServerPlayer player, AbstractArrow arrow, float velocity) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        // Strength users shoot piercing arrows
        ((com.catadmirer.infuse.mixin.AbstractArrowInvoker) arrow).infuse$setPierceLevel((byte) 1);
    }

    /** Strength users disable shields with axes. */
    public static boolean shouldDisableShield(ServerPlayer attacker) {
        InfuseEffect strength = getEffect(net.minecraft.resources.Identifier.parse("infuse:strength"));
        if (strength == null) return false;

        return com.catadmirer.infuse.Infuse.getInstance().data().hasEffect(attacker.getUUID(), strength)
            && ItemUtil.isAxe(attacker.getMainHandItem());
    }

}
