package com.catadmirer.infuse.inventories;

import com.catadmirer.infuse.effects.InfuseEffect;
import com.catadmirer.infuse.text.MiniMessage;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TooltipDisplay;

/** Read-only overview of every registered effect, ordered like the original effect browser. */
public class EffectBrowserMenu extends AbstractContainerMenu {
    public static final Component TITLE = Component.literal("Infuse  \u00b7  Effects");

    private final SimpleContainer container = new SimpleContainer(54);

    public EffectBrowserMenu(int syncId, Inventory playerInventory, ServerPlayer owner) {
        super(MenuType.GENERIC_9x6, syncId);

        int index = 0;

        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            if (effect.isAugmented()) continue;
            index = place(index, effect.createItem());
        }

        for (InfuseEffect effect : InfuseEffect.getRegisteredEffects()) {
            if (!effect.isAugmented()) continue;
            index = place(index, effect.createItem());
        }

        fillRemaining();

        for (int slot = 0; slot < 54; slot++) {
            this.addSlot(new Slot(container, slot, 8 + (slot % 9) * 18, 18 + (slot / 9) * 18,
                Slot.Section.CONTAINER) {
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

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                    8 + column * 18, 140 + row * 18, Slot.Section.INVENTORY));
            }
        }

        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, 198, Slot.Section.HOTBAR));
        }
    }

    private int place(int index, ItemStack stack) {
        // Skip the border column so the layout stays tidy
        while (index < 54 && (index % 9 == 0 || index % 9 == 8)) {
            index++;
        }

        if (index >= 54) return index;

        container.setItem(index, stack);
        return index + 1;
    }

    private void fillRemaining() {
        ItemStack dark = new ItemStack(Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK));
        dark.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, false, new java.util.LinkedHashSet<>()));

        ItemStack mid = new ItemStack(Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY));
        mid.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, false, new java.util.LinkedHashSet<>()));

        for (int slot = 0; slot < 54; slot++) {
            if (!container.getItem(slot).isEmpty()) continue;

            boolean outer = slot < 9 || slot >= 45 || slot % 9 == 0 || slot % 9 == 8;
            container.setItem(slot, outer ? dark : mid);
        }
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player player) {
        // Display only
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    static Component hint() {
        return MiniMessage.deserialize("<gray>Craft these at a brewing stand.");
    }
}
