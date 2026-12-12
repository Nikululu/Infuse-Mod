package com.catadmirer.infuse.listeners;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Counts consecutive hits per attacker/target pair and fires the ten-hit effect hooks.
 * Counters decay after {@code hit_counter_decay_seconds}.
 */
public class HitTracker {
    private record HitKey(UUID attacker, UUID target) {
    }

    private static final class Counter {
        int hits;
        long lastHit;

        Counter(int hits, long lastHit) {
            this.hits = hits;
            this.lastHit = lastHit;
        }
    }

    private final Map<HitKey, Counter> counters = new HashMap<>();

    /** Records a hit and triggers the hooks once the target has been hit ten times. */
    public void registerHit(ServerPlayer attacker, LivingEntity target) {
        long now = System.currentTimeMillis();
        long decayMs = Math.max(1, Infuse.getInstance().config().hitCounterDecaySeconds()) * 1000L;

        counters.entrySet().removeIf(entry -> now - entry.getValue().lastHit > decayMs);

        HitKey key = new HitKey(attacker.getUUID(), target.getUUID());
        Counter counter = counters.computeIfAbsent(key, k -> new Counter(0, now));

        counter.hits++;
        counter.lastHit = now;

        if (counter.hits % 10 == 0) {
            fireTenHits(attacker, target);
        }
    }

    private void fireTenHits(ServerPlayer attacker, LivingEntity target) {
        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            try {
                effect.onTenHitsGiven(attacker, target);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Effect {} failed in onTenHitsGiven", effect, e);
            }
        }

        if (target instanceof ServerPlayer victim) {
            for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
                try {
                    effect.onTenHitsTaken(victim, attacker);
                } catch (RuntimeException e) {
                    Infuse.LOGGER.error("Effect {} failed in onTenHitsTaken", effect, e);
                }
            }
        }
    }

    public int hits(UUID attacker, UUID target) {
        Counter counter = counters.get(new HitKey(attacker, target));
        return counter == null ? 0 : counter.hits;
    }

    public void clear() {
        counters.clear();
    }

    public void removeTarget(UUID target) {
        counters.keySet().removeIf(key -> key.target().equals(target));
    }
}
