package dev.evvie.waylandcraft.render;

import java.io.IOException;
import java.util.function.Consumer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;

import dev.evvie.waylandcraft.WaylandCraftCommon;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

public class WaylandCraftShaders {
	
	// Shaders for compositing surfaces into a window framebuffer
	public static ShaderInstance windowSurface;
	public static ShaderInstance windowUnpremultiply;
	public static ShaderInstance windowBlit;
	public static ShaderInstance windowDamage;
	
	// Shaders for drawing window framebuffers in the world
	public static ShaderInstance windowCutout;
	public static ShaderInstance windowTranslucent;
	public static ShaderInstance windowCutoutBackground;
	public static ShaderInstance windowTranslucentBackground;
	
	private static boolean loaded = false;
	
	public static void register(RegisterShadersEvent event) {
		register(event, "window_surface", (s) -> windowSurface = s);
		register(event, "window_unpremultiply", (s) -> windowUnpremultiply = s);
		register(event, "window_blit", (s) -> windowBlit = s);
		register(event, "window_damage", (s) -> windowDamage = s);
		
		register(event, "rendertype_window_cutout", (s) -> windowCutout = s);
		register(event, "rendertype_window_translucent", (s) -> windowTranslucent = s);
		register(event, "rendertype_window_cutout_background", (s) -> windowCutoutBackground = s);
		register(event, "rendertype_window_translucent_background", (s) -> {
			windowTranslucentBackground = s;
			loaded = true;
		});
	}
	
	private static void register(RegisterShadersEvent event, String name, Consumer<ShaderInstance> onLoaded) {
		ResourceLocation location = ResourceLocation.fromNamespaceAndPath(WaylandCraftCommon.MOD_ID, name);
		try {
			event.registerShader(new ShaderInstance(event.getResourceProvider(), location, DefaultVertexFormat.POSITION_TEX), onLoaded);
		} catch(IOException e) {
			throw new RuntimeException("Failed to load shader " + location, e);
		}
	}
	
	// Shaders only become available once the first resource reload has completed
	public static boolean areLoaded() {
		return loaded;
	}
	
}
