package com.catadmirer.infuse.inventories;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.managers.RecipeManager;
import com.catadmirer.infuse.text.Message;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Brewing stand crafting GUI. Reuses the vanilla 9x6 container menu so no client mod is needed:
 * the 3x3 grid maps to slots 0-2 / 9-11 / 18-20 and the result lives in slot 13.
 */
public class InfuseCraftingMenu extends AbstractContainerMenu {
    public static final Component TITLE = Component.literal("Effect Crafting");

    /** Slot indices inside the GUI, row-major 3x3. */
    public static final int[] GRID_SLOTS = {0, 1, 2, 9, 10, 11, 18, 19, 20};
    public static final int RESULT_SLOT = 13;

    private final SimpleContainer container = new SimpleContainer(54) {
        @Override
        public void setChanged() {
            super.setChanged();

            // Guards against the recursion refreshResult -> setItem -> setChanged -> refreshResult
            if (!InfuseCraftingMenu.this.refreshing) {
                InfuseCraftingMenu.this.refreshResult();
            }
        }
    };

    private final ServerPlayer owner;
    private InfuseEffect pending;
    private boolean refreshing;
    private boolean decorating;

    public InfuseCraftingMenu(int syncId, Inventory playerInventory, ServerPlayer owner) {
        super(MenuType.GENERIC_9x6, syncId);
        this.owner = owner;

        for (int row = 0; row < 6; row++) {
            for (int column = 0; column < 9; column++) {
                int index = row * 9 + column;

                if (isGrid(index)) {
                    this.addSlot(new Slot(container, index, 8 + column * 18, 18 + row * 18, Slot.Section.CONTAINER));
                } else if (index == RESULT_SLOT) {
                    this.addSlot(new Slot(container, index, 8 + column * 18, 18 + row * 18, Slot.Section.CONTAINER) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return false;
                        }

                        @Override
                        public void onTake(Player player, ItemStack stack) {
                            handleCraft(stack);
                        }
                    });
                } else {
                    this.addSlot(new Slot(container, index, 8 + column * 18, 18 + row * 18, Slot.Section.CONTAINER) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return false;
                        }

                        @Override
                        public boolean mayPickup(Player player) {
                            return false;
                        }
                    });
                }
            }
        }

        // Player inventory, matching the vanilla layout for this menu type
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9, 8 + column * 18, 140 + row * 18, Slot.Section.INVENTORY));
            }
        }

        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, 198, Slot.Section.HOTBAR));
        }

        fillDecorations();
    }

    private static boolean isGrid(int index) {
        for (int slot : GRID_SLOTS) {
            if (slot == index) return true;
        }

        return false;
    }

    private void fillDecorations() {
        ItemStack pane = new ItemStack(net.minecraft.world.item.Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.GRAY));
        pane.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, false, new java.util.LinkedHashSet<>()));

        decorating = true;
        try {
            for (int i = 0; i < 54; i++) {
                if (isGrid(i) || i == RESULT_SLOT) continue;
                if (i == 4) continue;
                container.setItem(i, pane);
            }
        } finally {
            decorating = false;
        }

        refreshResult();
    }

    /** Recomputes the result slot from the current grid contents. */
    public void refreshResult() {
        if (decorating || refreshing) return;

        refreshing = true;
        try {
            ItemStack[] grid = new ItemStack[9];
            for (int i = 0; i < 9; i++) {
                grid[i] = container.getItem(GRID_SLOTS[i]);
            }

            RecipeManager.Recipe recipe = Infuse.getInstance().recipes().find(grid);
            ItemStack result = recipe == null ? ItemStack.EMPTY : recipe.effect().createItem();

            pending = recipe == null ? null : recipe.effect();

            // Only touch the container when the result actually changed, so setChanged()
            // never re-triggers an update loop.
            ItemStack current = container.getItem(RESULT_SLOT);
            if (!ItemStack.matches(current, result)) {
                container.setItem(RESULT_SLOT, result);
            }
        } finally {
            refreshing = false;
        }
    }

    private void handleCraft(ItemStack result) {
        if (pending == null) return;

        try {
            craft();
        } catch (Throwable t) {
            Infuse.LOGGER.error("Crafting an Infuse effect failed", t);
        } finally {
            refreshResult();
        }
    }

    private void craft() {
        InfuseEffect effect = pending;
        Infuse plugin = Infuse.getInstance();

        // Consume one of every ingredient
        for (int index : GRID_SLOTS) {
            ItemStack stack = container.getItem(index);
            if (stack.isEmpty()) continue;

            stack.shrink(1);
            container.setItem(index, stack.isEmpty() ? ItemStack.EMPTY : stack);
        }

        int crafted = plugin.data().getExistingCount(effect);
        plugin.data().setExistingCount(effect, crafted + 1);

        if (plugin.config().regularBroadcast()) {
            Message message = new Message(Message.MessageType.REGULAR_BROADCAST);
            message.applyPlaceholder("player", owner.getName().getString());
            message.applyPlaceholder("item", effect.getName());
            message.applyPlaceholder("x", owner.blockPosition().getX());
            message.applyPlaceholder("y", owner.blockPosition().getY());
            message.applyPlaceholder("z", owner.blockPosition().getZ());
            message.applyPlaceholder("dimension", dimensionName(owner));

            plugin.server().getPlayerList().broadcastSystemMessage(message.toComponent(), false);
        }
    }

    static String dimensionName(ServerPlayer player) {
        var dimension = player.level().dimension().identifier();

        return switch (dimension.getPath()) {
            case "overworld" -> "<green><b>Overworld";
            case "the_nether" -> "<dark_red><b>Nether";
            case "the_end" -> "<dark_purple><b>End";
            default -> "<gray>" + dimension;
        };
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        // Prevent pulling decoration items out of the GUI
        if (slotId >= 0 && slotId < 54 && !isGrid(slotId) && slotId != RESULT_SLOT) {
            return;
        }

        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Shift-clicking is deliberately unsupported to keep craft limits exact
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);

        try {
            // Give the grid contents back so nothing is lost
            for (int index : GRID_SLOTS) {
                ItemStack stack = container.getItem(index);
                if (stack.isEmpty()) continue;

                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }

                container.setItem(index, ItemStack.EMPTY);
            }
        } catch (Throwable t) {
            Infuse.LOGGER.error("Returning the crafting grid contents failed", t);
        }
    }

}
