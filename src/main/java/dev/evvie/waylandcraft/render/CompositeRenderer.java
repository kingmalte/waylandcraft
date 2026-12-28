package dev.evvie.waylandcraft.render;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL33;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.renderer.ShaderInstance;

/* Draws textured quads into offscreen render targets.
 * 
 * Should be used in a try-with-resources block. All of the relevant OpenGL state gets reset to
 * the state that is expected by the game outside of level or gui rendering when closed.
 */
public class CompositeRenderer implements AutoCloseable {
	
	private static final Matrix4f IDENTITY = new Matrix4f();
	
	private final int prevFramebuffer;
	private final int[] prevViewport = new int[4];
	private final Matrix4f projection;
	
	// Coordinates are in pixels of the target, (0, 0) is the first pixel in texture memory
	public CompositeRenderer(RenderTarget target) {
		prevFramebuffer = GL33.glGetInteger(GL33.GL_DRAW_FRAMEBUFFER_BINDING);
		GL33.glGetIntegerv(GL33.GL_VIEWPORT, prevViewport);
		
		projection = new Matrix4f().translation(-1.0f, -1.0f, 0.0f).scale(2.0f / target.width, 2.0f / target.height, 1.0f);
		
		target.bindWrite(true);
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
		RenderSystem.disableBlend();
		RenderSystem.disableScissor();
		RenderSystem.colorMask(true, true, true, true);
	}
	
	public void clear() {
		GL33.glClearBufferfv(GL33.GL_COLOR, 0, new float[] {0.0f, 0.0f, 0.0f, 0.0f});
	}
	
	public void enablePremultipliedBlend() {
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
	}
	
	public void drawQuad(ShaderInstance shader, int texture, float x, float y, float w, float h, float u1, float v1, float u2, float v2) {
		if(shader.MODEL_VIEW_MATRIX != null) shader.MODEL_VIEW_MATRIX.set(IDENTITY);
		if(shader.PROJECTION_MATRIX != null) shader.PROJECTION_MATRIX.set(projection);
		if(texture != 0) shader.setSampler("Sampler0", texture);
		
		BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
		builder.addVertex(x, y, 0).setUv(u1, v1);
		builder.addVertex(x + w, y, 0).setUv(u2, v1);
		builder.addVertex(x + w, y + h, 0).setUv(u2, v2);
		builder.addVertex(x, y + h, 0).setUv(u1, v2);
		
		shader.apply();
		BufferUploader.draw(builder.buildOrThrow());
		shader.clear();
	}
	
	@Override
	public void close() {
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.enableDepthTest();
		
		GlStateManager._glBindFramebuffer(GL33.GL_FRAMEBUFFER, prevFramebuffer);
		GlStateManager._viewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
	}
	
	// Set filters of a texture and make sure that it doesn't get sampled outside of its bounds
	public static void setupTexture(int texture, int minFilter, int magFilter) {
		GlStateManager._bindTexture(texture);
		GlStateManager._texParameter(GL33.GL_TEXTURE_2D, GL33.GL_TEXTURE_MAX_LEVEL, 0);
		GlStateManager._texParameter(GL33.GL_TEXTURE_2D, GL33.GL_TEXTURE_MIN_LOD, 0);
		GlStateManager._texParameter(GL33.GL_TEXTURE_2D, GL33.GL_TEXTURE_MAX_LOD, 0);
		GlStateManager._texParameter(GL33.GL_TEXTURE_2D, GL33.GL_TEXTURE_WRAP_S, GL33.GL_CLAMP_TO_EDGE);
		GlStateManager._texParameter(GL33.GL_TEXTURE_2D, GL33.GL_TEXTURE_WRAP_T, GL33.GL_CLAMP_TO_EDGE);
		GlStateManager._texParameter(GL33.GL_TEXTURE_2D, GL33.GL_TEXTURE_MIN_FILTER, minFilter);
		GlStateManager._texParameter(GL33.GL_TEXTURE_2D, GL33.GL_TEXTURE_MAG_FILTER, magFilter);
	}
	
}
