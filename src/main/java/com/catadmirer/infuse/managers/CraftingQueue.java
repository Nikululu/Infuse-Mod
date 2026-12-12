package com.catadmirer.infuse.managers;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.util.YamlConfig;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Effects are not finished instantly: a crafted potion brews for
 * {@code crafting.delay_seconds} and then appears on the brewing stand it was crafted at.
 * Entries are stored in the player data so a restart does not lose them.
 */
public class CraftingQueue {
    private record Pending(String effectKey, long endsAt, String dimension, BlockPos pos) {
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
                java.util.Map<String, Object> data = new java.util.HashMap<>();
                entry.forEach((k, v) -> data.put(String.valueOf(k), v));

                String effectKey = String.valueOf(data.get("effect"));
                long endsAt = ((Number) data.get("ends")).longValue();
                String dimension = String.valueOf(data.getOrDefault("dimension", "minecraft:overworld"));
                int x = ((Number) data.getOrDefault("x", 0)).intValue();
                int y = ((Number) data.getOrDefault("y", 64)).intValue();
                int z = ((Number) data.getOrDefault("z", 0)).intValue();

                pending.put(UUID.fromString(String.valueOf(uuidKey)),
                    new Pending(effectKey, endsAt, dimension, new BlockPos(x, y, z)));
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
            value.put("dimension", entry.dimension());
            value.put("x", entry.pos().getX());
            value.put("y", entry.pos().getY());
            value.put("z", entry.pos().getZ());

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

    /** Queues a craft; the potion appears on top of {@code stand} when the timer is done. */
    public boolean start(ServerPlayer player, InfuseEffect effect, ServerLevel level, BlockPos stand) {
        if (isCrafting(player.getUUID())) return false;

        long delay = Math.max(0, Infuse.getInstance().config().craftDelaySeconds());

        pending.put(player.getUUID(), new Pending(
            effect.key().toString(),
            System.currentTimeMillis() + delay * 1000L,
            level.dimension().identifier().toString(),
            stand.immutable()));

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

            deliver(player, entry.getValue());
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

        deliver(player, entry);
    }

    private void deliver(ServerPlayer player, Pending entry) {
        InfuseEffect effect = InfuseEffect.getEffect(Identifier.parse(entry.effectKey()));
        if (effect == null) {
            Infuse.LOGGER.warn("Finished craft references unknown effect {}", entry.effectKey());
            return;
        }

        ItemStack item = effect.createItem();
        ResourceKey<Level> dimensionKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(entry.dimension()));
        ServerLevel level = player.level().getServer().getLevel(dimensionKey);

        boolean dropped = level != null && dropAt(level, entry.pos(), item);

        // Fallback when the stand is gone or its chunk is not loaded
        if (!dropped) {
            if (!player.getInventory().add(item)) {
                player.drop(item, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }

            player.getInventory().setChanged();
        }

        player.sendSystemMessage(com.catadmirer.infuse.text.MiniMessage.deserialize(
            "<green>Your " + effect.getName().toString() + "<green> is ready"
                + (dropped ? " <gray>at the brewing stand." : " <gray>(in your inventory).")));

        Infuse.LOGGER.info("Finished brewing {} for {} at {}", effect, player.getName().getString(), entry.pos());
    }

    /** Places the finished potion on top of the brewing stand. */
    private boolean dropAt(ServerLevel level, BlockPos pos, ItemStack item) {
        if (!level.isLoaded(pos)) {
            return false;
        }

        ItemEntity entity = new ItemEntity(level,
            pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, item);
        entity.setDeltaMovement(0, 0.1, 0);
        entity.setDefaultPickUpDelay();

        if (!level.addFreshEntity(entity)) {
            return false;
        }

        level.playSound(null, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
            net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW,
            net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F);

        return true;
    }

    public void clear(UUID uuid) {
        pending.remove(uuid);
        save();
    }
}
