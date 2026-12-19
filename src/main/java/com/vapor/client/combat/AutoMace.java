package com.vapor.client.combat;

import com.vapor.client.friend.FriendService;
import com.vapor.client.module.Category;
import com.vapor.client.module.Module;
import com.vapor.client.server.PermissionService;
import com.vapor.client.setting.BooleanSetting;
import com.vapor.client.setting.EnumSetting;
import com.vapor.client.setting.NumberSetting;
import java.util.UUID;

/**
 * Automated mace combat: falling mace attacks, Stun Slam (axe then mace),
 * spear to mace follow-up, and Aim Assist. Runs only in singleplayer or on
 * servers the player has explicitly permitted, and never attacks a friend.
 * All logic goes through {@link CombatBridge}, so it is testable without the game.
 */
public final class AutoMace extends Module {
	public enum StunCondition { WHEN_BLOCKING, ALWAYS }

	private enum StepType { SWITCH, ATTACK }

	private record Step(StepType type, ItemKind kind, int slot, int delayAfter) {
	}

	private static final int MAX_STEPS_PER_TICK = 8;
	private static final int ATTACK_CHARGE_WAIT_LIMIT = 20;
	private static final int SCAN_INTERVAL = 2;
	private static final int ABORT_COOLDOWN = 10;

	private final CombatBridge bridge;
	private final FriendService friends;
	private final PermissionService permissions;

	// Targeting
	private final EnumSetting<TargetSelector.TargetMode> targets;
	private final BooleanSetting hostileOnly;
	private final EnumSetting<TargetSelector.Priority> priority;
	private final NumberSetting range;
	private final NumberSetting targetFov;
	private final BooleanSetting lineOfSight;
	// Mace
	private final NumberSetting minFall;
	private final NumberSetting minCharge;
	private final NumberSetting sequenceCooldown;
	private final NumberSetting switchDelay;
	private final BooleanSetting chain;
	private final BooleanSetting preferWindBurst;
	// Stun Slam
	private final BooleanSetting stunSlam;
	private final EnumSetting<StunCondition> stunCondition;
	private final NumberSetting stunHitDelay;
	// Spear
	private final BooleanSetting spearFollowUp;
	private final NumberSetting spearFollowUpDelay;
	// Aim Assist
	private final BooleanSetting aimAssist;
	private final EnumSetting<AimMath.AimMode> aimMode;
	private final NumberSetting aimSpeed;
	private final NumberSetting aimSmoothing;
	private final NumberSetting aimFov;
	private final BooleanSetting aimWeaponOnly;

	private final TargetSelector.Criteria criteria = new TargetSelector.Criteria();
	private final AimMath.Step aimStep = new AimMath.Step();

	// Runtime state
	private Step[] plan;
	private int stepIndex;
	private int wait;
	private int chargeWait;
	private int originalSlot;
	private int expectedSlot;
	private UUID sequenceTargetId;
	private Target sequenceTarget;
	private UUID aimTargetId;
	private int cooldown;
	private boolean firedThisFall;
	private int ticks;

