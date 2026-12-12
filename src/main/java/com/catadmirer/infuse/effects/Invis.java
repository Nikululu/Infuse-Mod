package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Invis: permanent invisibility plus a cloaking burst that blinds nearby enemies. */
public class Invis extends InfuseEffect {
    public Invis() {
        this(false);
    }

    public Invis(boolean augmented) {
        super("invis", EffectConstants.Id.INVIS, augmented,
            EffectConstants.PotionColor.INVIS, EffectConstants.RitualColor.INVIS,
            EffectConstants.Background.INVIS);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        owner.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, -1, 0, false, false));
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.INVISIBILITY);
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        // Spark: hidden allies keep invisibility, enemies are blinded and withered
        if (!com.catadmirer.infuse.managers.CooldownManager.isEffectActive(owner.getUUID(), "invis")) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        double radius = 10;

        for (ServerPlayer other : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
            if (other == owner) continue;

            if (plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) {
                other.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false));
                continue;
            }

            if (plugin.regions().isEffectBlocked(other, this)) continue;

            other.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
            other.addEffect(new MobEffectInstance(MobEffects.WITHER, 11, 0, false, false, false));
        }

        com.catadmirer.infuse.managers.ParticleManager.spawnDustRing(level, owner.position(), radius, 180, 0x000000);
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;

        owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            net.minecraft.sounds.SoundEvents.WITHER_SHOOT, net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Invis();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Invis(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_INVIS_NAME : Message.MessageType.INVIS_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_INVIS_LORE : Message.MessageType.INVIS_LORE);
    }
}
