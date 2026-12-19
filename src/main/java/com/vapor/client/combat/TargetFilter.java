package com.vapor.client.combat;

import com.vapor.client.friend.FriendService;

/**
 * The single choke point for friend protection. Target selection, target
 * revalidation and the final check before every attack all go through here.
 */
public final class TargetFilter {
	private TargetFilter() {
	}

	public static boolean isAllowed(Target t, FriendService friends) {
		if (t == null || t.id() == null) {
			return false;
		}
		return !friends.isFriend(t.id(), t.isPlayer() ? t.name() : null);
	}
}
