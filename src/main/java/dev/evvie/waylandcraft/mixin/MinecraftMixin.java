package dev.evvie.waylandcraft.mixin;

import org.lwjgl.opengl.GL33;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.systems.RenderSystem;

import dev.evvie.waylandcraft.WaylandCraft;
import net.minecraft.client.Minecraft;

@Mixin(Minecraft.class)
public class MinecraftMixin {
	
	@Inject(method = "runTick", at = @At(value = "INVOKE_STRING", target = "Lcom/mojang/blaze3d/platform/Window;setErrorSection(Ljava/lang/String;)V", args = "ldc=Render"))
	public void updateRunTick(boolean doTick, CallbackInfo info) {
		// Is null when mod loading has failed and the error screen is shown
		if(WaylandCraft.instance != null) WaylandCraft.instance.update();
	}
	
	// Make the game window fully opaque, otherwise it might be see-through in a host compositor
	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay()V"))
	public void hotfixWindowTranslucency(boolean doTick, CallbackInfo info) {
		if(Minecraft.getInstance().level == null) return;
		
		RenderSystem.colorMask(false, false, false, true);
		GL33.glClearBufferfv(GL33.GL_COLOR, 0, new float[] {1.0f, 1.0f, 1.0f, 1.0f});
		RenderSystem.colorMask(true, true, true, true);
	}
	
}
