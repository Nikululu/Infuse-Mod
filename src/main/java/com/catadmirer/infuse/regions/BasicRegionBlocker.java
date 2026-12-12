package com.catadmirer.infuse.regions;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.util.YamlConfig;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Default region handling: per-effect blacklisted dimensions plus the optional
 * {@code regions.blocked_zones} boxes replacing the WorldGuard integration.
 */
public class BasicRegionBlocker implements RegionBlocker {
    private final Infuse plugin;
    private final Set<Identifier> disabledDimensions = new HashSet<>();
    private final List<Zone> zones;

    public BasicRegionBlocker(Infuse plugin) {
        this.plugin = plugin;

        YamlConfig config = plugin.config().config;
        for (String dimension : config.getStringList("regions.disabled_dimensions")) {
            disabledDimensions.add(Identifier.parse(dimension));
        }

        this.zones = parseZones(config);
    }

    private record Zone(Identifier dimension, int[] bounds, boolean noRitual, boolean noEffect) {
        boolean contains(Identifier dimensionId, BlockPos pos) {
            return dimension.equals(dimensionId)
                && pos.getX() >= bounds[0] && pos.getX() <= bounds[3]
                && pos.getY() >= bounds[1] && pos.getY() <= bounds[4]
                && pos.getZ() >= bounds[2] && pos.getZ() <= bounds[5];
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Zone> parseZones(YamlConfig config) {
        Object raw = config.get("regions.blocked_zones");
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }

        java.util.ArrayList<Zone> parsed = new java.util.ArrayList<>();

        for (Object entry : list) {
            if (!(entry instanceof java.util.Map<?, ?> rawMap)) continue;

            java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
            rawMap.forEach((k, v) -> map.put(String.valueOf(k), v));

            try {
                Identifier dimension = Identifier.parse(String.valueOf(map.get("dimension")));
                int x1 = ((Number) map.get("x1")).intValue();
                int y1 = ((Number) map.get("y1")).intValue();
                int z1 = ((Number) map.get("z1")).intValue();
                int x2 = ((Number) map.get("x2")).intValue();
                int y2 = ((Number) map.get("y2")).intValue();
                int z2 = ((Number) map.get("z2")).intValue();

                boolean noRitual = Boolean.parseBoolean(String.valueOf(map.getOrDefault("no_ritual", "true")));
                boolean noEffect = Boolean.parseBoolean(String.valueOf(map.getOrDefault("no_effect", "true")));

                parsed.add(new Zone(dimension, new int[] {
                    Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                    Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2)
                }, noRitual, noEffect));
            } catch (RuntimeException e) {
                Infuse.LOGGER.warn("Skipping invalid region entry: {}", entry);
            }
        }

        return List.copyOf(parsed);
    }

    @Override
    public void init() {
        Infuse.LOGGER.info("Region protection active ({} blocked zones, {} disabled dimensions)",
            zones.size(), disabledDimensions.size());
    }

    @Override
    public boolean isEffectBlocked(ServerPlayer player, InfuseEffect effect) {
        return isBlocked(player, effect, false);
    }

    @Override
    public boolean isRitualBlocked(ServerPlayer player, InfuseEffect effect) {
        return isBlocked(player, effect, true);
    }

    private boolean isBlocked(ServerPlayer player, InfuseEffect effect, boolean ritual) {
        Identifier dimension = player.level().dimension().identifier();

        if (disabledDimensions.contains(dimension)) {
            return true;
        }

        if (plugin.config().getBlacklistedWorlds(effect).contains(dimension)) {
            return true;
        }

        BlockPos pos = player.blockPosition();
        for (Zone zone : zones) {
            if (!zone.contains(dimension, pos)) continue;
            if (ritual ? zone.noRitual() : zone.noEffect()) return true;
        }

        return false;
    }
}
