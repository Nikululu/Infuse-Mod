package com.catadmirer.infuse.managers;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.trust.TrustManager;
import com.catadmirer.infuse.util.YamlConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.resources.Identifier;

/** Persists equipped effects, trust lists, control modes, craft counts and cooldowns. */
public class DataManager implements TrustManager {
    private final Path dataFile;
    private final YamlConfig config;

    public DataManager(Path folder) {
        this.dataFile = folder.resolve("data/playerdata.yml");
        this.config = new YamlConfig(dataFile);
    }

    public boolean load() {
        try {
            Files.createDirectories(dataFile.getParent());
            if (!Files.exists(dataFile)) {
                Files.createFile(dataFile);
            }
        } catch (Exception e) {
            Infuse.LOGGER.error("Could not create {}. Make sure the server has write permissions.", dataFile.getFileName(), e);
            return false;
        }

        if (config.load()) {
            Infuse.LOGGER.info("Successfully loaded {}", dataFile.getFileName());
            return true;
        }

        return true;
    }

    public boolean save() {
        config.save();
        return true;
    }

    public int getExistingCount(InfuseEffect effect) {
        return config.getInt("existing-effects." + effect.key(), 0);
    }

    public void setExistingCount(InfuseEffect effect, int crafted) {
        config.set("existing-effects." + effect.key(), crafted);
        save();
    }

    /**
     * Recounts how many potions of each effect currently exist so the craft limits stay correct
     * after a restart (the original plugin only tracked this in memory).
     */
    public void recalculateExistingCounts(java.util.Collection<? extends net.minecraft.server.level.ServerPlayer> players) {
        Map<String, Integer> counts = new HashMap<>();

        for (var player : players) {
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                InfuseEffect effect = InfuseEffect.getEffect(inventory.getItem(slot));
                if (effect != null) {
                    counts.merge(effect.key().toString(), 1, Integer::sum);
                }
            }
        }

        // Equipped effects count as existing potions too
        for (var player : players) {
            for (String slot : new String[] {"1", "2"}) {
                InfuseEffect effect = getEffect(player.getUUID(), slot);
                if (effect != null) {
                    counts.merge(effect.key().toString(), 1, Integer::sum);
                }
            }
        }

        counts.forEach((key, amount) -> config.set("existing-effects." + key, amount));
        save();
    }

    @Override
    public Set<UUID> getTrusted(UUID player) {
        return config.getStringList(player + ".trust").stream().map(UUID::fromString).collect(Collectors.toSet());
    }

    @Override
    public void setTrusted(UUID player, Set<UUID> trusted) {
        if (trusted.isEmpty()) {
            config.set(player + ".trust", null);
        } else {
            config.set(player + ".trust", trusted.stream().map(UUID::toString).toList());
        }

        save();
    }

    @Override
    public void addTrust(UUID player, UUID trusted) {
        Set<UUID> trustedPlayers = new HashSet<>(getTrusted(player));
        trustedPlayers.add(trusted);
        setTrusted(player, trustedPlayers);
    }

    @Override
    public void removeTrust(UUID player, UUID trusted) {
        Set<UUID> trustedSet = new HashSet<>(getTrusted(player));
        trustedSet.remove(trusted);
        setTrusted(player, trustedSet);
    }

    public void setEffect(UUID owner, String slot, InfuseEffect effect) {
        String key = owner + "." + slot;
        if (effect == null) {
            config.set(key, null);
        } else {
            config.set(key, effect.key());
        }
        save();
    }

    public InfuseEffect getEffect(UUID playerUUID, String slot) {
        String effectKey = config.getString(playerUUID + "." + slot, null);
        if (effectKey == null) return null;

        Identifier key = effectKey.contains(":") ? Identifier.parse(effectKey) : Identifier.parse("infuse:" + effectKey);
        InfuseEffect effect = InfuseEffect.getEffect(key);

        if (effect == null) {
            Infuse.LOGGER.warn("No valid ability found for the equipped effect {}", effectKey);
        }

        return effect;
    }

    public boolean hasEffect(UUID player, InfuseEffect effect) {
        return hasEffect(player, effect, false);
    }

    public boolean hasEffect(UUID player, InfuseEffect effect, boolean differentiateAugmented) {
        return hasEffect(player, effect, differentiateAugmented, "1") || hasEffect(player, effect, differentiateAugmented, "2");
    }

    public boolean hasEffect(UUID player, InfuseEffect effect, String slot) {
        return hasEffect(player, effect, false, slot);
    }

    public boolean hasEffect(UUID player, InfuseEffect effect, boolean differentiateAugmented, String slot) {
        InfuseEffect equippedEffect = getEffect(player, slot);
        if (equippedEffect == null) return false;

        if (differentiateAugmented) {
            return effect.equals(equippedEffect);
        }

        return effect.getId() == equippedEffect.getId();
    }

    public void removeEffect(UUID playerUUID, String slot) {
        config.set(playerUUID + "." + slot, null);
        save();
    }

    public void setControlMode(UUID playerUUID, String defaultMode) {
        config.set(playerUUID + ".controls", defaultMode);
        save();
    }

    public String getControlMode(UUID playerUUID) {
        return config.getString(playerUUID + ".controls", "offhand");
    }

    //
    // Cooldown persistence
    //

    public void saveCooldowns(Map<UUID, Map<String, long[]>> snapshot) {
        Map<String, Object> stored = new HashMap<>();

        snapshot.forEach((uuid, keys) -> keys.forEach((key, value) ->
            stored.put(uuid + ".cooldowns." + key, List.of(value[0], value[1]))));

        config.set("cooldown-data", stored);
        save();
    }

    @SuppressWarnings("unchecked")
    public Map<UUID, Map<String, long[]>> loadCooldowns() {
        Map<UUID, Map<String, long[]>> result = new HashMap<>();
        Object raw = config.get("cooldown-data");

        if (!(raw instanceof Map<?, ?> map)) {
            return result;
        }

        map.forEach((uuidKey, value) -> {
            if (!(value instanceof Map<?, ?> keys)) return;

            Map<String, long[]> entry = new HashMap<>();
            keys.forEach((key, times) -> {
                if (times instanceof List<?> list && list.size() == 2) {
                    long durationEnd = ((Number) list.get(0)).longValue();
                    long cooldownEnd = ((Number) list.get(1)).longValue();
                    entry.put(String.valueOf(key), new long[] {durationEnd, cooldownEnd});
                }
            });

            result.put(UUID.fromString(String.valueOf(uuidKey)), entry);
        });

        return result;
    }

    public void applyUpdates() {
        Object oldCrafted = config.get("effects-crafted");
        if (oldCrafted != null) {
            config.set("existing-effects", oldCrafted);
            config.set("effects-crafted", null);
        }

        save();
    }
}