	public AutoMace(CombatBridge bridge, FriendService friends, PermissionService permissions) {
		super("AutoMace", "Automatic mace, Stun Slam and spear follow-up attacks with Aim Assist.", Category.COMBAT);
		this.bridge = bridge;
		this.friends = friends;
		this.permissions = permissions;

		group("Targeting");
		targets = add(new EnumSetting<>("Targets", "Which entities may be targeted.", TargetSelector.TargetMode.PLAYERS));
		hostileOnly = add(new BooleanSetting("Hostile mobs only", "Skip passive mobs.", true),
			() -> targets.get() != TargetSelector.TargetMode.PLAYERS);
		priority = add(new EnumSetting<>("Priority", "How to choose between targets.", TargetSelector.Priority.CLOSEST));
		range = add(new NumberSetting("Range", "Maximum target distance. Attacks never exceed your real reach.", 4.5, 1.0, 6.0, 0.1));
		targetFov = add(new NumberSetting("Target FOV", "Only target within this view angle. 360 is anywhere.", 360, 30, 360, 5));
		lineOfSight = add(new BooleanSetting("Require line of sight", "Ignore targets behind blocks.", true));

		group("Mace");
		minFall = add(new NumberSetting("Min fall distance", "Blocks fallen before a mace attack starts.", 2.0, 1.5, 30.0, 0.5));
		minCharge = add(new NumberSetting("Min attack charge", "Wait for this attack charge before swinging.", 0.9, 0.5, 1.0, 0.05));
		sequenceCooldown = add(new NumberSetting("Sequence cooldown", "Ticks to wait between sequences.", 10, 0, 100, 1));
		switchDelay = add(new NumberSetting("Switch delay", "Ticks to wait after switching hotbar slot.", 1, 0, 10, 1));
		chain = add(new BooleanSetting("Chain attacks", "Allow another sequence in the same fall.", false));
		preferWindBurst = add(new BooleanSetting("Prefer Wind Burst", "Pick a Wind Burst mace first.", true));

		group("Stun Slam");
		stunSlam = add(new BooleanSetting("Stun Slam", "Axe hit to break a shield, then a mace slam.", true));
		stunCondition = add(new EnumSetting<>("Stun condition", "When to use Stun Slam.", StunCondition.WHEN_BLOCKING),
			stunSlam::isOn);
		stunHitDelay = add(new NumberSetting("Stun hit delay", "Ticks between the axe hit and switching to the mace.", 2, 0, 10, 1),
			stunSlam::isOn);

		group("Spear");
		spearFollowUp = add(new BooleanSetting("Spear follow-up", "With a spear selected: spear attack, then a mace slam.", true));
		spearFollowUpDelay = add(new NumberSetting("Follow-up delay", "Ticks between the spear hit and switching to the mace.", 2, 0, 10, 1),
			spearFollowUp::isOn);

		group("Aim Assist");
		aimAssist = add(new BooleanSetting("Aim Assist", "Turn the camera toward the target.", false));
		aimMode = add(new EnumSetting<>("Aim mode", "Smooth eases in, Linear turns at a fixed speed, Instant snaps.", AimMath.AimMode.SMOOTH),
			aimAssist::isOn);
		aimSpeed = add(new NumberSetting("Aim speed", "Maximum degrees turned per tick.", 8, 1, 60, 1),
			() -> aimAssist.isOn() && aimMode.get() != AimMath.AimMode.INSTANT);
		aimSmoothing = add(new NumberSetting("Smoothing", "Fraction of the remaining angle turned each tick.", 0.3, 0.05, 1.0, 0.05),
			() -> aimAssist.isOn() && aimMode.get() == AimMath.AimMode.SMOOTH);
		aimFov = add(new NumberSetting("Aim FOV", "Only aim at targets within this view angle.", 90, 20, 360, 5), aimAssist::isOn);
		aimWeaponOnly = add(new BooleanSetting("Weapon only", "Aim only while holding a mace, axe or spear.", true), aimAssist::isOn);
	}

	// ---------------------------------------------------------------- state

	/** True if automated combat is allowed here right now. */
	public boolean permitted() {
		return bridge.hasPlayer() && permissions.isAllowed(bridge.connection());
	}

	/** The entity currently targeted, for indicators and the HUD. May be null. */
	public UUID currentTarget() {
		return sequenceTargetId != null ? sequenceTargetId : aimTargetId;
	}

	public boolean sequenceActive() {
		return plan != null;
	}

	@Override
	protected boolean canEnable() {
		return permitted();
	}

	@Override
	protected void onEnable() {
		clearState(false);
		cooldown = 0;
	}

	@Override
	protected void onDisable() {
		clearState(true);
	}

	@Override
	protected void onWorldChange() {
		clearState(false);
		cooldown = 0;
		firedThisFall = false;
	}

	private void clearState(boolean restoreSlot) {
		endPlan(restoreSlot);
		aimTargetId = null;
		sequenceTargetId = null;
		sequenceTarget = null;
	}

	/** Ends the sequence. The slot is restored only if the player has not changed it themselves. */
	private void endPlan(boolean restoreSlot) {
		if (plan != null && restoreSlot && bridge.hasPlayer()
			&& bridge.selectedSlot() == expectedSlot && expectedSlot != originalSlot) {
			bridge.selectSlot(originalSlot);
		}
		plan = null;
		stepIndex = 0;
		wait = 0;
		chargeWait = 0;
		sequenceTargetId = null;
		sequenceTarget = null;
	}

