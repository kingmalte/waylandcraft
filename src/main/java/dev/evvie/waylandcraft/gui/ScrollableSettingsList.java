package dev.evvie.waylandcraft.gui;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class ScrollableSettingsList extends AbstractContainerWidget {
	
	private static final ResourceLocation SCROLLER_SPRITE = ResourceLocation.withDefaultNamespace("widget/scroller");
	private static final ResourceLocation SCROLLER_BACKGROUND_SPRITE = ResourceLocation.withDefaultNamespace("widget/scroller_background");
	
	private static final int SPACING = 4;
	private static final int SCROLLER_GAP = 4;
	private static final int SCROLLER_WIDTH = 6;
	
	private final List<SettingsWidget> children;
	private int scroll = 0;
	private boolean draggingScroller = false;
	
	public ScrollableSettingsList(int x, int y, int height, List<SettingsWidget> children) {
		super(x, y, SettingsWidget.WIDTH + SCROLLER_GAP + SCROLLER_WIDTH, height, Component.empty());
		this.children = children;
		arrangeChildren();
	}
	
	private int contentHeight() {
		return children.size() * (SettingsWidget.HEIGHT + SPACING) - SPACING;
	}
	
	private int maxScroll() {
		return Math.max(0, contentHeight() - getHeight());
	}
	
	private int scrollerHeight() {
		return Math.max(16, getHeight() * getHeight() / contentHeight());
	}
	
	private void setScroll(double value) {
		scroll = (int) Mth.clamp(value, 0, maxScroll());
		arrangeChildren();
	}
	
	private void arrangeChildren() {
		int y = getY() - scroll;
		for(SettingsWidget widget : children) {
			widget.setPosition(getX(), y);
			y += SettingsWidget.HEIGHT + SPACING;
		}
	}
	
	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
		graphics.enableScissor(getX(), getY(), getRight(), getBottom());
		for(SettingsWidget widget : children) {
			widget.render(graphics, mouseX, mouseY, a);
		}
		graphics.disableScissor();
		
		if(maxScroll() > 0) {
			int x = getRight() - SCROLLER_WIDTH;
			int y = getY() + scroll * (getHeight() - scrollerHeight()) / maxScroll();
			graphics.blitSprite(SCROLLER_BACKGROUND_SPRITE, x, getY(), SCROLLER_WIDTH, getHeight());
			graphics.blitSprite(SCROLLER_SPRITE, x, y, SCROLLER_WIDTH, scrollerHeight());
		}
	}
	
	// Scroll to children that get focused using keyboard navigation
	@Override
	public void setFocused(@Nullable GuiEventListener listener) {
		super.setFocused(listener);
		
		if(listener instanceof SettingsWidget widget) {
			if(widget.getY() < getY()) setScroll(scroll + widget.getY() - getY());
			else if(widget.getBottom() > getBottom()) setScroll(scroll + widget.getBottom() - getBottom());
		}
	}
	
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		setScroll(scroll - scrollY * 10);
		return true;
	}
	
	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if(!isMouseOver(mouseX, mouseY)) return false;
		
		draggingScroller = button == 0 && maxScroll() > 0 && mouseX >= getRight() - SCROLLER_WIDTH;
		if(draggingScroller) return true;
		
		return super.mouseClicked(mouseX, mouseY, button);
	}
	
	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
		if(!draggingScroller) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
		
		double pos = (mouseY - getY() - scrollerHeight() / 2.0) / (getHeight() - scrollerHeight());
		setScroll(pos * maxScroll());
		return true;
	}
	
	@Override
	public List<? extends GuiEventListener> children() {
		return children;
	}
	
	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
	
}
