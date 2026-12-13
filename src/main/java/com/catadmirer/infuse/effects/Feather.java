package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Feather: levitation launch, ground-slam landing, fall immunity and aerial damage bonus. */
public class Feather extends InfuseEffect {
    public Feather() {
        this(false);
    }

    public Feather(boolean augmented) {
        super("feather", EffectConstants.Id.FEATHER, augmented,
            EffectConstants.PotionColor.FEATHER, EffectConstants.RitualColor.FEATHER,
            EffectConstants.Background.FEATHER);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;

        com.catadmirer.infuse.managers.ParticleManager.spawnEffectCloud(owner, 0xBEA3CA);

        owner.setDeltaMovement(0, 1, 0);
        owner.syncVelocity = true;
        owner.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 10, false, false));

        // The slam window opens once the levitation has lifted the player
        com.catadmirer.infuse.util.Ticker.after(10, () -> {
            if (owner.isRemoved()) return false;

            CooldownManager.setDuration(owner.getUUID(), "feathermace", 5);
            return false;
        });
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Feather();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Feather(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_FEATHER_NAME : Message.MessageType.FEATHER_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_FEATHER_LORE : Message.MessageType.FEATHER_LORE);
    }

    @Override
    public void onPlayerMove(ServerPlayer player, Vec3 from, Vec3 to) {
        if (!player.onGround()) return;
        if (!CooldownManager.isEffectActive(player.getUUID(), "feathermace")) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (!(player.level() instanceof ServerLevel level)) return;

        CooldownManager.clearSpecificDuration(player.getUUID(), "feathermace");

        double radius = Math.max(1, plugin.config().featherLandRadius());
        double damage = plugin.config().featherLandDamage();

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius))) {
            if (target == player) continue;
            if (target instanceof ServerPlayer other && plugin.trust().isMutuallyTrusted(player.getUUID(), other.getUUID())) continue;
            if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) continue;

            target.hurtServer(level, level.damageSources().playerAttack(player), (float) damage * power());
            target.setDeltaMovement(target.getDeltaMovement().add(0, 1, 0));
            target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false, false));
        }

        level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
            player.getX(), player.getY(), player.getZ(), 50, 0, 0, 0, 0.2);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
            net.minecraft.sounds.SoundEvents.MACE_SMASH_GROUND_HEAVY, net.minecraft.sounds.SoundSource.PLAYERS, 1.5F, 1F);

        // Forward dash away from the impact
        com.catadmirer.infuse.util.Ticker.after(1, () -> {
            if (player.isRemoved()) return false;

            Vec3 dash = player.getLookAngle().normalize().scale(5);
            player.setDeltaMovement(dash);
            player.syncVelocity = true;
            return false;
        });
    }

    @Override
    public void onTenHitsTaken(ServerPlayer victim, LivingEntity attacker) {
        if (!plugin.data().hasEffect(victim.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;

        attacker.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 2, false, false));
        victim.setDeltaMovement(0, 0.5, 0);
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (attacker.fallDistance < 7) return;

        ctx.multiplyDamage(1 + 0.1 * power());
        attacker.setDeltaMovement(0, 1.8, 0);

        if (attacker.level() instanceof ServerLevel level) {
            level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                net.minecraft.sounds.SoundEvents.MACE_SMASH_AIR, net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);
        }
    }
}
