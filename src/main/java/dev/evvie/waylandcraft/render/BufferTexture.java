package dev.evvie.waylandcraft.render;

import java.nio.ByteBuffer;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftCommon;
import dev.evvie.waylandcraft.bridge.WLCSurface;
import dev.evvie.waylandcraft.bridge.dmabuf.Dmabuf;
import dev.evvie.waylandcraft.egl.EGL;
import dev.evvie.waylandcraft.egl.EGLHelper;

public abstract class BufferTexture {
	
	public static final int FORMAT_ARGB8888 = 0;
	public static final int FORMAT_XRGB8888 = 1;
	
	public final int width;
	public final int height;
	public final int format;
	
	public BufferTexture(int width, int height, int format) {
		this.width = width;
		this.height = height;
		this.format = format;
	}
	
	// OpenGL texture id
	public abstract int getTextureId();
	public abstract void release();
	
	public static BufferTexture createShmTexture(long ptr, int width, int height, int format, int stride) {
		return new ShmBufferTexture(ptr, width, height, format, stride);
	}
	
	public static BufferTexture createSinglePixelTexture(byte r, byte g, byte b, byte a) {
		return new SinglePixelBufferTexture(r, g, b, a);
	}
	
	public static @Nullable DmabufTexture createDmabufTexture(Dmabuf dmabuf) {
		try {
			return new DmabufTexture(dmabuf);
		} catch(DmabufImportFailedException e) {
			return null;
		}
	}
	
	// Texture that directly owns its texture id and is filled with pixel data once
	private static abstract class UploadedBufferTexture extends BufferTexture {
		
		private int id;
		
		private UploadedBufferTexture(int width, int height, int format) {
			super(width, height, format);
			
			this.id = GlStateManager._genTexture();
			CompositeRenderer.setupTexture(id, GL33.GL_NEAREST, GL33.GL_NEAREST);
		}
		
		protected void upload(int glFormat, int glType, int rowLength, long ptr) {
			GlStateManager._bindTexture(id);
			
			// A bound pixel unpack buffer would turn the data pointer into a buffer offset
			GL33.glBindBuffer(GL33.GL_PIXEL_UNPACK_BUFFER, 0);
			GlStateManager._pixelStore(GL33.GL_UNPACK_ROW_LENGTH, rowLength);
			GlStateManager._pixelStore(GL33.GL_UNPACK_SKIP_PIXELS, 0);
			GlStateManager._pixelStore(GL33.GL_UNPACK_SKIP_ROWS, 0);
			GlStateManager._pixelStore(GL33.GL_UNPACK_ALIGNMENT, 4);
			
			GL33.nglTexImage2D(GL33.GL_TEXTURE_2D, 0, GL33.GL_RGBA8, width, height, 0, glFormat, glType, ptr);
			
			// Not all of the game's texture uploads set this, so don't leave it modified
			GlStateManager._pixelStore(GL33.GL_UNPACK_ROW_LENGTH, 0);
		}
		
		@Override
		public int getTextureId() {
			return id;
		}
		
		@Override
		public void release() {
			if(id == 0) return;
			GlStateManager._deleteTexture(id);
			id = 0;
		}
		
	}
	
	private static class SinglePixelBufferTexture extends UploadedBufferTexture {
		
		private SinglePixelBufferTexture(byte r, byte g, byte b, byte a) {
			super(1, 1, FORMAT_ARGB8888);
			
			try(MemoryStack stack = MemoryStack.stackPush()) {
				ByteBuffer data = stack.bytes(r, g, b, a);
				upload(GL33.GL_RGBA, GL33.GL_UNSIGNED_BYTE, 0, MemoryUtil.memAddress(data));
			}
		}
		
	}
	
	private static class ShmBufferTexture extends UploadedBufferTexture {
		
		private ShmBufferTexture(long ptr, int width, int height, int format, int stride) {
			super(width, height, format);
			upload(GL33.GL_BGRA, GL33.GL_UNSIGNED_INT_8_8_8_8_REV, stride / 4, ptr);
		}
		
	}
	
	// Contents of the dmabuf are copied to a separate texture, so that it stays readable after the dmabuf is gone.
	public static class DmabufTexture extends BufferTexture {
		
		private final long eglImage;
		private int eglImageTex = 0;
		private RenderTarget target;
		
		private DmabufTexture(Dmabuf buf) throws DmabufImportFailedException {
			super(buf.width(), buf.height(), BufferTexture.FORMAT_ARGB8888);
			
			long dpy = EGL.getEGLDisplay();
			eglImage = EGLHelper.importDmabufToImage(dpy, buf);
			if(eglImage == EGL.EGL_NO_IMAGE) {
				WaylandCraftCommon.LOGGER.error("Failed to import dmabuf! EGL error: " + EGL.eglGetErrorString());
				throw new DmabufImportFailedException();
			}
			
			target = new TextureTarget(width, height, false, false);
			
			/* Create texture for EGLImage */
			eglImageTex = GlStateManager._genTexture();
			CompositeRenderer.setupTexture(eglImageTex, GL33.GL_NEAREST, GL33.GL_NEAREST);
			
			long glEGLImageTargetTexture2DOES = GLFW.glfwGetProcAddress("glEGLImageTargetTexture2DOES");
			JNI.invokeJV(GL33.GL_TEXTURE_2D, eglImage, glEGLImageTargetTexture2DOES);
			
			copyData();
		}
		
		// Destroys internal data when backing native dmabuf is gone
		public void freeInternal() {
			if(isGone()) throw new IllegalStateException("freeInternal() called on non-backed DmabufTexture");
			
			GlStateManager._deleteTexture(eglImageTex);
			eglImageTex = 0;
			EGL.eglDestroyImage(EGL.getEGLDisplay(), eglImage);
			
			checkTextureDestroy();
		}
		
		@Override
		public int getTextureId() {
			if(target == null) return 0;
			return target.getColorTextureId();
		}
		
		public void copyData() {
			if(isGone()) throw new IllegalStateException("copyData() called on non-backed DmabufTexture");
			
			try(CompositeRenderer renderer = new CompositeRenderer(target)) {
				renderer.drawQuad(WaylandCraftShaders.windowBlit, eglImageTex, 0, 0, width, height, 0.0f, 0.0f, 1.0f, 1.0f);
			}
		}
		
		// Returns true when this object is no longer backed by a dmabuf
		// The textures are still readable and valid until destroyTexture() is called
		public boolean isGone() {
			return eglImageTex == 0;
		}
		
		@Override
		public void release() {
			checkTextureDestroy();
		}
		
		// Checks if the renderable textures should be destroyed
		private void checkTextureDestroy() {
			if(target == null) {
				// already destroyed
				return;
			}
			
			// There are two things that need to be true to destroy the textures:
			// 1. The dmabuf has to be gone from native code
			// 2. This texture is no longer attached to any surfaces
			
			if(!isGone()) {
				// dmabuf still present in native code, don't destroy
				return;
			}
			
			for(WLCSurface surface : WaylandCraft.instance.bridge.getAllSurfaces()) {
				if(surface.getBuffer() == this) {
					// still attached, don't destroy textures
					return;
				}
			}
			
			target.destroyBuffers();
			target = null;
		}
		
	}
	
	public static class DmabufImportFailedException extends Exception {
		private static final long serialVersionUID = 1L;
	}
	
}
