package dev.evvie.waylandcraft.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import dev.evvie.waylandcraft.item.WindowItem;
import net.minecraft.client.player.LocalPlayer;

@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
	
	// Using a window item shouldn't slow down the player or stop them from sprinting
	@WrapOperation(method = {"aiStep", "canStartSprinting"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
	private boolean ignoreWindowItemUse(LocalPlayer player, Operation<Boolean> original) {
		return original.call(player) && !(player.getUseItem().getItem() instanceof WindowItem);
	}
	
}
