package com.vapor.client;

import com.vapor.client.combat.AutoMace;
import com.vapor.client.combat.mc.McCombatBridge;
import com.vapor.client.command.CommandActions;
import com.vapor.client.command.VaporCommands;
import com.vapor.client.friend.FriendService;
import com.vapor.client.module.ModuleManager;
import com.vapor.client.server.PermissionService;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VaporClient implements ClientModInitializer {
	public static final String MOD_ID = "vapor";
	public static final String NAME = "Vapor";
	public static final Logger LOGGER = LoggerFactory.getLogger(NAME);

	private static final ModuleManager MODULES = new ModuleManager();
	private static final FriendService FRIENDS = new FriendService();
	private static final PermissionService PERMISSIONS = new PermissionService();

	public static ModuleManager modules() {
		return MODULES;
	}

	public static FriendService friends() {
		return FRIENDS;
	}

	public static PermissionService permissions() {
		return PERMISSIONS;
	}

	@Override
	public void onInitializeClient() {
		MODULES.register(new AutoMace(new McCombatBridge(), FRIENDS, PERMISSIONS));

		ClientTickEvents.END_CLIENT_TICK.register(client -> MODULES.tick());
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> MODULES.worldChanged());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> MODULES.worldChanged());
		VaporCommands.register(new CommandActions(MODULES, FRIENDS, PERMISSIONS));

		LOGGER.info("{} loaded with {} modules.", NAME, MODULES.all().size());
	}
}
