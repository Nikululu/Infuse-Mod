package com.catadmirer.infuse.config;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.text.MessageTranslator;
import com.catadmirer.infuse.util.Resources;
import com.catadmirer.infuse.util.YamlConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/** Reads {@code config/infuse/config.yml}, which is byte-compatible with the original plugin config. */
public class MainConfig {
    public final Path file;
    public final YamlConfig config;
    private final MessageTranslator translator;

    public MainConfig(Path folder) {
        this.folder = folder;
        this.file = folder.resolve("config.yml");
        this.config = new YamlConfig(file);
        this.translator = new MessageTranslator(folder);
    }

    private final Path folder;

    public MessageTranslator translator() {
        return translator;
    }

    /** Reloads the configuration from disk, creating the default file when missing. */
    public void load() {
        Resources.copyIfMissing(folder, "config.yml");
        translator.loadAll();

        if (config.load()) {
            Infuse.LOGGER.info("Successfully loaded {}", file.getFileName());
        } else {
            Infuse.LOGGER.warn("{} is missing or contains invalid YAML. Defaults will be used.", file.getFileName());
        }
    }

    public void save() {
        config.save();
    }

    public void saveSilently() {
        config.save();
    }

    public void backupConfig() {
        try {
            Files.copy(file, Path.of(file + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Infuse.LOGGER.error("Could not backup config {}", file.getFileName(), e);
        }
    }

    /** Carries over any keys the shipped defaults gained since the file was written. */
    public void applyUpdates() {
        Resources.copyIfMissing(folder, "config.yml");

        YamlConfig defaults = loadBundledDefaults();
        if (defaults == null) return;

        boolean changed = false;
        for (String key : List.of(
            "auto_install_pack_to_players",
            "use_custom_font",
            "brewing_gui_shift_opens_vanilla",
            "crafting.delay_seconds",
            "trigger.action",
            "regions.disabled_dimensions",
            "regions.blocked_zones",
            "emerald.passive.preserve_consumables_chance",
            "emerald.spark.preserve_consumables_chance",
            "emerald.passive.preserve_experience_bottle_chance",
            "emerald.spark.preserve_experience_bottle_chance",
            "ocean.spark.drown_radius",
            "ocean.spark.drown_interval",
            "thunder.thunder_damage",
            "thunder.passive.chain_lightning_radius",
            "frost.passive.ice_walk_speed",
            "frost.passive.snow_walk_speed"
        )) {
            if (!config.contains(key)) {
                Object value = defaults.get(key);
                if (value != null) {
                    config.set(key, value);
                    changed = true;
                }
            }
        }

        if (changed) {
            saveSilently();
        }
    }

    /** Loads the bundled default config so missing keys can be filled in. */
    private YamlConfig loadBundledDefaults() {
        Path temp = folder.resolve(".config.defaults.yml");

        try (java.io.InputStream in = MainConfig.class.getResourceAsStream("/config.yml")) {
            if (in == null) return null;

            java.nio.file.Files.createDirectories(folder);
            java.nio.file.Files.copy(in, temp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

            YamlConfig defaults = new YamlConfig(temp);
            defaults.load();
            return defaults;
        } catch (java.io.IOException e) {
            Infuse.LOGGER.warn("Could not read the bundled default config", e);
            return null;
        } finally {
            try {
                java.nio.file.Files.deleteIfExists(temp);
            } catch (java.io.IOException ignored) {
                // best effort
            }
        }
    }

    //
    // General configs
    //

    public String lang() {
        return config.getString("lang", "en_US");
    }

    public boolean autoInstallPackToPlayers() {
        return config.getBoolean("auto_install_pack_to_players", true);
    }

    public boolean allowInfiniteEffects() {
        return config.getBoolean("allow_infinite_effects", false);
    }

    public boolean useCustomFont() {
        return config.getBoolean("use_custom_font", false);
    }

    public boolean emptyEffectIcon() {
        return config.getBoolean("empty_effect_icon", true);
    }

    public boolean playerHeadDrops() {
        return config.getBoolean("player_head_drops", true);
    }

    public boolean brewingGui() {
        return config.getBoolean("brewing_gui", true);
    }

    /** Shift + right click on a brewing stand opens the normal vanilla brewing stand. */
    public boolean shiftOpensVanillaBrewingStand() {
        return config.getBoolean("brewing_gui_shift_opens_vanilla", true);
    }

    public boolean dropOnNaturalDeath() {
        return config.getBoolean("drop_on_natural_death", true);
    }

    /** Seconds a crafted potion needs before it can be picked up. */
    public int craftDelaySeconds() {
        return config.getInt("crafting.delay_seconds", 300);
    }

    /**
     * Vanilla keybind that fires abilities: {@code swap_offhand} (default F), {@code drop_item}
     * (default Q) or {@code both}. Any value other than the two known ones falls back to the
     * offhand swap so a typo cannot lock abilities out.
     */
    public String triggerAction() {
        String value = config.getString("trigger.action", "swap_offhand").trim().toLowerCase();
        if (value.equals("drop_item") || value.equals("both")) return value;
        return "swap_offhand";
    }

    //
    // Ritual configs
    //

    public int ritualDuration() {
        return config.getInt("rituals.duration", 600);
    }

    public int ritualDurationEnder() {
        return config.getInt("rituals.ender_duration", 3600);
    }

    public boolean regularBroadcast() {
        return config.getBoolean("rituals.broadcast_regular", true);
    }

    public boolean enableDiscordBroadcasts() {
        return config.getBoolean("rituals.send_webhooks", false);
    }

    public String discordWebhookUrl() {
        return config.getString("rituals.webhook_url", "");
    }

    public boolean ritualBeacon() {
        return config.getBoolean("rituals.beacon", true);
    }

    public boolean useImmortalBrewers() {
        return config.getBoolean("rituals.immortal_brewing_stands", true);
    }

    public String effectDrops() {
        return config.getString("effect_drops", "both");
    }

    public int hitCounterDecaySeconds() {
        return config.getInt("hit_counter_decay_seconds", 15);
    }

    public boolean joinEffectsEnabled() {
        return config.getBoolean("join_effects_enabled", false);
    }

    public List<InfuseEffect> joinEffects() {
        return config.getStringList("join_effects").stream().map(MainConfig::key).map(InfuseEffect::getEffect).filter(Objects::nonNull).toList();
    }

    private static Identifier key(String input) {
        if (input.contains(":")) {
            return Identifier.parse(input);
        }

        return Identifier.parse("infuse:" + input);
    }

    //
    // Generic effect configs
    //

    public int getCraftLimit(InfuseEffect effect) {
        List<Integer> craftLimits = config.getIntegerList("craft_limits." + effect.getPlainKey());

        if (craftLimits.size() != 2) {
            Infuse.LOGGER.error("Craft limits are required to be a list of 2 integers. Found {} entries for effect {}", craftLimits.size(), effect.getPlainKey());
            return effect.isAugmented() ? 1 : 3;
        }

        return craftLimits.get(effect.isAugmented() ? 0 : 1);
    }

    public List<Identifier> getBlacklistedWorlds(InfuseEffect effect) {
        return config.getStringList(effect.getPlainKey() + ".blacklisted_worlds")
            .stream()
            .filter(Objects::nonNull)
            .map(Identifier::parse)
            .toList();
    }

    public long cooldown(InfuseEffect effect) {
        return config.getLong(effect.getPlainKey() + ".cooldown." + (effect.isAugmented() ? "augmented" : "default"), 30);
    }

    public long duration(InfuseEffect effect) {
        return config.getLong(effect.getPlainKey() + ".duration." + (effect.isAugmented() ? "augmented" : "default"), 10);
    }

    //
    // Effect specific configs
    //

    public double emeraldLockDurationSeconds() {
        return config.getDouble("emerald.passive.lock_duration_seconds", 10);
    }

    public int emeraldExpPerHit() {
        return config.getInt("emerald.passive.xp_stolen_per_hit", 15);
    }

    public float emeraldExpPercent() {
        return Math.clamp((float) config.getDouble("emerald.passive.xp_stolen_percent", 1), 0, 1);
    }

    public float emeraldPercentExpToShare() {
        return Math.clamp((float) config.getDouble("emerald.passive.percent_xp_to_share", 0.5), 0, 1);
    }

    public int emeraldLootingLevel() {
        return config.getInt("emerald.passive.looting_level", 5);
    }

    public double emeraldMultiplierStandard() {
        return config.getDouble("emerald.passive.xp_multiplier", 2);
    }

    public double emeraldMultiplierUseEffect() {
        return config.getDouble("emerald.spark.xp_multiplier", 4);
    }

    public double emeraldPreserveConsumablesChancePassive() {
        return config.getDouble("emerald.passive.preserve_consumables_chance", 0.5);
    }

    public double emeraldPreserveConsumablesChanceSpark() {
        return config.getDouble("emerald.spark.preserve_consumables_chance", 0.75);
    }

    public double emeraldPreserveExperienceBottleChancePassive() {
        return config.getDouble("emerald.passive.preserve_experience_bottle_chance", 0.5);
    }

    public double emeraldPreserveExperienceBottleChanceSpark() {
        return config.getDouble("emerald.spark.preserve_experience_bottle_chance", 0.75);
    }

    public double enderPassiveRadius() {
        return config.getDouble("ender.passive.radius", 10);
    }

    public int enderSparkMaxDistance() {
        return config.getInt("ender.spark.max_distance", 15);
    }

    public double featherLandRadius() {
        return config.getDouble("feather.land.radius", 4);
    }

    public double featherLandDamage() {
        return config.getDouble("feather.land.damage", 8);
    }

    public double firePassiveWalkSpeed() {
        return config.getDouble("fire.passive.lava_walk_speed", 0.6);
    }

    public double fireSparkRadius() {
        return config.getDouble("fire.spark.radius", 5);
    }

    public double fireSparkExplosionRadius() {
        return config.getDouble("fire.spark.explosion_radius", 5);
    }

    public int frostPassiveSnowChangingRadius() {
        return config.getInt("frost.passive.snow_changing_radius", 3);
    }

    public double frostPassiveWalkSpeed() {
        return config.getDouble("frost.passive.powdered_snow_walk_speed", 0.6);
    }

    public int frostSnowWalkSpeed() {
        return config.getInt("frost.passive.snow_walk_speed", 2);
    }

    public int frostIceWalkSpeed() {
        return config.getInt("frost.passive.ice_walk_speed", 10);
    }

    public double frostSparkRadius() {
        return config.getDouble("frost.spark.radius", 5);
    }

    public int hasteFortuneLevel() {
        return config.getInt("haste.passive.fortune_level", 5);
    }

    public int hasteEfficiencyLevel() {
        return config.getInt("haste.passive.efficiency_level", 10);
    }

    public int hasteUnbreakingLevel() {
        return config.getInt("haste.passive.unbreaking_level", 5);
    }

    public boolean invisHideKills() {
        return config.getBoolean("invis.hide_kills", false);
    }

    public boolean invisHideDeaths() {
        return config.getBoolean("invis.hide_deaths", false);
    }

    public int oceanPullInterval() {
        return config.getInt("ocean.spark.pull_interval", 20);
    }

    public int oceanPullRadius() {
        return config.getInt("ocean.spark.pull_radius", 5);
    }

    public double oceanPullStrength() {
        return config.getDouble("ocean.spark.pull_strength", 0.3);
    }

    public int oceanPassiveDrownStrength() {
        return config.getInt("ocean.passive.drown_strength", 5);
    }

    public int oceanPassiveDrownDamage() {
        return config.getInt("ocean.passive.drown_damage", 1);
    }

    public int oceanSparkDrownStrength() {
        return config.getInt("ocean.spark.drown_strength", 20);
    }

    public long oceanSparkDrownInterval() {
        return config.getLong("ocean.spark.drown_interval", 1);
    }

    public double oceanSparkDrownRadius() {
        return config.getDouble("ocean.spark.drown_radius", 5);
    }

    public int oceanSparkDrownDamage() {
        return config.getInt("ocean.spark.drown_damage", 2);
    }

    public double regenSparkHealTrustedRadius() {
        return config.getDouble("regen.spark.heal_trusted_radius", 5);
    }

    public int speedDashMultiplier() {
        return config.getInt("speed.spark.dash_multiplier", 2);
    }

    public int speedPlayerVelocityMultiplier() {
        return config.getInt("speed.spark.player_velocity_multiplier", 2);
    }

    public double thunderSparkBaseRadius() {
        return config.getDouble("thunder.spark.base_radius", 10);
    }

    public double thunderSparkPerPlayerBoostRadius() {
        return config.getDouble("thunder.spark.per_player_boost_radius", 0.3);
    }

    public int thunderSparkStrikesPerPlayer() {
        return config.getInt("thunder.spark.strikes_per_player", 3);
    }

    public double thunderThunderDamage() {
        return config.getDouble("thunder.thunder_damage", 2);
    }

    public double thunderPassiveChainLightningRadius() {
        return config.getDouble("thunder.passive.chain_lightning_radius", 3);
    }

    public boolean enableApophis() {
        return config.getBoolean("apophis.enabled", false);
    }

    public int apophisExpPerHit() {
        return config.getInt("apophis.passive.xp_stolen_per_hit", 15);
    }

    public float apophisExpPercent() {
        return Math.clamp((float) config.getDouble("apophis.passive.xp_stolen_percent", 1), 0, 1);
    }

    public float apophisPercentExpToShare() {
        return Math.clamp((float) config.getDouble("apophis.passive.percent_xp_to_share", 0.5), 0, 1);
    }

    public double apophisLockDurationSeconds() {
        return config.getDouble("apophis.passive.lock_duration_seconds", 10);
    }

    public int apophisLootingLevel() {
        return config.getInt("apophis.passive.looting_level", 5);
    }

    public double apophisLavaWalkSpeed() {
        return config.getDouble("apophis.passive.lava_walk_speed", 0.6);
    }

    public int apophisXpMultiplierStandard() {
        return config.getInt("apophis.passive.multiplier_xp", 2);
    }

    public double apophisSparkRadius() {
        return config.getDouble("apophis.spark.radius", 5);
    }

    public double apophisSparkExplosionRadius() {
        return config.getDouble("apophis.spark.explosion_radius", 5);
    }

    public int apophisXpMultiplierSpark() {
        return config.getInt("apophis.spark.multiplier_xp", 4);
    }

    public boolean enableThief() {
        return config.getBoolean("thief.enabled", false);
    }

    public boolean enableBetterTeams() {
        return false;
    }

    public boolean betterTeamsTrustAllies() {
        return false;
    }
}
