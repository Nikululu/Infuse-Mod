package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.events.DamageContext;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Speed: stacking movement speed on consecutive hits plus a look-direction dash. */
public class Speed extends InfuseEffect {
    private static final Map<UUID, Integer> speedLevels = new HashMap<>();
    private static final Map<UUID, Long> lastHitTime = new HashMap<>();

    public Speed() {
        this(false);
    }

    public Speed(boolean augmented) {
        super("speed", EffectConstants.Id.SPEED, augmented,
            EffectConstants.PotionColor.SPEED, EffectConstants.RitualColor.SPEED,
            EffectConstants.Background.SPEED);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        speedLevels.put(owner.getUUID(), 0);
        owner.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, 0, false, false, false));
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        speedLevels.remove(owner.getUUID());
        owner.removeEffect(MobEffects.SPEED);
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        UUID uuid = owner.getUUID();
        long lastHit = lastHitTime.getOrDefault(uuid, 0L);
        if (System.currentTimeMillis() - lastHit > 1000L) {
            speedLevels.put(uuid, 0);
        }

        updateSpeedEffect(owner);
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        com.catadmirer.infuse.managers.ParticleManager.spawnEffectCloud(owner, 0xD1A44B);

        double rotY = Math.min(owner.getXRot(), -15);
        double rotX = owner.getYRot();
        double xz = Math.cos(Math.toRadians(rotY));

        Vec3 boost = new Vec3(-xz * Math.sin(Math.toRadians(rotX)), -Math.sin(Math.toRadians(rotY)), xz * Math.cos(Math.toRadians(rotX)));
        boost = boost.scale(Math.max(1, plugin.config().speedDashMultiplier()));
        owner.setDeltaMovement(owner.getDeltaMovement().add(boost));
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Speed();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Speed(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_SPEED_NAME : Message.MessageType.SPEED_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_SPEED_LORE : Message.MessageType.SPEED_LORE);
    }

    public void updateSpeedEffect(ServerPlayer owner) {
        Integer level = speedLevels.get(owner.getUUID());
        if (level == null) return;

        int amplifier = Math.max(0, Math.round(level * plugin.config().speedPlayerVelocityMultiplier() * power()));
        owner.removeEffect(MobEffects.SPEED);
        owner.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, amplifier, false, false, false));
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        UUID uuid = attacker.getUUID();
        long now = System.currentTimeMillis();
        if (now - lastHitTime.getOrDefault(uuid, 0L) < 50L) return;

        lastHitTime.put(uuid, now);
        speedLevels.merge(uuid, 1, Integer::sum);

        // Halve the target's invulnerability window so faster hits actually register
        target.setInvulnerableTime(Math.max(1, target.getInvulnerableTime() / 2));
    }

    @Override
    public void onPlayerMove(ServerPlayer player, Vec3 from, Vec3 to) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (!CooldownManager.isEffectActive(player.getUUID(), "speed")) return;
        if (!(player.level() instanceof ServerLevel level)) return;

        DustParticleOptions dust = new DustParticleOptions(0xE6DCAA, 1.5F);
        level.sendParticles(dust, player.getX(), player.getY() + 0.2, player.getZ(), 5, 0.1, 0.05, 0.1, 0.05);
    }

    /** The speed spark has no meaningful duration bar, so the icon always shows a full ring. */
    @Override
    public char getIcon(ServerPlayer user, String slot) {
        if (CooldownManager.isEffectActive(user.getUUID(), plainKey + "_" + slot)) {
            return icon(true, 0);
        }

        return super.getIcon(user, slot);
    }

    public static void clear(UUID uuid) {
        speedLevels.remove(uuid);
        lastHitTime.remove(uuid);
    }
}
