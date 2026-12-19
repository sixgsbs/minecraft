package com.vapor.client.setting;

public final class BooleanSetting extends Setting<Boolean> {
	public BooleanSetting(String name, String description, boolean defaultValue) {
		super(name, description);
		initDefault(defaultValue);
	}

	@Override
	protected Boolean sanitize(Boolean input) {
		return input;
	}

	public boolean isOn() {
		return value;
	}

	public void toggle() {
		set(!value);
	}

	@Override
	public boolean fromRaw(Object raw) {
		return raw instanceof Boolean b && set(b);
	}

	@Override
	public Object toRaw() {
		return value;
	}
}
