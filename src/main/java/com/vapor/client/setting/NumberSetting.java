package com.vapor.client.setting;

/** A bounded number that snaps to a step, shown as a slider. */
public final class NumberSetting extends Setting<Double> {
	private final double min;
	private final double max;
	private final double step;

	public NumberSetting(String name, String description, double defaultValue, double min, double max, double step) {
		super(name, description);
		if (!(min < max) || !(step > 0)) {
			throw new IllegalArgumentException("Bad range for setting '" + name + "'");
		}
		this.min = min;
		this.max = max;
		this.step = step;
		initDefault(defaultValue);
	}

	@Override
	protected Double sanitize(Double input) {
		if (input == null || input.isNaN() || input.isInfinite()) {
			return null;
		}
		double v = Math.min(max, Math.max(min, input));
		double snapped = min + Math.round((v - min) / step) * step;
		// Remove floating point noise such as 0.30000000000000004.
		snapped = Math.round(snapped * 1_000_000d) / 1_000_000d;
		return Math.min(max, Math.max(min, snapped));
	}

	public double min() {
		return min;
	}

	public double max() {
		return max;
	}

	public double step() {
		return step;
	}

	public float getFloat() {
		return value.floatValue();
	}

	public int getInt() {
		return (int) Math.round(value);
	}

	@Override
	public boolean fromRaw(Object raw) {
		return raw instanceof Number n && set(n.doubleValue());
	}

	@Override
	public Object toRaw() {
		return value;
	}
}
