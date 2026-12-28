package dev.evvie.waylandcraft.mixin;

import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import dev.evvie.waylandcraft.WaylandCraft;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
	
	@WrapMethod(method = "keyPress")
	private void handleKeyPress(long windowHandle, int key, int scancode, int action, int modifiers, Operation<Void> original) {
		if(WaylandCraft.instance != null && windowHandle == Minecraft.getInstance().getWindow().getWindow()) {
			int waylandScancode = WaylandCraft.correctScancode(scancode);
			updateInternal(waylandScancode, action);
			
			boolean canCapture = Minecraft.getInstance().level != null && Minecraft.getInstance().screen == null;
			if(canCapture && WaylandCraft.instance.onKeyPress(windowHandle, key, waylandScancode, action, modifiers)) {
				// Key press has been consumed
				return;
			}
		}
		
		original.call(windowHandle, key, scancode, action, modifiers);
	}
	
	private void updateInternal(int scancode, int action) {
		if(WaylandCraft.instance.bridge == null) return;
		if(action != GLFW.GLFW_PRESS && action != GLFW.GLFW_RELEASE) return;
		
		WaylandCraft.instance.bridge.internalKeyUpdate(scancode, action == GLFW.GLFW_PRESS);
	}
	
}
