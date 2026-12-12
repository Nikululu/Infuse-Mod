package com.catadmirer.infuse.effects;

import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Thunder: lightning storms on activation, chain lightning and trident channeling. */
public class Thunder extends InfuseEffect {
    /** Ticks remaining of the active storm, per player. */
    private static final Map<UUID, Integer> stormTicks = new HashMap<>();
    private static final Map<UUID, Map<UUID, Integer>> strikeCounts = new HashMap<>();
    private static final Set<UUID> channelled = new HashSet<>();

    public Thunder() {
        this(false);
    }

    public Thunder(boolean augmented) {
        super("thunder", EffectConstants.Id.THUNDER, augmented,
            EffectConstants.PotionColor.THUNDER, EffectConstants.RitualColor.THUNDER,
            EffectConstants.Background.THUNDER);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        stormTicks.remove(owner.getUUID());
        strikeCounts.remove(owner.getUUID());

        if (channelled.remove(owner.getUUID())) {
            owner.getMainHandItem().set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        }
    }

    @Override
    public void applyPassives(ServerPlayer owner, String slot) {
        if (plugin.regions().isEffectBlocked(owner, this)) return;

        Integer remaining = stormTicks.get(owner.getUUID());
        if (remaining == null) return;

        if (remaining <= 0) {
            stormTicks.remove(owner.getUUID());
            strikeCounts.remove(owner.getUUID());
            return;
        }

        stormTicks.put(owner.getUUID(), remaining - 20);

        if (!(owner.level() instanceof ServerLevel level)) return;

        double baseRadius = plugin.config().thunderSparkBaseRadius();
        int nearbyPlayers = level.getEntitiesOfClass(Player.class, owner.getBoundingBox().inflate(baseRadius)).size();
        double radius = baseRadius + plugin.config().thunderSparkPerPlayerBoostRadius() * nearbyPlayers;
        int maxHits = Math.max(1, plugin.config().thunderSparkStrikesPerPlayer());

        Map<UUID, Integer> counts = strikeCounts.computeIfAbsent(owner.getUUID(), k -> new HashMap<>());

        for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, owner.getBoundingBox().inflate(radius))) {
            if (target == owner) continue;
            if (plugin.trust().isMutuallyTrusted(owner.getUUID(), target.getUUID())) continue;
            if (plugin.regions().isEffectBlocked(target, this)) continue;

            int count = counts.merge(target.getUUID(), 1, Integer::sum);
            if (count > maxHits) continue;

            strikeLightning(target, owner);
        }
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        if (!startSpark(owner, slot)) return;

        stormTicks.put(owner.getUUID(), (int) (plugin.config().duration(this) * 20));
        strikeCounts.put(owner.getUUID(), new HashMap<>());
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Thunder();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Thunder(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_THUNDER_NAME : Message.MessageType.THUNDER_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_THUNDER_LORE : Message.MessageType.THUNDER_LORE);
    }

    /** Visual lightning strike with damage attributed to the owner. */
    public void strikeLightning(LivingEntity target, LivingEntity attacker) {
        if (!(target.level() instanceof ServerLevel level)) return;

        level.sendParticles(new DustParticleOptions(0xFFFF00, 1.5F),
            target.getX(), target.getY() + 1, target.getZ(), 10, 0.5, 0.5, 0.5, 0);

        level.playSound(null, target.getX(), target.getY(), target.getZ(), net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);

        target.hurtServer(level, level.damageSources().lightningBolt(), (float) plugin.config().thunderThunderDamage() * power());
    }

    /** Ten hits give the attacker a lightning chain that hops between nearby players. */
    @Override
    public void onTenHitsGiven(ServerPlayer attacker, LivingEntity target) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (!(target instanceof ServerPlayer victim)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;

        strikeLightning(victim, attacker);

        Set<UUID> chain = new HashSet<>();
        chain.add(attacker.getUUID());
        chain.add(victim.getUUID());

        chainLightning(attacker, victim, chain, 0);
    }

    private void chainLightning(ServerPlayer attacker, ServerPlayer current, Set<UUID> chain, int depth) {
        if (depth >= 10) return;

        double radius = plugin.config().thunderPassiveChainLightningRadius();

        for (ServerPlayer next : current.level().getEntitiesOfClass(ServerPlayer.class, current.getBoundingBox().inflate(radius))) {
            if (chain.contains(next.getUUID())) continue;
            if (plugin.trust().isMutuallyTrusted(attacker.getUUID(), next.getUUID())) continue;
            if (plugin.regions().isEffectBlocked(next, this)) continue;

            chain.add(next.getUUID());
            strikeLightning(next, attacker);

            if (attacker.level() instanceof ServerLevel level) {
                var server = plugin.server();
                // Schedule the follow-up hop on the next second using the storm map is overkill;
                // the chain completes immediately which keeps the behaviour deterministic.
            }

            chainLightning(attacker, next, chain, depth + 1);
            return;
        }
    }

    @Override
    public void onItemHeldChange(ServerPlayer player, net.minecraft.world.item.ItemStack newItem) {
        if (!plugin.data().hasEffect(player.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(player, this)) return;
        if (!newItem.is(net.minecraft.world.item.Items.TRIDENT)) return;

        // Channeling equivalent: trident hits trigger lightning via onAttack
        channelled.add(player.getUUID());
    }

    public static void clear(UUID uuid) {
        stormTicks.remove(uuid);
        strikeCounts.remove(uuid);
        channelled.remove(uuid);
    }
}