	private void finishPlan(boolean restoreSlot) {
		endPlan(restoreSlot);
		cooldown = sequenceCooldown.getInt();
	}

	/** A sequence that stopped early. Waits longer so a bad situation cannot make the hotbar flicker. */
	private void abortPlan(boolean restoreSlot) {
		endPlan(restoreSlot);
		cooldown = Math.max(sequenceCooldown.getInt(), ABORT_COOLDOWN);
	}

	// ----------------------------------------------------------------- tick

	@Override
	protected void onTick() {
		ticks++;
		if (!bridge.hasPlayer()) {
			clearState(false);
			return;
		}
		if (!permissions.isAllowed(bridge.connection())) {
			clearState(true);
			setEnabled(false);
			return;
		}
		if (!bridge.airborne()) {
			firedThisFall = false;
		}
		if (cooldown > 0) {
			cooldown--;
		}
		if (plan != null) {
			runPlan();
		} else {
			tryTrigger();
		}
		aim();
	}

	private void fillCriteria(double fov) {
		criteria.mode = targets.get();
		criteria.hostileOnly = hostileOnly.isOn();
		criteria.priority = priority.get();
		criteria.range = range.get();
		criteria.fov = fov;
		criteria.requireLineOfSight = lineOfSight.isOn();
	}

	/** Fresh snapshot of an entity, only if it is still a legal target (including the friend check). */
	private Target revalidate(UUID id, double fov) {
		if (id == null) {
			return null;
		}
		Target t = bridge.find(id, range.get() + 1.0);
		if (t == null) {
			return null;
		}
		fillCriteria(fov);
		return TargetSelector.passes(t, criteria, friends) ? t : null;
	}

	private Target acquire(double fov) {
		fillCriteria(fov);
		return TargetSelector.select(bridge.nearby(range.get()), criteria, friends);
	}

	// -------------------------------------------------------------- trigger

	private void tryTrigger() {
		if (cooldown > 0 || ticks % SCAN_INTERVAL != 0) {
			return;
		}
		if (!chain.isOn() && firedThisFall) {
			return;
		}
		if (!bridge.airborne() || bridge.fallDistance() < minFall.get()) {
			return;
		}
		int maceSlot = findSlot(ItemKind.MACE);
		if (maceSlot < 0) {
			return;
		}
		Target t = acquire(targetFov.get());
		if (t == null) {
			return;
		}
		int held = bridge.selectedSlot();
		ItemKind heldKind = bridge.kindInSlot(held);
		int delay = switchDelay.getInt();
		Step[] steps;

		int axeSlot = findSlot(ItemKind.AXE);
		if (stunSlam.isOn() && t.isPlayer() && axeSlot >= 0
			&& (stunCondition.get() == StunCondition.ALWAYS || t.blocking())) {
			steps = new Step[] {
				new Step(StepType.SWITCH, ItemKind.AXE, axeSlot, delay),
				new Step(StepType.ATTACK, ItemKind.AXE, axeSlot, stunHitDelay.getInt()),
				new Step(StepType.SWITCH, ItemKind.MACE, maceSlot, delay),
				new Step(StepType.ATTACK, ItemKind.MACE, maceSlot, 0)
			};
		} else if (spearFollowUp.isOn() && heldKind == ItemKind.SPEAR) {
			steps = new Step[] {
				new Step(StepType.ATTACK, ItemKind.SPEAR, held, spearFollowUpDelay.getInt()),
				new Step(StepType.SWITCH, ItemKind.MACE, maceSlot, delay),
				new Step(StepType.ATTACK, ItemKind.MACE, maceSlot, 0)
			};
		} else if (heldKind == ItemKind.MACE && held == maceSlot) {
			steps = new Step[] { new Step(StepType.ATTACK, ItemKind.MACE, maceSlot, 0) };
		} else {
			steps = new Step[] {
				new Step(StepType.SWITCH, ItemKind.MACE, maceSlot, delay),
				new Step(StepType.ATTACK, ItemKind.MACE, maceSlot, 0)
			};
		}
		plan = steps;
		stepIndex = 0;
		wait = 0;
		chargeWait = 0;
		originalSlot = held;
		expectedSlot = held;
		sequenceTargetId = t.id();
		sequenceTarget = t;
		runPlan();
	}

