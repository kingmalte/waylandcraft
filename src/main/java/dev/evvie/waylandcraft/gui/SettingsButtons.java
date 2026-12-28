package dev.evvie.waylandcraft.gui;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.WaylandCraftCommon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ScreenEvent;

// Adds buttons that open the settings screen to the title and pause screens
public class SettingsButtons {
	
	private static final Component OPTIONS = Component.translatable("menu.options");
	
	public static void onScreenInit(ScreenEvent.Init.Post event) {
		Screen screen = event.getScreen();
		if(!(screen instanceof TitleScreen || screen instanceof PauseScreen)) return;
		
		for(GuiEventListener listener : event.getListenersList()) {
			if(!(listener instanceof AbstractWidget widget) || !widget.getMessage().equals(OPTIONS)) continue;
			
			// On the title screen, the place next to the options button is already used for the language button
			int y = widget.getY() - (screen instanceof TitleScreen ? 24 : 0);
			event.addListener(createButton(widget.getX() - 24, y));
			break;
		}
	}
	
	private static SpriteIconButton createButton(int x, int y) {
		SpriteIconButton button = SpriteIconButton
				.builder(Component.literal("waylandcraft"), (b) -> Minecraft.getInstance().setScreen(new WaylandCraftSettingsScreen(WaylandCraft.instance)), true)
				.sprite(ResourceLocation.fromNamespaceAndPath(WaylandCraftCommon.MOD_ID, "logo"), 16, 16)
				.width(20)
				.build();
		button.setPosition(x, y);
		return button;
	}
	
}
