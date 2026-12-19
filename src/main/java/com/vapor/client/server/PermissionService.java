package com.vapor.client.server;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Decides where automated combat may run. Minecraft has no way for a server to
 * announce its rules, so multiplayer is blocked unless the player has added the
 * server address to this list. Singleplayer is always allowed.
 * An entry "host" allows any port; "host:port" allows that port only.
 */
public final class PermissionService {
	private static final int DEFAULT_PORT = 25565;

	private final Set<String> entries = new TreeSet<>();

	/** Returns the normalized entry, or null if the address is not valid. */
	public String add(String address) {
		String norm = normalizeEntry(address);
		if (norm == null) {
			return null;
		}
		entries.add(norm);
		return norm;
	}

	public boolean remove(String address) {
		String norm = normalizeEntry(address);
		return norm != null && entries.remove(norm);
	}

	public Set<String> list() {
		return Collections.unmodifiableSet(entries);
	}

	public boolean isAllowed(Connection c) {
		if (c == null || !c.inWorld()) {
			return false;
		}
		if (c.singleplayer()) {
			return true;
		}
		String norm = normalizeEntry(c.address());
		if (norm == null) {
			return false;
		}
		String host = hostOf(norm);
		if (entries.contains(host)) {
			return true;
		}
		return entries.contains(host + ":" + portOf(norm));
	}

	private static String normalizeEntry(String address) {
		if (address == null) {
			return null;
		}
		String a = address.trim().toLowerCase(Locale.ROOT);
		if (a.isEmpty() || a.contains(" ") || a.contains("/")) {
			return null;
		}
		String host = a;
		String port = null;
		int colon = a.lastIndexOf(':');
		if (colon >= 0) {
			host = a.substring(0, colon);
			port = a.substring(colon + 1);
			if (!port.matches("\\d{1,5}") || Integer.parseInt(port) < 1 || Integer.parseInt(port) > 65535) {
				return null;
			}
			port = String.valueOf(Integer.parseInt(port));
		}
		while (host.endsWith(".")) {
			host = host.substring(0, host.length() - 1);
		}
		if (host.isEmpty()) {
			return null;
		}
		return port == null ? host : host + ":" + port;
	}

	private static String hostOf(String norm) {
		int colon = norm.lastIndexOf(':');
		return colon < 0 ? norm : norm.substring(0, colon);
	}

	private static int portOf(String norm) {
		int colon = norm.lastIndexOf(':');
		return colon < 0 ? DEFAULT_PORT : Integer.parseInt(norm.substring(colon + 1));
	}
}
