package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.Ticker;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * Ocean: water breathing and dolphin's grace, a drowning aura around the owner that gets stronger
 * while the spark is active, and a vortex that pulls nearby players towards the owner.
 */
public class Ocean extends InfuseEffect {
    public Ocean() {
        this(false);
    }

    public Ocean(boolean augmented) {
        super("ocean", EffectConstants.Id.OCEAN, augmented,
            EffectConstants.PotionColor.OCEAN, EffectConstants.RitualColor.OCEAN,
            EffectConstants.Background.OCEAN);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        owner.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, -1, 0, false, false));
        owner.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, -1, 0, false, false));

        startDrowningAura(owner);
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.WATER_BREATHING);
        owner.removeEffect(MobEffects.DOLPHINS_GRACE);
    }

    /** Drains the air of nearby enemies, always on and stronger while the spark is active. */
    private void startDrowningAura(ServerPlayer owner) {
        final int[] counter = {0};

        Ticker.eachTick(() -> {
            if (owner.isRemoved()) return false;
            if (!plugin.data().hasEffect(owner.getUUID(), this)) return false;
            if (!(owner.level() instanceof ServerLevel level)) return false;
            if (plugin.regions().isEffectBlocked(owner, this)) return false;

            counter[0]++;
            int interval = (int) Math.max(1, plugin.config().oceanSparkDrownInterval());
            if (counter[0] < interval) return true;
            counter[0] = 0;

            boolean sparkActive = CooldownManager.isEffectActive(owner.getUUID(), "ocean");

            int drownStrength = sparkActive
                ? plugin.config().oceanSparkDrownStrength()
                : plugin.config().oceanPassiveDrownStrength();
            int drownDamage = sparkActive
                ? plugin.config().oceanSparkDrownDamage()
                : plugin.config().oceanPassiveDrownDamage();
            double radius = Math.max(1, plugin.config().oceanSparkDrownRadius());

            for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
                if (target == owner) continue;
                if (plugin.trust().isMutuallyTrusted(owner.getUUID(), target.getUUID())) continue;
                if (plugin.regions().isEffectBlocked(target, this)) continue;

                int air = Math.max(-20, target.getAirSupply() - Math.round(drownStrength * power()));
                target.setAirSupply(air);

                if (air <= 0) {
                    target.hurtServer(level, level.damageSources().drown(), drownDamage * power());
                }
            }

            return true;
        });
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1F, 1F);

        // Water ring for the whole duration of the spark
        long durationTicks = Math.max(20, plugin.config().duration(this) * 20L);
        Ticker.repeat(10, (int) (durationTicks / 10), () -> {
            if (owner.isRemoved() || owner.level() != level) return false;

            for (int angle = 0; angle < 360; angle += 10) {
                double rad = Math.toRadians(angle);
                level.sendParticles(ParticleTypes.FALLING_WATER,
                    owner.getX() + 5 * Math.cos(rad), owner.getY() + 0.2, owner.getZ() + 5 * Math.sin(rad),
                    1, 0, 0, 0, 0);
            }

            return true;
        });

        // Vortex: pull enemies towards the owner at the configured interval
        int interval = (int) Math.max(1, plugin.config().oceanPullInterval());
        double radius = Math.max(1, plugin.config().oceanPullRadius());
        double strength = plugin.config().oceanPullStrength();

        Ticker.every(interval, () -> {
            if (owner.isRemoved() || owner.level() != level) return false;
            if (!CooldownManager.isEffectActive(owner.getUUID(), "ocean")) return false;

            Vec3 center = owner.position();

            for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius + 5))) {
                if (target == owner) continue;
                if (plugin.trust().isMutuallyTrusted(owner.getUUID(), target.getUUID())) continue;
                if (plugin.regions().isEffectBlocked(target, this)) continue;
                if (target.position().distanceTo(center) > radius) continue;

                Vec3 direction = center.subtract(target.position());
                if (direction.lengthSqr() < 1.0E-4) continue;

                Vec3 pull = direction.normalize().scale(strength);
                if (!Double.isFinite(pull.x) || !Double.isFinite(pull.y) || !Double.isFinite(pull.z)) continue;

                target.setDeltaMovement(pull);
                target.syncVelocity = true;
            }

            return true;
        });
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Ocean();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Ocean(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_OCEAN_NAME : Message.MessageType.OCEAN_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_OCEAN_LORE : Message.MessageType.OCEAN_LORE);
    }
}
