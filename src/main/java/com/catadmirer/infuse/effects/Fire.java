package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Fire: fire resistance, lava walking, burning arrows and a burning area burst. */
public class Fire extends InfuseEffect {
    private static final Map<UUID, Integer> burningUntil = new HashMap<>();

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
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        Integer remaining = burningUntil.get(owner.getUUID());
        if (remaining == null) return;

        if (remaining <= 0) {
            burningUntil.remove(owner.getUUID());
            return;
        }

        burningUntil.put(owner.getUUID(), remaining - 1);

        double radius = Math.max(1, plugin.config().fireSparkRadius());
        for (LivingEntity target : owner.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (target instanceof ServerPlayer other && plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) continue;
            if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) continue;

            if (remaining % 20 == 0) {
                target.hurtServer((net.minecraft.server.level.ServerLevel) owner.level(),
                    owner.damageSources().playerAttack(owner), 8 * power());
            }
        }
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;

        owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            net.minecraft.sounds.SoundEvents.BLAZE_DEATH, net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);

        double radius = Math.max(1, plugin.config().fireSparkRadius());
        for (LivingEntity target : owner.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (target instanceof ServerPlayer other && plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) continue;
            if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) continue;

            target.setRemainingFireTicks(scaledInt(100));
        }

        // 100 ticks of burning aura around the caster
        burningUntil.put(owner.getUUID(), 100);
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
    public void onPlayerMove(ServerPlayer player) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (!player.isInLava()) return;

        Vec3 direction = player.getLookAngle().normalize().scale(Math.max(0.1, plugin.config().firePassiveWalkSpeed()));
        player.setDeltaMovement(direction);
    }

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) return;

        target.setRemainingFireTicks(scaledInt(100));
    }

    @Override
    public void onDamaged(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source,
                          com.catadmirer.infuse.events.DamageContext ctx) {
        if (!plugin.data().hasEffect(victim.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;
        if (!source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return;

        var block = victim.level().getBlockState(victim.blockPosition());
        if (block.is(net.minecraft.world.level.block.Blocks.LAVA) || block.is(net.minecraft.world.level.block.Blocks.LAVA_CAULDRON)) {
            ctx.setCancelled(true);
            ctx.setDamage(0);
        }
    }

    public static void clear(UUID uuid) {
        burningUntil.remove(uuid);
    }
}
