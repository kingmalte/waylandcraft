package dev.evvie.waylandcraft.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.evvie.waylandcraft.WaylandCraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	
	// Called every tick and every frame
	@Inject(method = "pick(F)V", at = @At("TAIL"))
	public void onPick(float partialTicks, CallbackInfo info) {
		WaylandCraft.instance.onPick();
	}
	
	// The game picks before it moves the camera, but windows need the up-to-date camera or they would lag behind
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V", shift = At.Shift.AFTER))
	public void afterCameraSetup(DeltaTracker deltaTracker, CallbackInfo info) {
		WaylandCraft.instance.updatePointer();
	}
	
}
