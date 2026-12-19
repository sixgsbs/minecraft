package com.vapor.client.combat;

import com.vapor.client.server.Connection;
import java.util.List;
import java.util.UUID;

/** Everything combat logic needs from the game. The Minecraft side implements this. */
public interface CombatBridge {
	Connection connection();

	boolean hasPlayer();

	/** True while falling freely: not on ground, gliding, swimming, climbing, flying or riding. */
	boolean airborne();

	double fallDistance();

	int selectedSlot();

	void selectSlot(int slot);

	ItemKind kindInSlot(int slot);

	boolean windBurstInSlot(int slot);

	/** Attack charge from 0 to 1. */
	float attackCooldown();

	/** The player's real entity interaction range. Never increased. */
	double reach();

	List<Target> nearby(double range);

	/** Fresh snapshot of one entity, or null if gone or out of range. */
	Target find(UUID id, double range);

	void attack(Target target);

	/** Turns the camera by these many degrees. */
	void rotate(double yaw, double pitch);
}
