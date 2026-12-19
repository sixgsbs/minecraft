package com.vapor.client.combat;

import com.vapor.client.friend.FriendService;
import java.util.List;

public final class TargetSelector {
	public enum TargetMode { PLAYERS, MOBS, BOTH }

	public enum Priority { CLOSEST, LOWEST_HEALTH, NEAREST_CROSSHAIR }

	/** Mutable and reused so selection allocates nothing. */
	public static final class Criteria {
		public TargetMode mode = TargetMode.PLAYERS;
		public boolean hostileOnly = true;
		public Priority priority = Priority.CLOSEST;
		public double range = 4.5;
		/** Full field of view in degrees; 360 means anywhere. */
		public double fov = 360;
		public boolean requireLineOfSight = true;
	}

	private TargetSelector() {
	}

	public static boolean passes(Target t, Criteria c, FriendService friends) {
		if (!TargetFilter.isAllowed(t, friends) || !t.isAlive()) {
			return false;
		}
		if (t.isPlayer()) {
			if (c.mode == TargetMode.MOBS) {
				return false;
			}
		} else {
			if (c.mode == TargetMode.PLAYERS || (c.hostileOnly && !t.isHostile())) {
				return false;
			}
		}
		if (t.distance() > c.range) {
			return false;
		}
		if (c.fov < 360 && t.angleOff() > c.fov / 2.0) {
			return false;
		}
		return !c.requireLineOfSight || t.visible();
	}

	public static Target select(List<Target> candidates, Criteria c, FriendService friends) {
		Target best = null;
		for (int i = 0; i < candidates.size(); i++) {
			Target t = candidates.get(i);
			if (passes(t, c, friends) && (best == null || better(t, best, c.priority))) {
				best = t;
			}
		}
		return best;
	}

	private static boolean better(Target a, Target b, Priority p) {
		switch (p) {
			case LOWEST_HEALTH:
				if (a.health() != b.health()) {
					return a.health() < b.health();
				}
				break;
			case NEAREST_CROSSHAIR:
				if (a.angleOff() != b.angleOff()) {
					return a.angleOff() < b.angleOff();
				}
				break;
			default:
				break;
		}
		return a.distance() < b.distance();
	}
}
