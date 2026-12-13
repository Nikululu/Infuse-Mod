package com.catadmirer.infuse.mixin;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import java.util.List;
import java.util.Random;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the original plugin's {@code PrepareItemEnchantEvent} handler: Emerald and Apophis users
 * get cheaper enchantment offers with a fresh re-roll of all three slots.
 */
@Mixin(EnchantmentMenu.class)
public abstract class EmeraldEnchantMixin {
    @Shadow
    @Final
    private Container enchantSlots;

    @Shadow
    public int[] costs;

    @Shadow
    public int[] enchantClue;

    @Shadow
    public int[] levelClue;

    @Unique
    private Player infuse$player;

    @Inject(
        method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
        at = @At("RETURN")
    )
    private void infuse$capturePlayer(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
        this.infuse$player = inventory.player;
    }

    @Inject(method = "slotsChanged", at = @At("TAIL"))
    private void infuse$betterOffers(Container container, CallbackInfo ci) {
        if (!(this.infuse$player instanceof ServerPlayer player)) return;

        ItemStack stack = this.enchantSlots.getItem(0);
        if (stack.isEmpty() || !stack.isEnchantable()) return;
        if (!stack.getEnchantments().isEmpty()) return;

        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        if (plugin.server() == null) return;
        if (!infuse$hasBoost(plugin, player)) return;

        RegistryAccess access = player.registryAccess();
        IdMap<Holder<Enchantment>> byId = access.lookupOrThrow(Registries.ENCHANTMENT).asHolderIdMap();
        Random random = new Random(player.getEnchantmentSeed());
        EnchantmentMenuInvoker invoker = (EnchantmentMenuInvoker) this;

        for (int k = 0; k < 3; k++) {
            int roll = 1 + random.nextInt(8) + 7 + random.nextInt(16);

            // Same cost formula the original plugin used: cheaper than vanilla for the same tier
            int cost = k == 0 ? Math.max(roll / 3, 1) : k == 1 ? roll * 2 / 3 + 1 : Math.max(roll, 30);

            if (cost < k + 1) {
                this.costs[k] = 0;
                continue;
            }

            List<EnchantmentInstance> offers = invoker.infuse$getEnchantmentList(access, stack, k, cost);
            if (offers.isEmpty()) continue;

            EnchantmentInstance picked = offers.get(random.nextInt(offers.size()));

            this.costs[k] = cost;
            this.enchantClue[k] = byId.getId(picked.enchantment());
            this.levelClue[k] = picked.level();
        }

        ((EnchantmentMenu) (Object) this).broadcastChanges();
    }

    @Unique
    private static boolean infuse$hasBoost(Infuse plugin, ServerPlayer player) {
        for (String key : new String[] {"infuse:emerald", "infuse:apophis"}) {
            InfuseEffect effect = InfuseEffect.getEffect(Identifier.parse(key));
            if (effect == null) continue;
            if (!plugin.data().hasEffect(player.getUUID(), effect)) continue;
            if (plugin.regions().isEffectBlocked(player, effect)) continue;

            return true;
        }

        return false;
    }
}
