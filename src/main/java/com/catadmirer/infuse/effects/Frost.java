package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.events.DamageContext;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.Ticker;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Frost: walk over powder snow, speed on snow and ice, freeze attackers after the spark and a
 * freeze burst on activation. Powder snow the owner walks through is turned into snow and restored
 * once they walk away.
 */
public class Frost extends InfuseEffect {
    private static final Set<UUID> frozenAttackers = new HashSet<>();
    private static final Set<BlockPos> convertedSnow = new HashSet<>();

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
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        changeToSnow(owner);
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        owner.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 300, 0, false, false));

        double radius = Math.max(1, plugin.config().frostSparkRadius());
        final Set<ServerPlayer> affected = new HashSet<>();

        for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (plugin.trust().isMutuallyTrusted(owner.getUUID(), target.getUUID())) continue;
            if (plugin.regions().isEffectBlocked(target, this)) continue;

            affected.add(target);
            setJumpStrength(target, 0.1);
        }

        frozenAttackers.add(owner.getUUID());

        // Restore the jump strength once the spark ran out
        long durationTicks = Math.max(20, plugin.config().duration(this) * 20L);
        Ticker.after(durationTicks, () -> {
            for (ServerPlayer target : affected) {
                setJumpStrength(target, 0.42);
            }

            frozenAttackers.remove(owner.getUUID());
            return false;
        });
    }

    private static void setJumpStrength(ServerPlayer player, double value) {
        AttributeInstance attribute = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (attribute == null) return;

        attribute.setBaseValue(value);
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

    @Override
    public void onPlayerMove(ServerPlayer player, Vec3 from, Vec3 to) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        BlockState feet = player.level().getBlockState(player.blockPosition());

        if (feet.is(Blocks.POWDER_SNOW)) {
            // Walk through powder snow at speed instead of sinking into it
            Vec3 direction = player.getLookAngle().normalize().scale(Math.max(0.1, plugin.config().frostPassiveWalkSpeed()));
            player.setDeltaMovement(direction);
            player.syncVelocity = true;
            return;
        }

        changeToSnow(player);
        applyGroundSpeed(player);
    }

    /** Snow and ice give the configured speed boost, like the original effect. */
    private void applyGroundSpeed(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return;

        BlockPos pos = player.blockPosition();
        BlockState state = level.getBlockState(pos.below());

        // Looking a few blocks down so snow layers under grass are still detected
        for (int i = 0; i < 3 && (state.isAir() || !state.isSolid()); i++) {
            pos = pos.below();
            state = level.getBlockState(pos);
        }

        int amplifier;
        if (state.is(BlockTags.ICE)) {
            amplifier = Math.max(0, plugin.config().frostIceWalkSpeed() - 1);
        } else if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)) {
            amplifier = Math.max(0, plugin.config().frostSnowWalkSpeed() - 1);
        } else {
            return;
        }

        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, amplifier, false, false));
    }

    /** Turns powder snow around the player into solid snow so it can be walked on. */
    public void changeToSnow(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return;

        int radius = Math.max(1, plugin.config().frostPassiveSnowChangingRadius());
        BlockPos center = player.blockPosition();

        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(Blocks.POWDER_SNOW)) continue;
            if (!level.getBlockState(pos.above()).isAir()) continue;

            BlockPos immutable = pos.immutable();
            level.setBlockAndUpdate(immutable, Blocks.SNOW_BLOCK.defaultBlockState());
            convertedSnow.add(immutable);

            restoreWhenFarAway(player, level, immutable, radius);
        }
    }

    private void restoreWhenFarAway(ServerPlayer player, ServerLevel level, BlockPos pos, int radius) {
        Ticker.every(10, () -> {
            if (!level.getBlockState(pos).is(Blocks.SNOW_BLOCK)) {
                convertedSnow.remove(pos);
                return false;
            }

            if (player.isRemoved() || player.level() != level) {
                level.setBlockAndUpdate(pos, Blocks.POWDER_SNOW.defaultBlockState());
                convertedSnow.remove(pos);
                return false;
            }

            if (player.blockPosition().distSqr(pos) <= (double) radius * radius) return true;

            level.setBlockAndUpdate(pos, Blocks.POWDER_SNOW.defaultBlockState());
            convertedSnow.remove(pos);
            return false;
        });
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, DamageContext ctx) {
        if (!frozenAttackers.contains(attacker.getUUID())) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (!attacker.hasEffect(MobEffects.UNLUCK)) return;
        if (!(target instanceof ServerPlayer victim)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;

        victim.setTicksFrozen(200);
    }

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        // Freeze ramps up over four seconds so the target stays frozen instead of freezing instantly
        final int freezeDuration = 200;
        target.setTicksFrozen(0);

        Ticker.repeat(2, freezeDuration / 2, () -> {
            if (target.isRemoved()) return false;

            int current = target.getTicksFrozen();
            target.setTicksFrozen(Math.min(freezeDuration, current + 2));
            return true;
        });
    }

    /** Restores every converted powder snow block, used on shutdown so the world is left untouched. */
    public static void restoreAll() {
        var server = com.catadmirer.infuse.Infuse.getInstance().server();
        if (server == null) return;

        for (BlockPos pos : convertedSnow) {
            for (ServerLevel level : server.getAllLevels()) {
                if (!level.getBlockState(pos).is(Blocks.SNOW_BLOCK)) continue;
                level.setBlockAndUpdate(pos, Blocks.POWDER_SNOW.defaultBlockState());
            }
        }

        convertedSnow.clear();
        frozenAttackers.clear();
    }
}
