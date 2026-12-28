package dev.evvie.waylandcraft.network;

import java.util.ArrayList;

import dev.evvie.waylandcraft.WaylandCraftCommon;
import dev.evvie.waylandcraft.utils.IMyServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class WaylandCraftNetworking {
	
	private static final String PROTOCOL_VERSION = "1";
	
	protected static final StreamCodec<FriendlyByteBuf, long[]> LONG_ARRAY_CODEC = StreamCodec.of(FriendlyByteBuf::writeLongArray, FriendlyByteBuf::readLongArray);
	
	public static void register(RegisterPayloadHandlersEvent event) {
		// Optional, because the mod is supposed to work when it's only installed on the client or the server
		PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION).optional();
		
		registrar.playToServer(ServerboundGiveItemsPayload.TYPE, ServerboundGiveItemsPayload.CODEC, WaylandCraftCommon.instance.serverItemManager::handleGiveItemsPayload);
		registrar.playToServer(ServerboundAliveWindowsPayload.TYPE, ServerboundAliveWindowsPayload.CODEC, WaylandCraftNetworking::handleAliveWindowsPayload);
	}
	
	private static void handleAliveWindowsPayload(ServerboundAliveWindowsPayload payload, IPayloadContext ctx) {
		IMyServerPlayer plr = (IMyServerPlayer) ctx.player();
		ArrayList<Long> handles = plr.getAliveWindows();
		handles.clear();
		
		for(long handle : payload.handles()) {
			handles.add(handle);
		}
	}
	
}
