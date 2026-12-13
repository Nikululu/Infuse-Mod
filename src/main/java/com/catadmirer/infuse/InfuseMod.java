package com.catadmirer.infuse;

import com.catadmirer.infuse.commands.CommandRegistry;
import com.catadmirer.infuse.listeners.FabricListeners;
import com.catadmirer.infuse.listeners.PassiveLoop;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** Mod entrypoint: wires config, persistence, commands and game listeners. */
public class InfuseMod implements ModInitializer {
    private int tickCounter;

    @Override
    public void onInitialize() {
        Infuse plugin = Infuse.init();

        plugin.config().load();
        plugin.config().applyUpdates();
        plugin.data().load();
        plugin.data().applyUpdates();
        plugin.registerEffects();

        CommandRegistry.register();
        FabricListeners.register();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            plugin.onServerStarted(server);
            FabricListeners.onServerStarted(plugin);
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            PassiveLoop.clear();
            com.catadmirer.infuse.util.Ticker.clear();

            try {
                com.catadmirer.infuse.effects.Frost.restoreAll();
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Could not restore powder snow", e);
            }

            try {
                com.catadmirer.infuse.effects.Invis.restoreAll();
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Could not restore hidden armour", e);
            }

            plugin.onServerStopping();
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickCounter++;

            try {
                com.catadmirer.infuse.util.Ticker.tick();
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Scheduled task failed", e);
            }

            try {
                PassiveLoop.tickMovement(plugin);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Movement hook failed", e);
            }

            if (tickCounter % 20 != 0) return;

            try {
                com.catadmirer.infuse.effects.Ender.tickCurses();
                plugin.rituals().tick();
                PassiveLoop.tick(plugin);
            } catch (RuntimeException e) {
                Infuse.LOGGER.error("Passive loop failed", e);
            }
        });

        Infuse.LOGGER.info("Infuse {} loaded", plugin.version());
    }
}
