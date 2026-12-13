package com.catadmirer.infuse.extraeffects;

import com.catadmirer.infuse.effects.EffectConstants;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.ItemUtil;
import com.catadmirer.infuse.util.Ticker;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Apophis: the combined extra effect. Fire resistance, hero of the village, extra max health,
 * looting, lava walking, experience theft and multipliers, absorption from food, a burning area
 * strike and the ten-hit food/experience lock.
 */
public class Apophis extends InfuseEffect {
    private static final String LOOTING_KEY = "infuse_apophis_looting";
    private static final Identifier HEALTH_ID = Identifier.parse("infuse:apophis_health");
    private static final Map<UUID, Long> LOCKED_UNTIL = new HashMap<>();

    public Apophis() {
        this(false);
    }

    public Apophis(boolean augmented) {
        super("apophis", EffectConstants.Id.APOPHIS, augmented,
            EffectConstants.PotionColor.APOPHIS, EffectConstants.RitualColor.APOPHIS,
            EffectConstants.Background.APOPHIS);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1, 0, false, false));
        owner.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, -1, 0, false, false));

        AttributeInstance health = owner.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getModifier(HEALTH_ID) == null) {
            health.addTransientModifier(new AttributeModifier(HEALTH_ID, 10 * power(),
                AttributeModifier.Operation.ADD_VALUE));
            owner.heal(10 * power());
        }

        enchantSword(owner, owner.getMainHandItem());
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        owner.removeEffect(MobEffects.FIRE_RESISTANCE);
        owner.removeEffect(MobEffects.HERO_OF_THE_VILLAGE);

        AttributeInstance health = owner.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.removeModifier(HEALTH_ID);
        }

        var inventory = owner.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemUtil.removeSpecialEnchant(inventory.getItem(i), LOOTING_KEY, holder(owner, Enchantments.LOOTING));
        }
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;
        enchantSword(owner, owner.getMainHandItem());
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;
        if (!(owner.level() instanceof ServerLevel level)) return;

        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
            SoundEvents.BLAZE_DEATH, SoundSource.PLAYERS, 1F, 1F);

        double radius = Math.max(1, plugin.config().apophisSparkRadius());
        double explosionRadius = Math.max(1, plugin.config().apophisSparkExplosionRadius());

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (target instanceof ServerPlayer other && plugin.trust().isMutuallyTrusted(owner.getUUID(), other.getUUID())) continue;
            if (target instanceof ServerPlayer other && plugin.regions().isEffectBlocked(other, this)) continue;

            target.setRemainingFireTicks(100);
        }

        // Damage wave once a second for five seconds, then the explosion
        Ticker.repeat(20, 5, () -> {
            if (owner.isRemoved() || owner.level() != level) return false;

            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.PLAYER_HURT_ON_FIRE, SoundSource.PLAYERS, 1F, 1F);

            for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
                if (target == owner) continue;
                if (plugin.trust().isMutuallyTrusted(owner.getUUID(), target.getUUID())) continue;
                if (plugin.regions().isEffectBlocked(target, this)) continue;

                target.hurtServer(level, level.damageSources().playerAttack(owner), 8 * power());
            }

            return true;
        });

        Ticker.after(100, () -> {
            if (owner.isRemoved() || owner.level() != level) return false;

            for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(explosionRadius))) {
                if (target == owner) continue;
                target.setDeltaMovement(0, 2, 0);
                target.syncVelocity = true;
            }

            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1F, 1F);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                owner.getX(), owner.getY(), owner.getZ(), 3, 1, 0.2, 1, 0);
            return false;
        });
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Apophis();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Apophis(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_APOPHIS_NAME : Message.MessageType.APOPHIS_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_APOPHIS_LORE : Message.MessageType.APOPHIS_LORE);
    }

    private void enchantSword(ServerPlayer owner, ItemStack item) {
        if (!ItemUtil.isSword(item)) return;

        ItemUtil.applySpecialEnchantment(item, LOOTING_KEY,
            holder(owner, Enchantments.LOOTING), scaledInt(plugin.config().apophisLootingLevel()));
    }

    @Override
    public void onItemHeldChange(ServerPlayer player, ItemStack newItem) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;

        enchantSword(player, newItem);
    }

    @Override
    public void onDropItem(ServerPlayer player, ItemStack stack) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        ItemUtil.removeSpecialEnchant(stack, LOOTING_KEY, holder(player, Enchantments.LOOTING));
    }

    @Override
    public void onPlayerMove(ServerPlayer player, Vec3 from, Vec3 to) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (!player.isInLava()) return;

        Vec3 direction = player.getLookAngle().normalize().scale(Math.max(0.1, plugin.config().apophisLavaWalkSpeed()));
        player.setDeltaMovement(direction);
        player.syncVelocity = true;
    }

    @Override
    public void onBowShoot(ServerPlayer player, AbstractArrow arrow, float velocity) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (velocity < 2.9F) return;

        arrow.setRemainingFireTicks(100);
    }

    @Override
    public void onDamaged(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source, com.catadmirer.infuse.events.DamageContext ctx) {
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
    public void onAttack(ServerPlayer attacker, LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (!(target instanceof Player victim)) return;
        if (victim instanceof ServerPlayer serverVictim && plugin.regions().isEffectBlocked(serverVictim, this)) return;

        int available = victim.totalExperience;
        if (available <= 0) return;

        int taken = Math.min(available, Math.round(plugin.config().apophisExpPerHit() * power()));
        if (taken <= 0) return;

        victim.giveExperiencePoints(-taken);

        double percent = plugin.config().config.getDouble("apophis.passive.xp_stolen_percent", 1);
        int gained = (int) Math.round(taken * percent);
        if (gained <= 0) return;

        com.catadmirer.infuse.effects.Emerald.grantExperience(attacker, gained);
    }

    @Override
    public int onExperienceGain(ServerPlayer player, int amount) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return amount;
        if (plugin.regions().isEffectBlocked(player, this)) return amount;
        if (com.catadmirer.infuse.effects.Emerald.isExperienceLocked(player.getUUID())) return 0;

        boolean spark = CooldownManager.isEffectActive(player.getUUID(), "apophis");
        double multiplier = spark
            ? plugin.config().apophisXpMultiplierSpark()
            : plugin.config().apophisXpMultiplierStandard();

        double sharePercent = plugin.config().config.getDouble("apophis.passive.percent_xp_to_share", 0.5);
        int share = (int) (amount * sharePercent);

        if (share > 0) {
            for (UUID trusted : plugin.trust().getTrusted(player.getUUID())) {
                ServerPlayer other = plugin.server().getPlayerList().getPlayer(trusted);
                if (other == null) continue;
                if (plugin.regions().isEffectBlocked(other, this)) continue;

                com.catadmirer.infuse.effects.Emerald.grantExperience(other, share);
            }
        }

        return Math.max(0, (int) Math.round(amount * multiplier * power()));
    }

    @Override
    public void onConsume(ServerPlayer player, ItemStack stack) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (stack.is(net.minecraft.world.item.Items.POTION)) return;

        if (stack.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE)) {
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, scaledInt(4) - 1, false, false));
        } else {
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 0, false, false));
        }
    }

    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;

        target.setRemainingFireTicks(100);

        com.catadmirer.infuse.effects.Heart.notifyWatched(attacker, target);
    }

    @Override
    public void onTenHitsTaken(ServerPlayer victim, LivingEntity attacker) {
        if (!plugin.data().hasEffect(victim.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;
        if (!(attacker instanceof ServerPlayer target)) return;

        long durationMs = (long) Math.max(1, plugin.config().apophisLockDurationSeconds() * 1000);
        LOCKED_UNTIL.put(target.getUUID(), System.currentTimeMillis() + durationMs);

        Ticker.every(20, () -> {
            if (target.isRemoved()) return false;
            if (!isLocked(target.getUUID())) return false;

            target.getFoodData().setFoodLevel(20);
            return true;
        });
    }

    private static boolean isLocked(UUID uuid) {
        Long until = LOCKED_UNTIL.get(uuid);
        if (until == null) return false;

        if (until < System.currentTimeMillis()) {
            LOCKED_UNTIL.remove(uuid);
            return false;
        }

        return true;
    }

    private static net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> holder(
        ServerPlayer player, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key) {
        return player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(key);
    }
}
