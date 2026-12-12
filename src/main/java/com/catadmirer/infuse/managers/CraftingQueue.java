package com.catadmirer.infuse.managers;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.text.Message;
import com.catadmirer.infuse.util.YamlConfig;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Effects are not finished instantly: a crafted potion is "brewing" for
 * {@code crafting.delay_seconds} and is handed out when the timer runs out. Entries are stored in
 * the player data so a restart does not lose them.
 */
public class CraftingQueue {
    private record Pending(String effectKey, long endsAt) {
    }

    private final Map<UUID, Pending> pending = new HashMap<>();
    private final YamlConfig storage;

    public CraftingQueue(java.nio.file.Path dataFile) {
        this.storage = new YamlConfig(dataFile);
    }

    public void load() {
        pending.clear();

        Object raw = storage.get("pending-crafts");
        if (!(raw instanceof Map<?, ?> map)) return;

        map.forEach((uuidKey, value) -> {
            if (!(value instanceof Map<?, ?> entry)) return;

            try {
                String effectKey = String.valueOf(entry.get("effect"));
                long endsAt = ((Number) entry.get("ends")).longValue();
                pending.put(UUID.fromString(String.valueOf(uuidKey)), new Pending(effectKey, endsAt));
            } catch (RuntimeException e) {
                Infuse.LOGGER.warn("Skipping invalid pending craft entry {}", value);
            }
        });
    }

    public void save() {
        Map<String, Object> stored = new HashMap<>();

        pending.forEach((uuid, entry) -> {
            Map<String, Object> value = new HashMap<>();
            value.put("effect", entry.effectKey());
            value.put("ends", entry.endsAt());

            stored.put(uuid.toString(), value);
        });

        storage.set("pending-crafts", stored.isEmpty() ? null : stored);
    }

    public boolean isCrafting(UUID uuid) {
        Pending entry = pending.get(uuid);
        return entry != null && entry.endsAt() > System.currentTimeMillis();
    }

    public long remainingSeconds(UUID uuid) {
        Pending entry = pending.get(uuid);
        if (entry == null) return 0;

        return Math.max(0, (entry.endsAt() - System.currentTimeMillis() + 999) / 1000);
    }

    /** Queues a finished craft; returns false when the player is already brewing something. */
    public boolean start(ServerPlayer player, InfuseEffect effect) {
        if (isCrafting(player.getUUID())) return false;

        long delay = Math.max(0, Infuse.getInstance().config().craftDelaySeconds());
        pending.put(player.getUUID(), new Pending(effect.key().toString(), System.currentTimeMillis() + delay * 1000L));
        save();

        return true;
    }

    /** Hands out every potion whose timer has finished. Called once per second. */
    public void tick() {
        long now = System.currentTimeMillis();
        boolean changed = false;

        Iterator<Map.Entry<UUID, Pending>> iterator = pending.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Pending> entry = iterator.next();
            if (entry.getValue().endsAt() > now) continue;

            ServerPlayer player = Infuse.getInstance().server().getPlayerList().getPlayer(entry.getKey());
            if (player == null) continue;

            deliver(player, entry.getValue().effectKey());
            iterator.remove();
            changed = true;
        }

        if (changed) {
            save();
        }
    }

    /** Delivers anything the player finished brewing while offline. */
    public void deliverPending(ServerPlayer player) {
        Pending entry = pending.get(player.getUUID());
        if (entry == null || entry.endsAt() > System.currentTimeMillis()) return;

        pending.remove(player.getUUID());
        save();

        deliver(player, entry.effectKey());
    }

    private void deliver(ServerPlayer player, String effectKey) {
        InfuseEffect effect = InfuseEffect.getEffect(Identifier.parse(effectKey));
        if (effect == null) {
            Infuse.LOGGER.warn("Finished craft references unknown effect {}", effectKey);
            return;
        }

        ItemStack item = effect.createItem();

        if (!player.getInventory().add(item)) {
            player.drop(item, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }

        player.getInventory().setChanged();

        Message message = new Message(Message.MessageType.EFFECT_EQUIPPED);
        message.applyPlaceholder("effect_name", effect.getName());
        player.sendSystemMessage(com.catadmirer.infuse.text.MiniMessage.deserialize(
            "<green>Your " + effect.getName().toString() + "<green> is ready! <gray>(drink it to equip)"));

        Infuse.LOGGER.info("Finished brewing {} for {}", effect, player.getName().getString());
    }

    public void clear(UUID uuid) {
        pending.remove(uuid);
        save();
    }
}
