package com.vapor.client.friend;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Friend list. UUID is the primary identifier. A friend added by name only is
 * matched by name until their UUID is seen, then bound to it. A friend with a
 * known UUID is never matched by name alone, so a player who copies a
 * friend's name is not protected by it.
 * Client-thread only.
 */
public final class FriendService {
	public static final int DEFAULT_COLOR = 0xFF55FF55;

	public static final class Friend {
		private UUID id;
		private String name;
		private int color = DEFAULT_COLOR;

		private Friend(UUID id, String name) {
			this.id = id;
			this.name = name;
		}

		public UUID id() {
			return id;
		}

		public String name() {
			return name;
		}

		public int color() {
			return color;
		}
	}

	private final Map<UUID, Friend> byId = new HashMap<>();
	private final Map<String, Friend> byName = new HashMap<>();

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	/** Adds or updates a friend with a known UUID. Returns false if the friend already existed. */
	public boolean add(UUID id, String name) {
		if (id == null) {
			throw new IllegalArgumentException("id");
		}
		Friend existing = byId.get(id);
		if (existing != null) {
			rename(existing, name);
			return false;
		}
		Friend pending = name == null ? null : byName.get(key(name));
		if (pending != null && pending.id == null) {
			pending.id = id;
			byId.put(id, pending);
			return false;
		}
		Friend f = new Friend(id, name);
		byId.put(id, f);
		if (name != null) {
			byName.put(key(name), f);
		}
		return true;
	}

	/** Adds a friend by name only (UUID unknown yet). */
	public boolean addNameOnly(String name) {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("name");
		}
		if (byName.containsKey(key(name))) {
			return false;
		}
		byName.put(key(name), new Friend(null, name));
		return true;
	}

	/** Removes by name or by UUID string. */
	public boolean remove(String nameOrUuid) {
		if (nameOrUuid == null) {
			return false;
		}
		Friend f = byName.get(key(nameOrUuid));
		if (f == null) {
			try {
				f = byId.get(UUID.fromString(nameOrUuid));
			} catch (IllegalArgumentException ignored) {
				return false;
			}
		}
		if (f == null) {
			return false;
		}
		if (f.id != null) {
			byId.remove(f.id);
		}
		if (f.name != null) {
			byName.remove(key(f.name), f);
		}
		return true;
	}

	public boolean setColor(String nameOrUuid, int argb) {
		Friend f = find(nameOrUuid);
		if (f == null) {
			return false;
		}
		f.color = argb;
		return true;
	}

	public Friend find(String nameOrUuid) {
		if (nameOrUuid == null) {
			return null;
		}
		Friend f = byName.get(key(nameOrUuid));
		if (f != null) {
			return f;
		}
		try {
			return byId.get(UUID.fromString(nameOrUuid));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** True if this player is a friend. Safe with a null id or name. */
	public boolean isFriend(UUID id, String name) {
		if (id != null) {
			Friend f = byId.get(id);
			if (f != null) {
				rename(f, name);
				return true;
			}
		}
		if (name != null) {
			Friend f = byName.get(key(name));
			if (f != null) {
				if (f.id == null) {
					if (id != null) {
						f.id = id;
						byId.put(id, f);
					}
					return true;
				}
				// Known UUID that did not match: someone else using the name.
				return false;
			}
		}
		return false;
	}

	public int colorOf(UUID id, String name) {
		if (id != null) {
			Friend f = byId.get(id);
			if (f != null) {
				return f.color;
			}
		}
		if (name != null) {
			Friend f = byName.get(key(name));
			if (f != null && f.id == null) {
				return f.color;
			}
		}
		return DEFAULT_COLOR;
	}

	public List<Friend> list() {
		List<Friend> out = new ArrayList<>(byId.values());
		for (Friend f : byName.values()) {
			if (f.id == null) {
				out.add(f);
			}
		}
		out.sort((a, b) -> String.valueOf(a.name).compareToIgnoreCase(String.valueOf(b.name)));
		return Collections.unmodifiableList(out);
	}

	public int size() {
		return list().size();
	}

	private void rename(Friend f, String newName) {
		if (newName == null || newName.equals(f.name)) {
			return;
		}
		if (f.name != null) {
			byName.remove(key(f.name), f);
		}
		f.name = newName;
		byName.put(key(newName), f);
	}
}
