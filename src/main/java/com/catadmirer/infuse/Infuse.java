package com.catadmirer.infuse;

import com.catadmirer.infuse.config.MainConfig;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.listeners.HitTracker;
import com.catadmirer.infuse.managers.CooldownManager;
import com.catadmirer.infuse.managers.CraftingQueue;
import com.catadmirer.infuse.managers.DataManager;
import com.catadmirer.infuse.managers.EffectManager;
import com.catadmirer.infuse.managers.RecipeManager;
import com.catadmirer.infuse.managers.RitualManager;
import com.catadmirer.infuse.regions.BasicRegionBlocker;
import com.catadmirer.infuse.regions.RegionBlocker;
import com.catadmirer.infuse.trust.TrustManager;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Central service locator for the mod. The Fabric equivalent of the original plugin singleton.
 */
public final class Infuse {
    public static final Logger LOGGER = LoggerFactory.getLogger("Infuse");
    public static final String MOD_ID = "infuse";

    /** Custom-data key holding the effect id of an effect potion. */
    public static final String CUSTOM_DATA_EFFECT = "infuse_effect";
    /** Custom-data key set when an equipped effect is augmented. */
    public static final String CUSTOM_DATA_AUG = "infuse_aug";

    private static Infuse instance;

    private final MainConfig mainConfig;
    private final DataManager dataManager;
    private final EffectManager effectManager;
    private final RecipeManager recipeManager;
    private final HitTracker hitTracker;
    private final RitualManager ritualManager;
    private final CraftingQueue craftingQueue;
    private RegionBlocker regionBlocker;
    private TrustManager trustManager;
    private MinecraftServer server;

    private Infuse() {
        this.mainConfig = new MainConfig(dataFolder());
        this.dataManager = new DataManager(dataFolder());
        this.effectManager = new EffectManager(this);
        this.recipeManager = new RecipeManager();
        this.hitTracker = new HitTracker();
        this.ritualManager = new RitualManager(this);
        this.craftingQueue = new CraftingQueue(dataFolder().resolve("data/playerdata.yml"));
    }

    public static Infuse init() {
        if (instance == null) {
            instance = new Infuse();
        }

        return instance;
    }

    public static Infuse getInstance() {
        if (instance == null) {
            throw new IllegalStateException("Infuse has not been initialized yet");
        }

        return instance;
    }

    /** Folder for all persistent mod data: {@code <server>/config/infuse}. */
    public static Path dataFolder() {
        return FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
    }

    public void onServerStarted(MinecraftServer server) {
        this.server = server;
        this.regionBlocker = new BasicRegionBlocker(this);
        this.regionBlocker.init();
        this.trustManager = dataManager;

        CooldownManager.restore(dataManager.loadCooldowns());
        effectManager.restoreEquippedEffects();
        craftingQueue.load();
    }

    public void onServerStopping() {
        CooldownManager.cleanupAllExpiredCooldowns();
        dataManager.saveCooldowns(CooldownManager.snapshot());
        craftingQueue.save();
        dataManager.save();
        ritualManager.stopRitual();

        // Make sure nobody stays hidden from the tab list after a restart
        com.catadmirer.infuse.effects.Invis.clearHidden();
        for (var player : server.getPlayerList().getPlayers()) {
            com.catadmirer.infuse.util.Vanish.showToAll(player);
        }
    }

    public MinecraftServer server() {
        return server;
    }

    public String version() {
        return FabricLoader.getInstance()
            .getModContainer(MOD_ID)
            .map(c -> c.getMetadata().getVersion().getFriendlyString())
            .orElse("unknown");
    }

    public MainConfig config() {
        return mainConfig;
    }

    public DataManager data() {
        return dataManager;
    }

    public EffectManager effects() {
        return effectManager;
    }

    public RecipeManager recipes() {
        return recipeManager;
    }

    public HitTracker hits() {
        return hitTracker;
    }

    public RitualManager rituals() {
        return ritualManager;
    }

    public CraftingQueue craftingQueue() {
        return craftingQueue;
    }

    public TrustManager trust() {
        return trustManager;
    }

    public RegionBlocker regions() {
        return regionBlocker;
    }

    /** Registers every effect type that is enabled in the config. */
    public void registerEffects() {
        InfuseEffect.registerBuiltins();
    }
}
