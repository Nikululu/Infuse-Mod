package com.catadmirer.infuse.inventories;

import com.catadmirer.infuse.Infuse;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.BrewingStandBlock;

/** Opens the Infuse crafting GUI from a brewing stand. */
public final class CraftingGui {
    private CraftingGui() {
    }

    /** Opens the read-only effect overview used by {@code /infuse gui}. */
    public static void openBrowser(ServerPlayer player) {
        try {
            player.openMenu(new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return EffectBrowserMenu.TITLE;
                }

                @Override
                public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player viewer) {
                    return new EffectBrowserMenu(syncId, inventory, player);
                }
            });
        } catch (Throwable t) {
            Infuse.LOGGER.error("Could not open the effect browser for {}", player.getName().getString(), t);
        }
    }

    public static void open(ServerPlayer player, BlockPos pos) {        try {
            Infuse.getInstance().recipes().load();

            player.openMenu(new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return InfuseCraftingMenu.TITLE;
                }

                @Override
                public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player viewer) {
                    return new InfuseCraftingMenu(syncId, inventory, player, (net.minecraft.server.level.ServerLevel) player.level(), pos);
                }
            });
        } catch (Throwable t) {
            // A broken GUI must never take the server thread down
            Infuse.LOGGER.error("Could not open the Infuse crafting menu for {}", player.getName().getString(), t);
            player.sendSystemMessage(Component.literal("Could not open the crafting menu. Check the server log."));
        }
    }
}
