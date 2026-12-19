package com.vapor.client.combat;

public final class AimMath {
	public enum AimMode { SMOOTH, LINEAR, INSTANT }

	/** Reused output holder. */
	public static final class Step {
		public double yaw;
		public double pitch;
	}

	private static final double SNAP = 0.05;

	private AimMath() {
	}

	public static double wrapDegrees(double deg) {
		double d = deg % 360.0;
		if (d >= 180.0) {
			d -= 360.0;
		}
		if (d < -180.0) {
			d += 360.0;
		}
		return d;
	}

	/**
	 * Computes how far to turn this tick.
	 * INSTANT: all the way. LINEAR: constant speed (degrees per tick).
	 * SMOOTH: a fraction of the remaining angle each tick, capped at speed.
	 */
	public static void step(AimMode mode, double yawDelta, double pitchDelta, double speed, double smoothing, Step out) {
		double mag = Math.hypot(yawDelta, pitchDelta);
		if (mode == AimMode.INSTANT || mag < SNAP) {
			out.yaw = yawDelta;
			out.pitch = pitchDelta;
			return;
		}
		double yaw = yawDelta;
		double pitch = pitchDelta;
		double length = mag;
		if (mode == AimMode.SMOOTH) {
			yaw *= smoothing;
			pitch *= smoothing;
			length = mag * smoothing;
		}
		if (length > speed) {
			double scale = speed / length;
			yaw *= scale;
			pitch *= scale;
		}
		out.yaw = yaw;
		out.pitch = pitch;
	}
}
