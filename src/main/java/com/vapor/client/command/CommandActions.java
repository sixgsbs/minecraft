package com.vapor.client.command;

import com.vapor.client.friend.FriendService;
import com.vapor.client.module.Module;
import com.vapor.client.module.ModuleManager;
import com.vapor.client.server.PermissionService;
import java.util.StringJoiner;

/** Game-independent command logic. Every method returns the message to show the player. */
public final class CommandActions {
	private final ModuleManager modules;
	private final FriendService friends;
	private final PermissionService permissions;

	public CommandActions(ModuleManager modules, FriendService friends, PermissionService permissions) {
		this.modules = modules;
		this.friends = friends;
		this.permissions = permissions;
	}

	public String friendAdd(String name) {
		if (name == null || !name.matches("\\w{1,16}")) {
			return "Invalid player name.";
		}
		return friends.addNameOnly(name) ? "Added " + name + " to friends." : name + " is already a friend.";
	}

	public String friendRemove(String nameOrUuid) {
		return friends.remove(nameOrUuid) ? "Removed " + nameOrUuid + " from friends." : nameOrUuid + " is not a friend.";
	}

	public String friendList() {
		if (friends.size() == 0) {
			return "No friends added.";
		}
		StringJoiner j = new StringJoiner(", ");
		for (FriendService.Friend f : friends.list()) {
			j.add(String.valueOf(f.name()));
		}
		return "Friends (" + friends.size() + "): " + j;
	}

	public String permitAdd(String address) {
		String norm = permissions.add(address);
		return norm == null ? "Invalid server address." : "Automated combat is now allowed on " + norm
			+ ". Only do this where the server rules allow it.";
	}

	public String permitRemove(String address) {
		return permissions.remove(address) ? "Removed " + address + "." : address + " was not on the list.";
	}

	public String permitList() {
		return permissions.list().isEmpty() ? "No permitted servers. Singleplayer is always allowed."
			: "Permitted servers: " + String.join(", ", permissions.list());
	}

	public String toggle(String moduleName) {
		Module m = modules.get(moduleName);
		if (m == null) {
			return "No module named " + moduleName + ".";
		}
		boolean wasEnabled = m.isEnabled();
		if (!m.toggle()) {
			return m.name() + " cannot be enabled here (server not permitted, or not in a world).";
		}
		return m.name() + (wasEnabled ? " disabled." : " enabled.");
	}
}
