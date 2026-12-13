package com.catadmirer.infuse.mixin;

import com.catadmirer.infuse.Infuse;
import com.catadmirer.infuse.effects.InfuseEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the original plugin's {@code BlockBreakEvent} handler that let Fire users smelt the
 * blocks they mine: the vanilla drop is skipped and the smelting result is dropped instead.
 */
@Mixin(Block.class)
public abstract class FireSmeltMixin {
    @Inject(method = "playerDestroy", at = @At("HEAD"), cancellable = true)
    private void infuse$smeltDrops(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state,
                                   BlockEntity blockEntity, ItemStack tool, CallbackInfo ci) {
        if (player == null) return;

        Infuse plugin;
        try {
            plugin = Infuse.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        if (plugin.server() == null) return;

        InfuseEffect fire = InfuseEffect.getEffect(Identifier.parse("infuse:fire"));
        if (fire == null) return;
        if (!plugin.data().hasEffect(player.getUUID(), fire)) return;
        if (plugin.regions().isEffectBlocked(player, fire)) return;

        ItemStack input = new ItemStack(state.getBlock().asItem());
        if (input.isEmpty()) return;

        SingleRecipeInput recipeInput = new SingleRecipeInput(input);

        var recipe = level.getServer().getRecipeManager()
            .getRecipeFor(RecipeType.SMELTING, recipeInput, level);
        if (recipe.isEmpty()) return;

        ItemStack result = recipe.get().value().assemble(recipeInput);
        if (result.isEmpty()) return;

        ci.cancel();
        Block.popResource(level, pos, result);
    }
}
