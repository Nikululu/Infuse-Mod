package com.catadmirer.infuse.extraeffects;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.EffectConstants;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.Ticker;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Thief: hidden from the tab list, steals the ability of players it hits while its spark is active,
 * and takes the name of players it kills for an hour.
 */
public class Thief extends InfuseEffect {
    private static final Map<UUID, Component> disguiseBackup = new HashMap<>();
    private static final Map<UUID, Long> disguiseEnd = new HashMap<>();

    public Thief() {
        this(false);
    }

    public Thief(boolean augmented) {
        super("thief", EffectConstants.Id.THIEF, augmented,
            EffectConstants.PotionColor.THIEF, EffectConstants.RitualColor.THIEF,
            EffectConstants.Background.THIEF);
    }

    @Override
    public void equip(ServerPlayer owner, String slot) {
        // The thief is hidden from the tab list while the effect is equipped, like the original
        com.catadmirer.infuse.util.Vanish.hideFromAll(owner, java.util.Set.of(owner.getUUID()));
    }

    @Override
    public void unequip(ServerPlayer owner, String slot) {
        com.catadmirer.infuse.util.Vanish.showToAll(owner);
        removeDisguise(owner);
    }

    @Override
    public void activateSpark(ServerPlayer owner, String slot) {
        startSpark(owner, slot);
    }

    @Override
    public InfuseEffect getRegularVersion() {
        return new Thief();
    }

    @Override
    public InfuseEffect getAugmentedVersion() {
        return new Thief(true);
    }

    @Override
    public Message getName() {
        return new Message(augmented ? Message.MessageType.AUG_THIEF_NAME : Message.MessageType.THIEF_NAME);
    }

    @Override
    public Message getLore() {
        return new Message(augmented ? Message.MessageType.AUG_THIEF_LORE : Message.MessageType.THIEF_LORE);
    }

    @Override
    public void onAttack(ServerPlayer attacker, LivingEntity target, com.catadmirer.infuse.events.DamageContext ctx) {
        if (!plugin.data().hasEffect(attacker.getUUID(), this)) return;
        if (plugin.regions().isEffectBlocked(attacker, this)) return;
        if (!(target instanceof ServerPlayer victim)) return;
        if (plugin.regions().isEffectBlocked(victim, this)) return;

        // The steal window only exists while the thief spark runs
        if (!CooldownManager.isEffectActive(attacker.getUUID(), "thief")) return;

        String slot = chooseSlot(victim);
        if (slot == null) return;

        InfuseEffect stolen = plugin.data().getEffect(victim.getUUID(), slot);
        if (stolen == null) return;

        if (CooldownManager.isOnCooldown(attacker.getUUID(), plainKey + "_" + stolen.key() + "_" + slot)) return;

        Message msg = new Message(Message.MessageType.THIEF_STEAL);
        msg.applyPlaceholder("victim", victim.getName().getString());
        msg.applyPlaceholder("effect_name", stolen.getName());
        attacker.sendSystemMessage(msg.toComponent());

        try {
            stolen.activateSpark(attacker, slot);
        } catch (RuntimeException e) {
            Infuse.LOGGER.error("Stolen effect {} failed to activate", stolen, e);
        }

        // Drop the stolen ability's own cooldown, then charge the thief cooldown instead
        CooldownManager.clearSpecificCooldown(attacker.getUUID(), stolen.getPlainKey() + "_" + slot);
        CooldownManager.clearSpecificDuration(attacker.getUUID(), stolen.getPlainKey() + "_" + slot);

        long cooldown = plugin.config().cooldown(stolen);
        long duration = plugin.config().duration(stolen);

        CooldownManager.setTimes(attacker.getUUID(), plainKey + "_" + stolen.key() + "_" + slot, duration, cooldown * 2);
    }

    /** Picks the slot to steal from, randomly when the victim has both effects. */
    private String chooseSlot(ServerPlayer victim) {
        boolean left = plugin.data().getEffect(victim.getUUID(), "1") != null;
        boolean right = plugin.data().getEffect(victim.getUUID(), "2") != null;

        if (left && right) return Math.random() > 0.5 ? "1" : "2";
        if (left) return "1";
        if (right) return "2";
        return null;
    }

    /** Called when a thief kills a player: the thief takes over their name for an hour. */
    public static void onKill(Infuse plugin, ServerPlayer killer, ServerPlayer victim) {
        InfuseEffect thief = InfuseEffect.getEffect(net.minecraft.resources.Identifier.parse("infuse:thief"));
        if (thief == null) return;
        if (!plugin.data().hasEffect(killer.getUUID(), thief)) return;
        if (plugin.regions().isEffectBlocked(killer, thief)) return;

        applyDisguise(killer, victim);
    }

    private static void applyDisguise(ServerPlayer thief, ServerPlayer victim) {
        disguiseBackup.putIfAbsent(thief.getUUID(), thief.getCustomName());

        thief.setCustomName(victim.getDisplayName());
        thief.setCustomNameVisible(true);

        long end = System.currentTimeMillis() + 3_600_000L;
        disguiseEnd.put(thief.getUUID(), end);

        int seconds = 3600;
        Ticker.repeat(20, seconds, () -> {
            if (thief.isRemoved()) return false;

            Long until = disguiseEnd.get(thief.getUUID());
            if (until == null || until < System.currentTimeMillis()) {
                removeDisguise(thief);
                return false;
            }

            return true;
        });
    }

    /** Restores the thief's own name. */
    public static void removeDisguise(ServerPlayer thief) {
        Component original = disguiseBackup.remove(thief.getUUID());
        disguiseEnd.remove(thief.getUUID());

        if (original == null) {
            thief.setCustomName(null);
            thief.setCustomNameVisible(false);
            return;
        }

        thief.setCustomName(original);
        thief.setCustomNameVisible(original != null);
    }

    /** A dying thief loses the disguise. */
    public static void onDeath(Infuse plugin, ServerPlayer player) {
        removeDisguise(player);
    }
}
