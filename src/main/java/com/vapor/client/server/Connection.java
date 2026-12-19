package com.vapor.client.server;

/** What the client knows about where it is connected. */
public record Connection(boolean inWorld, boolean singleplayer, String address) {
	public static final Connection NONE = new Connection(false, false, null);
}
