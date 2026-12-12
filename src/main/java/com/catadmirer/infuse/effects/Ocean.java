package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ocean: water breathing, dolphin's grace, drowning aura and a pulling vortex. */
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
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.WATER_BREATHING);
        owner.removeEffect(MobEffects.DOLPHINS_GRACE);
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        boolean sparkActive = CooldownManager.isEffectActive(owner.getUUID(), "ocean");

        int drownStrength = sparkActive ? plugin.config().oceanSparkDrownStrength() : plugin.config().oceanPassiveDrownStrength();
        int drownDamage = sparkActive ? plugin.config().oceanSparkDrownDamage() : plugin.config().oceanPassiveDrownDamage();
        double radius = Math.max(1, plugin.config().oceanSparkDrownRadius());

        for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (plugin.trust().isMutuallyTrusted(owner.getUUID(), target.getUUID())) continue;
            if (plugin.regions().isEffectBlocked(target, this)) continue;

            if (!sparkActive) continue;

            int air = Math.max(-20, target.getAirSupply() - drownStrength);
            target.setAirSupply(air);

            if (air <= 0) {
                target.hurtServer(level, level.damageSources().drown(), drownDamage * power());
            }
        }
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        double radius = Math.max(1, plugin.config().oceanPullRadius());
        Vec3 center = owner.position();

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (target instanceof ServerPlayer other && plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) continue;
            if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) continue;

            Vec3 pull = center.subtract(target.position()).normalize().scale(plugin.config().oceanPullStrength());
            target.setDeltaMovement(target.getDeltaMovement().add(pull.x, 0.1, pull.z));
        }

        com.catadmirer.infuse.managers.ParticleManager.spawnDustRing(level, center.add(0, 0.2, 0), radius, 120, 0x0066FF);
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            net.minecraft.sounds.SoundEvents.CONDUIT_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);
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
