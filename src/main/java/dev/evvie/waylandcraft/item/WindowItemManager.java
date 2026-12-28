package dev.evvie.waylandcraft.item;

import java.util.Arrays;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.bridge.WLCToplevel;
import dev.evvie.waylandcraft.desktop.DesktopEntry;
import dev.evvie.waylandcraft.network.ServerboundAliveWindowsPayload;
import dev.evvie.waylandcraft.network.ServerboundGiveItemsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class WindowItemManager implements WindowItemInteractionProvider {
	
	private static Component UNKNOWN_WINDOW_TEXT = Component.literal("Unknown Window");
	
	// Toplevel handles last sent to the server for synchronization
	private long[] syncedToplevels = new long[0];
	
	public void giveItem(WLCToplevel toplevel) {
		send(new ServerboundGiveItemsPayload(new long[] {toplevel.getHandle()}, false));
	}
	
	public void giveItemsIfMissing(WLCToplevel... toplevels) {
		if(toplevels.length < 1) return;
		if(!WaylandCraft.instance.settings.getGiveItems()) return;
		
		long[] handles = new long[toplevels.length];
		for(int i = 0; i < toplevels.length; i++) handles[i] = toplevels[i].getHandle();
		
		syncToplevels();
		send(new ServerboundGiveItemsPayload(handles, true));
	}
	
	// Sends a payload, unless the server doesn't have the mod installed
	private static void send(CustomPacketPayload payload) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if(connection == null || !connection.hasChannel(payload)) return;
		
		PacketDistributor.sendToServer(payload);
	}
	
	public void onStartTick(ClientTickEvent.Pre event) {
		if(Minecraft.getInstance().level == null) return;
		if(WaylandCraft.instance.bridge == null) return;
		
		syncToplevels();
	}
	
	public void syncToplevels() {
		long[] handles = Arrays.stream(WaylandCraft.instance.bridge.getToplevels()).mapToLong((t) -> t.getHandle()).toArray();
		if(Arrays.equals(handles, syncedToplevels)) return;
		
		send(new ServerboundAliveWindowsPayload(handles));
		syncedToplevels = handles;
	}
	
	public void reset() {
		syncedToplevels = new long[0];
	}
	
	@Override
	public boolean isValid(ItemStack itemStack) {
		WLCToplevel toplevel = WaylandCraft.getToplevel(itemStack);
		return toplevel != null;
	}
	
	@Override
	public Component getName(ItemStack itemStack) {
		WLCToplevel toplevel = WaylandCraft.getToplevel(itemStack);
		if(toplevel == null) return UNKNOWN_WINDOW_TEXT;
		
		DesktopEntry entry = WaylandCraft.instance.xdgManager.forAppId(toplevel.appID);
		if(entry == null) return UNKNOWN_WINDOW_TEXT;
		
		String name = entry.name;
		if(name == null) return UNKNOWN_WINDOW_TEXT;
		
		return Component.literal(name);
	}
	
}
