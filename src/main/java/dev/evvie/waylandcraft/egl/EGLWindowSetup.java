package dev.evvie.waylandcraft.egl;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.LongSupplier;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.Platform;

import dev.evvie.waylandcraft.WaylandCraftCommon;
import net.neoforged.fml.loading.ImmediateWindowHandler;

/* Makes sure that the game window uses an EGL context, which is required for dmabufs.
 * 
 * NeoForge opens its early loading window before any mods are loaded. On X11 that window always has a GLX context, which
 * can't be changed (or shared with EGL) later on, so it has to be replaced by a new window. From that point on the regular
 * loading screen is used, exactly as if `earlyWindowControl` was disabled in config/fml.toml.
 */
public class EGLWindowSetup {
	
	// Called in place of the original window creation. Window hints for the game window must already be set.
	public static long createWindow(LongSupplier original) {
		if(Platform.get() != Platform.LINUX) return original.getAsLong();
		
		// GLFW always uses EGL on Wayland
		if(GLFW.glfwGetPlatform() == GLFW.GLFW_PLATFORM_WAYLAND) return original.getAsLong();
		
		GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_CREATION_API, GLFW.GLFW_EGL_CONTEXT_API);
		long window = original.getAsLong();
		
		if(GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_CONTEXT_CREATION_API) == GLFW.GLFW_EGL_CONTEXT_API) return window;
		
		try {
			closeEarlyWindow();
		} catch(ReflectiveOperationException | RuntimeException e) {
			WaylandCraftCommon.LOGGER.error("Failed to replace the NeoForge early loading window! Set earlyWindowControl = false in config/fml.toml", e);
			return window;
		}
		
		WaylandCraftCommon.LOGGER.info("Replacing NeoForge early loading window with an EGL window");
		GLFW.glfwMakeContextCurrent(0);
		GLFW.glfwDestroyWindow(window);
		
		// This now goes to the fallback provider, which creates a new window with the current window hints
		return original.getAsLong();
	}
	
	// Free all resources of the early window (except for the window itself) and switch to the fallback window provider
	private static void closeEarlyWindow() throws ReflectiveOperationException {
		Field providerField = ImmediateWindowHandler.class.getDeclaredField("provider");
		providerField.setAccessible(true);
		Object earlyProvider = providerField.get(null);
		
		Class<?> fallbackClass = Class.forName(ImmediateWindowHandler.class.getName() + "$DummyProvider", true, ImmediateWindowHandler.class.getClassLoader());
		Constructor<?> constructor = fallbackClass.getDeclaredConstructor();
		constructor.setAccessible(true);
		
		providerField.set(null, constructor.newInstance());
		ImmediateWindowHandler.acceptGameLayer(EGLWindowSetup.class.getModule().getLayer());
		
		try {
			Method close = earlyProvider.getClass().getMethod("close");
			GL.createCapabilities();
			close.invoke(earlyProvider);
		} catch(ReflectiveOperationException e) {
			// Not fatal, only leaks an idle thread
			WaylandCraftCommon.LOGGER.warn("Failed to clean up early loading window", e);
		} finally {
			GL.setCapabilities(null);
		}
	}
	
}
