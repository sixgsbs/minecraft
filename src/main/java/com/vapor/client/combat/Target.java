package com.vapor.client.combat;

import java.util.UUID;

/** A per-tick snapshot of a possible target. Never store it across ticks; store the id. */
public interface Target {
	UUID id();

	String name();

	boolean isPlayer();

	boolean isHostile();

	boolean isAlive();

	/** Distance from the player's eyes to the nearest point of the target's hitbox. */
	double distance();

	float health();

	/** Degrees the camera must turn (right is positive) to face the target. */
	double yawDelta();

	/** Degrees the camera must pitch (down is positive) to face the target. */
	double pitchDelta();

	boolean visible();

	boolean blocking();

	default double angleOff() {
		return Math.hypot(yawDelta(), pitchDelta());
	}
}
