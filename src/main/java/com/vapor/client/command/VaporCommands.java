package com.vapor.client.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;

/** Registers /client commands. Thin wrapper: all logic lives in CommandActions. */
public final class VaporCommands {
	private VaporCommands() {
	}

	public static void register(CommandActions actions) {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
			ClientCommandManager.literal("client")
				.then(ClientCommandManager.literal("toggle")
					.then(ClientCommandManager.argument("module", StringArgumentType.word())
						.executes(c -> reply(c.getSource(), actions.toggle(StringArgumentType.getString(c, "module"))))))
				.then(ClientCommandManager.literal("friend")
					.then(ClientCommandManager.literal("add")
						.then(ClientCommandManager.argument("name", StringArgumentType.word())
							.executes(c -> reply(c.getSource(), actions.friendAdd(StringArgumentType.getString(c, "name"))))))
					.then(ClientCommandManager.literal("remove")
						.then(ClientCommandManager.argument("name", StringArgumentType.word())
							.executes(c -> reply(c.getSource(), actions.friendRemove(StringArgumentType.getString(c, "name"))))))
					.then(ClientCommandManager.literal("list")
						.executes(c -> reply(c.getSource(), actions.friendList()))))
				.then(ClientCommandManager.literal("permit")
					.then(ClientCommandManager.literal("add")
						.then(ClientCommandManager.argument("address", StringArgumentType.word())
							.executes(c -> reply(c.getSource(), actions.permitAdd(StringArgumentType.getString(c, "address"))))))
					.then(ClientCommandManager.literal("remove")
						.then(ClientCommandManager.argument("address", StringArgumentType.word())
							.executes(c -> reply(c.getSource(), actions.permitRemove(StringArgumentType.getString(c, "address"))))))
					.then(ClientCommandManager.literal("list")
						.executes(c -> reply(c.getSource(), actions.permitList()))))));
	}

	private static int reply(FabricClientCommandSource source, String message) {
		source.sendFeedback(Text.literal(message));
		return 1;
	}
}
