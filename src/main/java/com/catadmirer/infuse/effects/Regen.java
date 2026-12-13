package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Regen: permanent regeneration, extra healing on hit, saturation and always-edible food. */
public class Regen extends InfuseEffect {
    public Regen() {
        this(false);
    }

    public Regen(boolean augmented) {
        super("regen", EffectConstants.Id.REGEN, augmented,
            EffectConstants.PotionColor.REGEN, EffectConstants.RitualColor.REGEN,
            EffectConstants.Background.REGEN);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, -1, 0, false, false));
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.REGENERATION);
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        // Keeps the hunger bar full, equivalent to the original food-level cancelling listener
        if (owner.getFoodData().getFoodLevel() < 20) {
            owner.getFoodData().setFoodLevel(20);
        }
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        startSpark(owner, slot);
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Regen();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Regen(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_REGEN_NAME : Message.MessageType.REGEN_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_REGEN_LORE : Message.MessageType.REGEN_LORE);
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        // Regeneration II on every hit, shorter-lived for the weaker regular potion
        int duration = augmented ? 60 : 30;
        attacker.addEffect(new MobEffectInstance(MobEffects.REGENERATION, duration, 1, false, false));

        // Spark: heal trusted players nearby
        if (!com.catadmirer.infuse.managers.CooldownManager.isEffectActive(attacker.getUUID(), "regen")) return;

        double radius = plugin.config().regenSparkHealTrustedRadius();
        float heal = (float) (ctx.damage() / 2);

        for (ServerPlayer other : attacker.level().getEntitiesOfClass(ServerPlayer.class, attacker.getBoundingBox().inflate(radius))) {
            if (other == attacker) continue;
            if (!plugin.trust().isMutuallyTrusted(attacker.getUUID(), other.getUUID())) continue;
            if (plugin.regions().isEffectBlocked(other, this)) continue;

            other.heal(heal);
        }
    }

    @Override
    public void onConsume(ServerPlayer player, ItemStack stack) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        player.getFoodData().setSaturation(player.getFoodData().getSaturationLevel() + 6 * power());
    }

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (!(target instanceof ServerPlayer victim)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;

        victim.getFoodData().setFoodLevel(Math.max(0, victim.getFoodData().getFoodLevel() - 2));
    }
}
