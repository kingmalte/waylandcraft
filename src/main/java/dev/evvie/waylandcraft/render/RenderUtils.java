package dev.evvie.waylandcraft.render;

import java.util.function.Function;
import java.util.function.Supplier;

import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.evvie.waylandcraft.compat.IrisCompat;
import dev.evvie.waylandcraft.utils.ARGB;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public class RenderUtils {
	
	private static Function<ResourceLocation, RenderType> windowRenderType(String name, Supplier<ShaderInstance> shader, boolean translucent) {
		return Util.memoize((location) -> RenderType.create(
			name,
			DefaultVertexFormat.POSITION_TEX,
			VertexFormat.Mode.QUADS,
			RenderType.TRANSIENT_BUFFER_SIZE,
			false,
			translucent,
			RenderType.CompositeState.builder()
				.setShaderState(new RenderStateShard.ShaderStateShard(shader))
				.setTextureState(new RenderStateShard.TextureStateShard(location, false, false))
				.setTransparencyState(translucent ? RenderStateShard.TRANSLUCENT_TRANSPARENCY : RenderStateShard.NO_TRANSPARENCY)
				.createCompositeState(false)
		));
	}
	
	public static final Function<ResourceLocation, RenderType> WINDOW_CUTOUT = windowRenderType("window_cutout", () -> WaylandCraftShaders.windowCutout, false);
	public static final Function<ResourceLocation, RenderType> WINDOW_TRANSLUCENT = windowRenderType("window_translucent", () -> WaylandCraftShaders.windowTranslucent, true);
	public static final Function<ResourceLocation, RenderType> WINDOW_CUTOUT_BACKGROUND = windowRenderType("window_cutout_background", () -> WaylandCraftShaders.windowCutoutBackground, false);
	public static final Function<ResourceLocation, RenderType> WINDOW_TRANSLUCENT_BACKGROUND = windowRenderType("window_translucent_background", () -> WaylandCraftShaders.windowTranslucentBackground, true);
	
	public static void renderFramebuffer(WindowFramebuffer framebuffer, PoseStack poseStack, MultiBufferSource bufferSource, boolean cutout, Vec3 origin, Vec3 spanX, Vec3 spanY) {
		if(!framebuffer.isValid()) return;
		
		Pose pose = poseStack.last();
		ResourceLocation texture = framebuffer.getTextureLocation();
		
		if(IrisCompat.isShaderActive()) {
			VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityCutout(texture));
			renderQuadEntity(pose, buffer, origin, spanX, spanY, ARGB.white(1.0f), LightTexture.FULL_SKY, false);
			renderQuadEntity(pose, buffer, origin, spanX, spanY, ARGB.black(1.0f), LightTexture.FULL_SKY, true);
			return;
		}
		
		// Front quad
		RenderType front = (cutout ? WINDOW_CUTOUT : WINDOW_TRANSLUCENT).apply(texture);
		renderQuad(pose, bufferSource.getBuffer(front), origin, spanX, spanY, false);
		
		// Back quad
		RenderType back = (cutout ? WINDOW_CUTOUT_BACKGROUND : WINDOW_TRANSLUCENT_BACKGROUND).apply(texture);
		renderQuad(pose, bufferSource.getBuffer(back), origin, spanX, spanY, true);
	}
	
	private static void renderQuad(Pose pose, VertexConsumer buffer, Vec3 origin, Vec3 spanX, Vec3 spanY, boolean reverse) {
		Vec3 tl = origin;
		Vec3 bl = tl.add(spanY);
		Vec3 br = bl.add(spanX);
		Vec3 tr = tl.add(spanX);
		
		if(!reverse) {
			buffer.addVertex(pose, tl.toVector3f()).setUv(0.0f, 0.0f);
			buffer.addVertex(pose, bl.toVector3f()).setUv(0.0f, 1.0f);
			buffer.addVertex(pose, br.toVector3f()).setUv(1.0f, 1.0f);
			buffer.addVertex(pose, tr.toVector3f()).setUv(1.0f, 0.0f);
		}
		else {
			buffer.addVertex(pose, tr.toVector3f()).setUv(1.0f, 0.0f);
			buffer.addVertex(pose, br.toVector3f()).setUv(1.0f, 1.0f);
			buffer.addVertex(pose, bl.toVector3f()).setUv(0.0f, 1.0f);
			buffer.addVertex(pose, tl.toVector3f()).setUv(0.0f, 0.0f);
		}
	}
	
	private static void renderQuadEntity(Pose pose, VertexConsumer buffer, Vec3 origin, Vec3 spanX, Vec3 spanY, int color, int light, boolean reverse) {
		Vec3 tl = origin;
		Vec3 bl = tl.add(spanY);
		Vec3 br = bl.add(spanX);
		Vec3 tr = tl.add(spanX);
		Vector3f normal = spanY.cross(spanX).normalize().toVector3f();
		
		if(!reverse) {
			addEntityVertex(pose, buffer, tl, color, 0.0f, 0.0f, light, normal);
			addEntityVertex(pose, buffer, bl, color, 0.0f, 1.0f, light, normal);
			addEntityVertex(pose, buffer, br, color, 1.0f, 1.0f, light, normal);
			addEntityVertex(pose, buffer, tr, color, 1.0f, 0.0f, light, normal);
		}
		else {
			addEntityVertex(pose, buffer, tr, color, 1.0f, 0.0f, light, normal);
			addEntityVertex(pose, buffer, br, color, 1.0f, 1.0f, light, normal);
			addEntityVertex(pose, buffer, bl, color, 0.0f, 1.0f, light, normal);
			addEntityVertex(pose, buffer, tl, color, 0.0f, 0.0f, light, normal);
		}
	}
	
	private static void addEntityVertex(Pose pose, VertexConsumer buffer, Vec3 pos, int color, float u, float v, int light, Vector3f normal) {
		buffer.addVertex(pose, pos.toVector3f())
			.setColor(color)
			.setUv(u, v)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(light)
			.setNormal(pose, normal.x, normal.y, normal.z);
	}
	
	// Blits an entire texture to the specified gui region with alpha blending
	public static void blit(GuiGraphics context, ResourceLocation texture, int x1, int y1, int x2, int y2) {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		context.blit(texture, x1, y1, x2 - x1, y2 - y1, 0.0f, 0.0f, 1, 1, 1, 1);
		RenderSystem.disableBlend();
	}
	
	public static void renderFramebuffer2D(GuiGraphics context, WindowFramebuffer framebuffer, int x, int y, int w, int h) {
		if(!framebuffer.isValid()) return;
		blit(context, framebuffer.getTextureLocation(), x, y, x + w, y + h);
	}
	
	public static void renderLineStrip(PoseStack poseStack, MultiBufferSource bufferSource, Vec3[] points, int color) {
		Pose pose = poseStack.last();
		VertexConsumer buffer = bufferSource.getBuffer(RenderType.lines());
		
		for(int i = 1; i < points.length; i++) {
			Vec3 start = points[i - 1];
			Vec3 end = points[i];
			Vector3f normal = end.subtract(start).normalize().toVector3f();
			
			buffer.addVertex(pose, start.toVector3f()).setColor(color).setNormal(pose, normal.x, normal.y, normal.z);
			buffer.addVertex(pose, end.toVector3f()).setColor(color).setNormal(pose, normal.x, normal.y, normal.z);
		}
	}
	
}
