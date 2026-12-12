package com.catadmirer.infuse.events;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Mutable damage context handed to effects. Replaces the Bukkit damage event object so effects can
 * adjust the amount or cancel the hit.
 */
public final class DamageContext {
    private double damage;
    private boolean cancelled;
    private boolean critical;
    private final boolean playerVictim;

    public DamageContext(double damage, boolean playerVictim) {
        this.damage = damage;
        this.playerVictim = playerVictim;
    }

    public double damage() {
        return damage;
    }

    public void setDamage(double damage) {
        this.damage = damage;
    }

    public void multiplyDamage(double factor) {
        this.damage *= factor;
    }

    public void addDamage(double amount) {
        this.damage += amount;
    }

    public boolean cancelled() {
        return cancelled;
    }

    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    public boolean critical() {
        return critical;
    }

    public void setCritical(boolean critical) {
        this.critical = critical;
    }

    public boolean playerVictim() {
        return playerVictim;
    }

    /** Convenience factory for effect code that needs a damage source for indirect hits. */
    public static DamageSource sourceFor(LivingEntity attacker) {
        return attacker.damageSources().mobAttack(attacker);
    }
}
