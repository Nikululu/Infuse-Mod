package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.text.Message;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Frost: slows attackers, freezes targets on hit and turns powder snow into walkable snow. */
public class Frost extends InfuseEffect {
    private static final Set<UUID> frozenAttackers = new HashSet<>();

    public Frost() {
        this(false);
    }

    public Frost(boolean augmented) {
        super("frost", EffectConstants.Id.FROST, augmented,
            EffectConstants.PotionColor.FROST, EffectConstants.RitualColor.FROST,
            EffectConstants.Background.FROST);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        changeToSnow(owner);
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        frozenAttackers.remove(owner.getUUID());
        var attribute = owner.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH);
        if (attribute != null && attribute.getBaseValue() < 0.2) {
            attribute.setBaseValue(0.42);
        }
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        BlockState below = owner.level().getBlockState(owner.blockPosition().below());

        if (below.is(Blocks.POWDER_SNOW)) {
            Vec3 direction = owner.getLookAngle().normalize().scale(Math.max(0.1, plugin.config().frostPassiveWalkSpeed()));
            owner.setDeltaMovement(direction);
        } else if (below.is(BlockTags.ICE)) {
            owner.addEffect(new MobEffectInstance(MobEffects.SPEED, 40,
                Math.max(0, plugin.config().frostIceWalkSpeed() - 1), false, false));
        } else if (below.is(Blocks.SNOW) || below.is(Blocks.SNOW_BLOCK)) {
            owner.addEffect(new MobEffectInstance(MobEffects.SPEED, 40,
                Math.max(0, plugin.config().frostSnowWalkSpeed() - 1), false, false));
        } else {
            changeToSnow(owner);
        }
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        owner.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 300, 0));
        frozenAttackers.add(owner.getUUID());

        double radius = Math.max(1, plugin.config().frostSparkRadius());

        for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (plugin.trust().isMutuallyTrusted(owner.getUUID(), target.getUUID())) continue;
            if (plugin.regions().isEffectBlocked(target, this)) continue;

            target.setTicksFrozen(scaledInt(200));
            var jump = target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH);
            if (jump != null) {
                jump.setBaseValue(0.1);
            }
        }
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Frost();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Frost(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_FROST_NAME : Message.MessageType.FROST_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_FROST_LORE : Message.MessageType.FROST_LORE);
    }

    /** Turns nearby powder snow into solid snow so the owner can walk on it. */
    public void changeToSnow(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return;

        int radius = Math.max(1, plugin.config().frostPassiveSnowChangingRadius());
        BlockPos center = player.blockPosition();

        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(Blocks.POWDER_SNOW)) continue;
            if (!level.getBlockState(pos.above()).isAir()) continue;

            level.setBlockAndUpdate(pos, Blocks.SNOW_BLOCK.defaultBlockState());
        }
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
        if (!frozenAttackers.contains(attacker.getUUID())) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        target.setTicksFrozen(scaledInt(200));
    }

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        target.setTicksFrozen(scaledInt(200));
    }

    public static void clear(UUID uuid) {
        frozenAttackers.remove(uuid);
    }
}
