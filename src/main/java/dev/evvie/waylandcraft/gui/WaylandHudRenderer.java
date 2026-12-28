package dev.evvie.waylandcraft.gui;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraft.KeyboardCaptureMode;
import dev.evvie.waylandcraft.WaylandCraftCommon;
import dev.evvie.waylandcraft.bridge.WLCAbstractWindow.SurfaceGeometry;
import dev.evvie.waylandcraft.bridge.WLCToplevel;
import dev.evvie.waylandcraft.desktop.DesktopEntry;
import dev.evvie.waylandcraft.render.RenderUtils;
import dev.evvie.waylandcraft.render.WindowFramebuffer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import dev.evvie.waylandcraft.utils.ARGB;

public class WaylandHudRenderer {
	
	private WaylandCraft wlc;
	private static final ResourceLocation CAPTURE_TEXT = ResourceLocation.fromNamespaceAndPath(WaylandCraftCommon.MOD_ID, "capture-text");
	private static final ResourceLocation APP_ICONS = ResourceLocation.fromNamespaceAndPath(WaylandCraftCommon.MOD_ID, "app-icons");
	private static final ResourceLocation PINNED_TOPLEVEL = ResourceLocation.fromNamespaceAndPath(WaylandCraftCommon.MOD_ID, "pinned-toplevel");
	private static final ResourceLocation DND_ICON = ResourceLocation.fromNamespaceAndPath(WaylandCraftCommon.MOD_ID, "dnd-icon");
	
	public WaylandHudRenderer(WaylandCraft wlc) {
		this.wlc = wlc;
	}
	
	public void register(RegisterGuiLayersEvent event) {
		event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, APP_ICONS, this::renderAppIcons);
		event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, CAPTURE_TEXT, this::renderCaptureText);
		event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, PINNED_TOPLEVEL, this::renderPinnedToplevel);
		event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, DND_ICON, this::renderDNDIcon);
	}
	
	private void renderCaptureText(GuiGraphics context, DeltaTracker deltaTracker) {
		Font font = Minecraft.getInstance().font;
		
		if(wlc.keyboardCaptureMode == KeyboardCaptureMode.CAPTURE) {
			String text = "KEYBOARD CAPTURED [PRESS ESCAPE]";
			context.drawString(font, text, context.guiWidth() - font.width(text) - 10, 30, Color.red.getRGB(), true);
		}
		else if(wlc.keyboardCaptureMode == KeyboardCaptureMode.HARD_CAPTURE) {
			String text = "KEYBOARD CAPTURED [PRESS ALT+Q]";
			context.drawString(font, text, context.guiWidth() - font.width(text) - 10, 30, Color.red.getRGB(), true);
		}
	}
	
	private void renderAppIcons(GuiGraphics context, DeltaTracker deltaTracker) {
		int padding = 4;
		int iconSize = 16;
		int xpos = 2;
		int ypos = context.guiHeight() - iconSize - 4;
		Font font = Minecraft.getInstance().font;
		
		WLCToplevel[] toplevels = wlc.bridge.getMappedToplevels();
		if(toplevels.length == 0) return;
		
		ArrayList<HudAppIcon> icons = new ArrayList<HudAppIcon>();
		for(WLCToplevel toplevel : toplevels) {
			boolean focused = toplevel == wlc.bridge.getMostRecentFocus();
			Optional<HudAppIcon> opt = icons.stream().filter((i) -> Objects.equals(i.appId, toplevel.appID)).findFirst();
			if(opt.isPresent()) {
				HudAppIcon h = opt.get();
				h.count++;
				if(focused) h.focused = true;
			}
			else {
				String title = toplevel.title;
				ResourceLocation ident = ResourceLocation.fromNamespaceAndPath(WaylandCraftCommon.MOD_ID, "textures/item/window.png");
				
				DesktopEntry entry = wlc.xdgManager.forAppId(toplevel.appID);
				if(entry != null) {
					if(title == null) title = entry.name;
					if(entry.getIcon() != null) ident = entry.getIcon();
				}
				
				if(title == null) title = toplevel.appID;
				if(title == null) title = "<unknown>";
				
				HudAppIcon h = new HudAppIcon(toplevel.appID, title, ident);
				if(focused) h.focused = true;
				icons.add(h);
			}
		}
		
		int width = icons.size() * iconSize + (icons.size() - 1) * padding + 2;
		int color = Color.white.getRGB();
		context.fillGradient(xpos - 2, context.guiHeight() - 8, xpos + width + 2, context.guiHeight(), ARGB.color(0, color), ARGB.color(0.3f, color));
		
		for(HudAppIcon icon : icons) {
			RenderUtils.blit(context, icon.identifier, xpos, ypos, xpos + iconSize, ypos + iconSize);
			if(icon.count > 1) {
				String count = "" + icon.count;
				int w = font.width(count);
				context.drawString(font, "" + icon.count, xpos + iconSize - w + padding + 1, context.guiHeight() - font.lineHeight, Color.white.getRGB(), false);
			}
			
			if(icon.focused) {
				context.fill(xpos + iconSize / 4, ypos + iconSize + 1, xpos + iconSize * 3 / 4, ypos + iconSize + 2, ARGB.color(0.7f, color));
			}
			
			xpos += iconSize + padding;
		}
	}
	
	private static class HudAppIcon {
		public String appId;
		@SuppressWarnings("unused")
		public String title;
		public ResourceLocation identifier;
		public int count;
		public boolean focused = false;
		
		public HudAppIcon(String appId, String title, ResourceLocation identifier) {
			this.appId = appId;
			this.title = title;
			this.identifier = identifier;
			this.count = 1;
		}
	}
	
	private void renderPinnedToplevel(GuiGraphics context, DeltaTracker deltaTracker) {
		int guiScale = (int) Minecraft.getInstance().getWindow().getGuiScale();
		
		if(wlc.pinnedToplevel != null && !wlc.pinnedToplevel.isAlive()) wlc.pinnedToplevel = null;
		if(wlc.pinnedToplevel != null) {
			WindowFramebuffer buf = wlc.pinnedToplevel.getFramebuffer();
			if(buf == null) return;
			
			SurfaceGeometry geometry = wlc.pinnedToplevel.geometry;
			
			int x = -buf.getXOff() - geometry.x();
			int y = -buf.getYOff() - geometry.y();
			int w = buf.getWidth();
			int h = buf.getHeight();
			
			PoseStack stack = context.pose();
			stack.pushPose();
			stack.scale(1.0f / guiScale * 0.5f, 1.0f / guiScale * 0.5f, 1.0f);
			RenderUtils.renderFramebuffer2D(context, buf, x, y, w, h);
			stack.popPose();
		}
	}
	
	private void renderDNDIcon(GuiGraphics context, DeltaTracker tracker) {
		int guiScale = (int) Minecraft.getInstance().getWindow().getGuiScale();
		
		if(wlc.dndIcon == null) return;
		if(!wlc.dndIcon.isAlive()) {
			wlc.dndIcon = null;
			return;
		}
		
		WindowFramebuffer buf = wlc.dndIcon.getFramebuffer();
		if(buf == null) return;
		
		int x = -buf.getXOff();
		int y = -buf.getYOff();
		int w = buf.getWidth();
		int h = buf.getHeight();
		
		PoseStack stack = context.pose();
		stack.pushPose();
		stack.translate(context.guiWidth() / 2, context.guiHeight() / 2, 0);
		stack.scale(1.0f / guiScale, 1.0f / guiScale, 1.0f);
		RenderUtils.renderFramebuffer2D(context, buf, x, y, w, h);
		stack.popPose();
	}
	
}
