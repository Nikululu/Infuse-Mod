package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.ArmorHider;
import com.catadmirer.infuse.util.Ticker;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Invis: permanent invisibility, and on activation a dark aura that hides the armour of the owner
 * and their trusted players while blinding and withering everyone else nearby.
 */
public class Invis extends InfuseEffect {
    /** Players whose armour is currently hidden, mapped to whoever activated the effect. */
    private static final Map<UUID, UUID> vanished = new HashMap<>();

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
        restore(owner.getUUID());
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1F, 1F);

        double radius = 10;

        vanished.put(owner.getUUID(), owner.getUUID());
        ArmorHider.hideFromOthers(owner);

        for (ServerPlayer trusted : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
            if (trusted == owner) continue;
            if (!plugin.trust().isMutuallyTrusted(owner.getUUID(), trusted.getUUID())) continue;
            if (plugin.regions().isEffectBlocked(trusted, this)) continue;

            vanished.put(trusted.getUUID(), owner.getUUID());
            ArmorHider.hideFromOthers(trusted);
        }

        long durationTicks = Math.max(20, plugin.config().duration(this) * 20L);
        DustParticleOptions dust = new DustParticleOptions(0x000000, 4F);
        final long[] elapsed = {0};

        Ticker.repeat(10, (int) (durationTicks / 10), () -> {
            if (owner.isRemoved() || owner.level() != level) return false;

            elapsed[0] += 10;

            for (int angle = 0; angle < 360; angle += 2) {
                double rad = Math.toRadians(angle);
                level.sendParticles(dust,
                    owner.getX() + radius * Math.cos(rad) + (Math.random() - 0.5) * 0.3,
                    owner.getY(),
                    owner.getZ() + radius * Math.sin(rad) + (Math.random() - 0.5) * 0.3,
                    1, 0, 0, 0, 0);
            }

            // Re-applying the armour hiding so newly equipped armour stays hidden
            for (UUID hidden : Set.copyOf(vanished.keySet())) {
                ServerPlayer player = plugin.server().getPlayerList().getPlayer(hidden);
                if (player == null) continue;

                ArmorHider.hideFromOthers(player);
            }

            for (ServerPlayer enemy : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
                if (enemy == owner) continue;
                if (plugin.trust().isMutuallyTrusted(owner.getUUID(), enemy.getUUID())) continue;
                if (plugin.regions().isEffectBlocked(enemy, this)) continue;

                enemy.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
                enemy.addEffect(new MobEffectInstance(MobEffects.WITHER, 11, 0, false, false));
            }

            return true;
        });

        // Everything hidden by this spark becomes visible again once the duration ends
        Ticker.after(durationTicks, () -> {
            for (Map.Entry<UUID, UUID> entry : Set.copyOf(vanished.entrySet())) {
                if (!entry.getValue().equals(owner.getUUID())) continue;

                restore(entry.getKey());
            }

            return false;
        });
    }

    private static void restore(UUID uuid) {
        vanished.remove(uuid);

        ServerPlayer player = com.catadmirer.infuse.Infuse.getInstance().server().getPlayerList().getPlayer(uuid);
        if (player == null) return;

        ArmorHider.showToOthers(player);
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

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) return;

        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false));
        spawnInk(target);
    }

    private void spawnInk(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel level)) return;

        Ticker.repeat(5, 16, () -> {
            if (target.isRemoved()) return false;

            level.sendParticles(ParticleTypes.SQUID_INK,
                target.getX(), target.getY() + 1, target.getZ(), 3, 0.5, 0.5, 0.5, 0);
            return true;
        });
    }

    /** Restores every hidden player, used on shutdown so nobody stays invisible to others. */
    public static void restoreAll() {
        for (UUID uuid : Set.copyOf(vanished.keySet())) {
            restore(uuid);
        }

        vanished.clear();
    }

    /** Keeps player lists consistent after a restart. */
    public static Set<UUID> hiddenPlayers() {
        return new HashSet<>(vanished.keySet());
    }
}