	/** Hotbar slot to use for a kind. Prefers the held slot, and a Wind Burst mace if enabled. */
	private int findSlot(ItemKind kind) {
		int held = bridge.selectedSlot();
		int firstMatch = -1;
		int windBurst = -1;
		for (int i = 0; i < 9; i++) {
			if (bridge.kindInSlot(i) != kind) {
				continue;
			}
			if (firstMatch < 0) {
				firstMatch = i;
			}
			if (kind == ItemKind.MACE && windBurst < 0 && bridge.windBurstInSlot(i)) {
				windBurst = i;
			}
		}
		if (kind == ItemKind.MACE && preferWindBurst.isOn() && windBurst >= 0) {
			return windBurst;
		}
		if (bridge.kindInSlot(held) == kind) {
			return held;
		}
		return firstMatch;
	}

	// ------------------------------------------------------------- sequence

	private void runPlan() {
		int sel = bridge.selectedSlot();
		if (sel != expectedSlot) {
			// The player changed slot themselves: stop and leave their choice alone.
			abortPlan(false);
			return;
		}
		// Recheck the target (including friend status) every tick, even while waiting.
		Target t = revalidate(sequenceTargetId, 360);
		if (t == null) {
			abortPlan(true);
			return;
		}
		sequenceTarget = t;
		if (wait > 0) {
			wait--;
			return;
		}
		for (int guard = 0; guard < MAX_STEPS_PER_TICK && plan != null; guard++) {
			Step s = plan[stepIndex];
			if (s.type() == StepType.SWITCH) {
				if (sel != s.slot()) {
					bridge.selectSlot(s.slot());
				}
				sel = s.slot();
				expectedSlot = s.slot();
			} else {
				if (bridge.kindInSlot(sel) != s.kind()) {
					abortPlan(true);
					return;
				}
				if (s.kind() == ItemKind.MACE && (!bridge.airborne() || bridge.fallDistance() < minFall.get())) {
					abortPlan(true);
					return;
				}
				if (t.distance() > Math.min(bridge.reach(), range.get())) {
					abortPlan(true);
					return;
				}
				if (bridge.attackCooldown() < minCharge.get()) {
					if (++chargeWait > ATTACK_CHARGE_WAIT_LIMIT) {
						abortPlan(true);
					}
					return;
				}
				chargeWait = 0;
				if (!TargetFilter.isAllowed(t, friends)) {
					abortPlan(true);
					return;
				}
				bridge.attack(t);
				if (s.kind() == ItemKind.MACE) {
					firedThisFall = true;
				}
			}
			stepIndex++;
			wait = s.delayAfter();
			if (stepIndex >= plan.length) {
				finishPlan(true);
				return;
			}
			if (wait > 0) {
				return;
			}
		}
	}

	// ----------------------------------------------------------- aim assist

	private void aim() {
		if (!aimAssist.isOn()) {
			aimTargetId = null;
			return;
		}
		ItemKind held = bridge.kindInSlot(bridge.selectedSlot());
		if (aimWeaponOnly.isOn() && (held == ItemKind.EMPTY || held == ItemKind.OTHER)) {
			aimTargetId = null;
			return;
		}
		Target t = plan != null ? sequenceTarget : null;
		if (t == null) {
			t = revalidate(aimTargetId, aimFov.get());
			if (t == null && ticks % SCAN_INTERVAL == 0) {
				t = acquire(aimFov.get());
			}
		}
		if (t == null) {
			aimTargetId = null;
			return;
		}
		aimTargetId = t.id();
		AimMath.step(aimMode.get(), t.yawDelta(), t.pitchDelta(), aimSpeed.get(), aimSmoothing.get(), aimStep);
		if (aimStep.yaw != 0 || aimStep.pitch != 0) {
			bridge.rotate(aimStep.yaw, aimStep.pitch);
		}
	}
}
