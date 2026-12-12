package com.catadmirer.infuse.effects;

import net.minecraft.world.BossEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Effect ids, colours and GUI background items, mirrored from the original plugin. */
public final class EffectConstants {
    private EffectConstants() {
    }

    public static final class Id {
        public static final int EMERALD = 0;
        public static final int ENDER = 1;
        public static final int FEATHER = 2;
        public static final int FIRE = 3;
        public static final int FROST = 4;
        public static final int HASTE = 5;
        public static final int HEART = 6;
        public static final int INVIS = 7;
        public static final int OCEAN = 8;
        public static final int REGEN = 9;
        public static final int SPEED = 10;
        public static final int STRENGTH = 11;
        public static final int THUNDER = 12;
        public static final int APOPHIS = 13;
        public static final int THIEF = 14;

        private Id() {
        }
    }

    public static final class Background {
        public static final Item EMERALD = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.LIME);
        public static final Item ENDER = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.PURPLE);
        public static final Item FEATHER = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.WHITE);
        public static final Item FIRE = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.ORANGE);
        public static final Item FROST = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE);
        public static final Item HASTE = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.ORANGE);
        public static final Item HEART = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.RED);
        public static final Item INVIS = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.LIGHT_GRAY);
        public static final Item OCEAN = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.BLUE);
        public static final Item REGEN = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.RED);
        public static final Item SPEED = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE);
        public static final Item STRENGTH = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.RED);
        public static final Item THUNDER = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.YELLOW);
        public static final Item APOPHIS = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.MAGENTA);
        public static final Item THIEF = Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.RED);

        private Background() {
        }
    }

    public static final class PotionColor {
        public static final int EMERALD = 0x00FF00;
        public static final int ENDER = 0x800080;
        public static final int FEATHER = 0xBEA3CA;
        public static final int FIRE = 0xEE5522;
        public static final int FROST = 0x55FFFF;
        public static final int HASTE = 0xFFCC33;
        public static final int HEART = 0xFF0000;
        public static final int INVIS = 0xAA00AA;
        public static final int OCEAN = 0x0066FF;
        public static final int REGEN = 0xFF5555;
        public static final int SPEED = 0xEEBB77;
        public static final int STRENGTH = 0x800000;
        public static final int THUNDER = 0xFFFF00;
        public static final int APOPHIS = 0x440044;
        public static final int THIEF = 0xAA0000;

        private PotionColor() {
        }
    }

    public static final class RitualColor {
        public static final BossEvent.BossBarColor EMERALD = BossEvent.BossBarColor.GREEN;
        public static final BossEvent.BossBarColor ENDER = BossEvent.BossBarColor.PURPLE;
        public static final BossEvent.BossBarColor FEATHER = BossEvent.BossBarColor.WHITE;
        public static final BossEvent.BossBarColor FIRE = BossEvent.BossBarColor.RED;
        public static final BossEvent.BossBarColor FROST = BossEvent.BossBarColor.BLUE;
        public static final BossEvent.BossBarColor HASTE = BossEvent.BossBarColor.YELLOW;
        public static final BossEvent.BossBarColor HEART = BossEvent.BossBarColor.RED;
        public static final BossEvent.BossBarColor INVIS = BossEvent.BossBarColor.PURPLE;
        public static final BossEvent.BossBarColor OCEAN = BossEvent.BossBarColor.BLUE;
        public static final BossEvent.BossBarColor REGEN = BossEvent.BossBarColor.PINK;
        public static final BossEvent.BossBarColor SPEED = BossEvent.BossBarColor.YELLOW;
        public static final BossEvent.BossBarColor STRENGTH = BossEvent.BossBarColor.RED;
        public static final BossEvent.BossBarColor THUNDER = BossEvent.BossBarColor.RED;
        public static final BossEvent.BossBarColor APOPHIS = BossEvent.BossBarColor.PURPLE;
        public static final BossEvent.BossBarColor THIEF = BossEvent.BossBarColor.YELLOW;

        private RitualColor() {
        }
    }
}
