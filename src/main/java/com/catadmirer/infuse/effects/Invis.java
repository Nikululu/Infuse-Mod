package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import java.util.UUID;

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

        boolean active = com.catadmirer.infuse.managers.CooldownManager.isEffectActive(owner.getUUID(), "invis");

        // Spark: the caster (and trusted players nearby) disappear from the tab list entirely
        if (active) {
            if (hidden.add(owner.getUUID())) {
                com.catadmirer.infuse.util.Vanish.hideFromAll(owner, trustedNearby(owner));
            }

            for (ServerPlayer other : owner.level().getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(10))) {
                if (other == owner) continue;
                if (!plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) continue;

                if (hidden.add(other.getUUID())) {
                    com.catadmirer.infuse.util.Vanish.hideFromAll(other, java.util.Set.of(owner.getUUID()));
                }
            }
        } else if (hidden.remove(owner.getUUID())) {
            com.catadmirer.infuse.util.Vanish.showToAll(owner);
        }

        if (!active) return;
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

    /** Players that must stay visible for the caster. */
    private java.util.Set<UUID> trustedNearby(ServerPlayer owner) {
        java.util.Set<UUID> keep = new java.util.HashSet<>();
        keep.add(owner.getUUID());

        for (ServerPlayer other : owner.level().getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(10))) {
            if (plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) {
                keep.add(other.getUUID());
            }
        }

        return keep;
    }

    /** Players that are currently removed from the tab list by this effect. */
    private static final java.util.Set<UUID> hidden = new java.util.HashSet<>();

    public static void clearHidden() {
        for (UUID uuid : java.util.Set.copyOf(hidden)) {
            ServerPlayer player = com.catadmirer.infuse.Infuse.getInstance().server().getPlayerList().getPlayer(uuid);
            if (player != null) {
                com.catadmirer.infuse.util.Vanish.showToAll(player);
            }
        }

        hidden.clear();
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
