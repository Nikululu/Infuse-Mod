package com.catadmirer.infuse.managers;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks effect durations and cooldowns. Times are wall-clock based so they survive relogs, and
 * {@link #snapshot()} / {@link #restore(Map)} persist them across restarts.
 */
public class CooldownManager {
    private static final Map<UUID, Map<String, Long>> cooldowns = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, Long>> durations = new ConcurrentHashMap<>();

    public static void setTimes(UUID playerUUID, String key, long durationSeconds, long cooldownSeconds) {
        setCooldown(playerUUID, key, cooldownSeconds + durationSeconds);
        setDuration(playerUUID, key, durationSeconds);
    }

    public static void setDuration(UUID playerUUID, String key, long seconds) {
        durations.computeIfAbsent(playerUUID, k -> new ConcurrentHashMap<>())
            .put(key, System.currentTimeMillis() + seconds * 1000);
    }

    public static boolean isEffectActive(UUID playerUUID, String key) {
        Map<String, Long> playerDurations = durations.get(playerUUID);
        if (playerDurations == null) return false;

        String match = playerDurations.keySet().stream().filter(name -> name.startsWith(key)).findFirst().orElse(null);
        if (match == null) return false;

        return getEffectTimeLeft(playerUUID, match) > 0L;
    }

    public static long getEffectTimeLeft(UUID playerUUID, String key) {
        Map<String, Long> playerDurations = durations.get(playerUUID);
        if (playerDurations != null && playerDurations.containsKey(key)) {
            long timeLeft = playerDurations.get(key) - System.currentTimeMillis();
            return Math.max(timeLeft, 0);
        }

        return 0;
    }

    public static Set<String> getDurations(UUID playerUUID) {
        return Set.copyOf(durations.getOrDefault(playerUUID, Map.of()).keySet());
    }

    public static void clearSpecificDuration(UUID playerUUID, String key) {
        Map<String, Long> playerDurations = durations.get(playerUUID);
        if (playerDurations != null) {
            playerDurations.remove(key);
        }
    }

    public static boolean isOnCooldown(UUID playerUUID, String key) {
        Set<String> playerCooldowns = getCooldowns(playerUUID);
        if (playerCooldowns.isEmpty()) return false;

        String match = playerCooldowns.stream().filter(name -> name.startsWith(key)).findFirst().orElse(null);
        if (match == null) return false;

        return getCooldownTimeLeft(playerUUID, match) > 0L;
    }

    public static void setCooldown(UUID playerUUID, String key, long seconds) {
        cooldowns.computeIfAbsent(playerUUID, k -> new ConcurrentHashMap<>())
            .put(key, System.currentTimeMillis() + seconds * 1000);
    }

    public static long getCooldownTimeLeft(UUID playerUUID, String key) {
        Map<String, Long> playerCooldowns = cooldowns.get(playerUUID);
        if (playerCooldowns != null && playerCooldowns.containsKey(key)) {
            long timeLeft = playerCooldowns.get(key) - System.currentTimeMillis();
            return Math.max(timeLeft, 0);
        }

        return 0;
    }

    public static Set<String> getCooldowns(UUID playerUUID) {
        return Set.copyOf(cooldowns.getOrDefault(playerUUID, Map.of()).keySet());
    }

    public static void clearSpecificCooldown(UUID playerUUID, String key) {
        Map<String, Long> playerCooldowns = cooldowns.get(playerUUID);
        if (playerCooldowns != null) {
            playerCooldowns.remove(key);
        }
    }

    public static void cleanupExpiredDurations() {
        long now = System.currentTimeMillis();
        durations.values().forEach(map -> map.entrySet().removeIf(entry -> entry.getValue() <= now));
    }

    public static void cleanupAllExpiredCooldowns() {
        long now = System.currentTimeMillis();
        cooldowns.values().forEach(map -> map.entrySet().removeIf(entry -> entry.getValue() <= now));
    }

    public static void removeAllCooldowns(UUID playerUUID) {
        cooldowns.remove(playerUUID);
        durations.remove(playerUUID);
    }

    public static void clearAll(UUID playerUUID) {
        removeAllCooldowns(playerUUID);
    }

    /** Absolute end timestamps of durations and cooldowns, for persistence. */
    public static Map<UUID, Map<String, long[]>> snapshot() {
        Map<UUID, Map<String, long[]>> result = new HashMap<>();

        durations.forEach((uuid, keys) -> keys.forEach((key, durationEnd) -> {
            long cooldownEnd = cooldowns.getOrDefault(uuid, Map.of()).getOrDefault(key, durationEnd);
            result.computeIfAbsent(uuid, k -> new HashMap<>()).put(key, new long[] {durationEnd, cooldownEnd});
        }));

        cooldowns.forEach((uuid, keys) -> keys.forEach((key, cooldownEnd) -> {
            if (cooldownEnd <= System.currentTimeMillis()) return;
            result.computeIfAbsent(uuid, k -> new HashMap<>()).computeIfAbsent(key, k -> new long[] {0, cooldownEnd});
        }));

        return result;
    }

    public static void restore(Map<UUID, Map<String, long[]>> data) {
        long now = System.currentTimeMillis();

        data.forEach((uuid, keys) -> keys.forEach((key, times) -> {
            if (times[0] > now) {
                durations.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>()).put(key, times[0]);
            }

            if (times[1] > now) {
                cooldowns.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>()).put(key, times[1]);
            }
        }));
    }

}
