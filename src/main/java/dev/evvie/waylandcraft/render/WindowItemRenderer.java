package dev.evvie.waylandcraft.render;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftCommon;
import dev.evvie.waylandcraft.bridge.WLCToplevel;
import dev.evvie.waylandcraft.desktop.DesktopEntry;
import dev.evvie.waylandcraft.item.WindowItem;
import dev.evvie.waylandcraft.utils.ARGB;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

// Renders window items as the icon of the application that the window belongs to
public class WindowItemRenderer extends BlockEntityWithoutLevelRenderer {
	
	// Item model predicate, selects the custom rendered model when an icon is available
	private static final ResourceLocation HAS_ICON_PROPERTY = ResourceLocation.fromNamespaceAndPath(WaylandCraftCommon.MOD_ID, "has_icon");
	
	private WindowItemRenderer(Minecraft minecraft) {
		super(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels());
	}
	
	// Must be called on the main thread
	public static void registerProperties() {
		ItemProperties.register(WindowItem.WINDOW.get(), HAS_ICON_PROPERTY, (item, level, entity, seed) -> getIcon(item) != null ? 1.0f : 0.0f);
	}
	
	public static void registerExtensions(RegisterClientExtensionsEvent event) {
		event.registerItem(new IClientItemExtensions() {
			
			private WindowItemRenderer renderer = null;
			
			@Override
			public BlockEntityWithoutLevelRenderer getCustomRenderer() {
				if(renderer == null) renderer = new WindowItemRenderer(Minecraft.getInstance());
				return renderer;
			}
			
		}, WindowItem.WINDOW);
	}
	
	private static @Nullable ResourceLocation getIcon(ItemStack item) {
		WLCToplevel toplevel = WaylandCraft.getToplevel(item);
		if(toplevel == null) return null;
		
		DesktopEntry entry = WaylandCraft.instance.xdgManager.forAppId(toplevel.appID);
		if(entry == null) return null;
		
		return entry.getIcon();
	}
	
	@Override
	public void renderByItem(ItemStack item, ItemDisplayContext displayContext, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay) {
		ResourceLocation icon = getIcon(item);
		if(icon == null) return;
		
		poseStack.pushPose();
		poseStack.translate(0, 0, 0.5);
		
		Pose pose = poseStack.last();
		VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityTranslucentCull(icon));
		
		// Front quad
		addVertex(pose, buffer, 0, 1, light, overlay);
		addVertex(pose, buffer, 0, 0, light, overlay);
		addVertex(pose, buffer, 1, 0, light, overlay);
		addVertex(pose, buffer, 1, 1, light, overlay);
		
		// Back quad
		addVertex(pose, buffer, 0, 1, light, overlay);
		addVertex(pose, buffer, 1, 1, light, overlay);
		addVertex(pose, buffer, 1, 0, light, overlay);
		addVertex(pose, buffer, 0, 0, light, overlay);
		
		poseStack.popPose();
	}
	
	private static void addVertex(Pose pose, VertexConsumer buffer, float x, float y, int light, int overlay) {
		buffer.addVertex(pose, x, y, 0)
			.setColor(ARGB.white(1.0f))
			.setUv(x, 1 - y)
			.setOverlay(overlay)
			.setLight(light)
			.setNormal(pose, 0, 0, 1);
	}
	
}
