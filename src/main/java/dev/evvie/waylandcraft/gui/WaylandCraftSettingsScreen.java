package dev.evvie.waylandcraft.gui;

import java.util.ArrayList;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.settings.WaylandCraftSettings;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class WaylandCraftSettingsScreen extends Screen {
	
	private WaylandCraft wlc;
	private ScrollableSettingsList list;
	
	private ArrayList<SettingsWidget> settingsWidgets = new ArrayList<>();
	
	public WaylandCraftSettingsScreen(WaylandCraft wlc) {
		super(Component.literal("Waylandcraft Settings"));
		
		this.wlc = wlc;
	}
	
	@Override
	protected void init() {
		createSettings();
		
		FrameLayout header = new FrameLayout(0, 0, width, 25);
		header.addChild(new StringWidget(title, font), LayoutSettings.defaults().align(0.5f, 0.5f));
		header.arrangeElements();
		header.visitWidgets((w) -> addRenderableWidget(w));
		
		list = new ScrollableSettingsList(width / 2 - SettingsWidget.WIDTH / 2, 50, height - 75, settingsWidgets);
		addRenderableWidget(list);
	}
	
	@Override
	public void removed() {
		for(SettingsWidget widget : settingsWidgets) {
			widget.saveValue();
		}
	}
	
	public void createBooleanSettingsWidget(String settingName, Component message) {
		SettingsWidget widget = SettingsWidget.createBooleanWidget(wlc, settingName, message);
		settingsWidgets.add(widget);
	}
	
	public void createIntSettingsWidget(String settingName, Component message) {
		SettingsWidget widget = SettingsWidget.createIntWidget(wlc, settingName, message);
		settingsWidgets.add(widget);
	}
	
	public void createTextSettingsWidget(String settingName, Component message) {
		SettingsWidget widget = SettingsWidget.createTextWidget(wlc, settingName, message);
		settingsWidgets.add(widget);
	}
	
	private void createSettings() {
		settingsWidgets.clear();
		
		createIntSettingsWidget(WaylandCraftSettings.PIXELS_PER_BLOCK, Component.literal("Window display pixels per block"));
		createBooleanSettingsWidget(WaylandCraftSettings.FOCUS_ON_HOVER, Component.literal("Focus windows when hovered"));
		createTextSettingsWidget(WaylandCraftSettings.TERMINAL_CHOICE, Component.literal("Default terminal"));
		createBooleanSettingsWidget(WaylandCraftSettings.DETACH_CURSOR, Component.literal("Detach cursor in capture mode"));
		createBooleanSettingsWidget(WaylandCraftSettings.GIVE_ITEMS, Component.literal("Automatically give windows as items"));
		createBooleanSettingsWidget(WaylandCraftSettings.SEPARATE_PROFILES, Component.literal("Separate in-game app profiles"));
	}
	
}
