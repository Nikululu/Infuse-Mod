package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.events.DamageContext;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.Ticker;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Fire: fire resistance, walking on lava, burning fully drawn arrows, a burning aura on activation
 * that ends in an explosion, and auto-smelting mined blocks.
 */
public class Fire extends InfuseEffect {
    public Fire() {
        this(false);
    }

    public Fire(boolean augmented) {
        super("fire", EffectConstants.Id.FIRE, augmented,
            EffectConstants.PotionColor.FIRE, EffectConstants.RitualColor.FIRE,
            EffectConstants.Background.FIRE);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1, 0, false, false));
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.FIRE_RESISTANCE);
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            SoundEvents.BLAZE_DEATH, SoundSource.PLAYERS, 1F, 1F);

        double radius = Math.max(1, plugin.config().fireSparkRadius());

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (target instanceof ServerPlayer other && plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) continue;
            if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) continue;

            target.setRemainingFireTicks(100);
        }

        burnNearbyPlayers(owner, level, radius);

        // Explosion once the aura has finished
        Ticker.after(100, () -> {
            if (owner.isRemoved() || owner.level() != level) return false;

            double explosionRadius = Math.max(1, plugin.config().fireSparkExplosionRadius());

            for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(explosionRadius))) {
                if (target == owner) continue;
                target.setDeltaMovement(0, 2, 0);
                target.syncVelocity = true;
            }

            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1F, 1F);
            level.sendParticles(ParticleTypes.EXPLOSION, owner.getX(), owner.getY(), owner.getZ(), 1, 0, 0, 0, 0);
            return false;
        });
    }

    /** Five seconds of burning aura that damages nearby players once a second. */
    private void burnNearbyPlayers(ServerPlayer owner, ServerLevel level, double radius) {
        Ticker.repeat(20, 5, () -> {
            if (owner.isRemoved() || owner.level() != level) return false;

            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.PLAYER_HURT_ON_FIRE, SoundSource.PLAYERS, 1F, 1F);

            for (int angle = 0; angle < 360; angle += 20) {
                double rad = Math.toRadians(angle);
                level.sendParticles(ParticleTypes.FLAME,
                    owner.getX() + radius * Math.cos(rad), owner.getY() + 0.1, owner.getZ() + radius * Math.sin(rad),
                    3, 0.05, 0.05, 0.05, 0.01);
            }

            for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
                if (target == owner) continue;
                if (plugin.trust().isMutuallyTrusted(owner.getUUID(), target.getUUID())) continue;
                if (plugin.regions().isEffectBlocked(target, this)) continue;

                target.hurtServer(level, level.damageSources().playerAttack(owner), 8 * power());
            }

            return true;
        });
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Fire();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Fire(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_FIRE_NAME : Message.MessageType.FIRE_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_FIRE_LORE : Message.MessageType.FIRE_LORE);
    }

    @Override
    public void onPlayerMove(ServerPlayer player, Vec3 from, Vec3 to) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (!player.isInLava()) return;

        Vec3 direction = player.getLookAngle().normalize().scale(Math.max(0.1, plugin.config().firePassiveWalkSpeed()));
        player.setDeltaMovement(direction);
        player.syncVelocity = true;
    }

    @Override
    public void onBowShoot(ServerPlayer player, AbstractArrow arrow, float velocity) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        // Only a fully drawn bow sets the arrow alight, like the original plugin
        if (velocity < 2.9F) return;

        arrow.setRemainingFireTicks(100);
    }

    @Override
    public void onDamaged(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source, DamageContext ctx) {
        if (!plugin.data().hasEffect(victim.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;
        if (!source.is(DamageTypeTags.IS_FALL)) return;

        var block = victim.level().getBlockState(victim.blockPosition());
        if (block.is(Blocks.LAVA) || block.is(Blocks.LAVA_CAULDRON)) {
            ctx.setCancelled(true);
            ctx.setDamage(0);
        }
    }

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) return;

        target.setRemainingFireTicks(100);
    }
}
