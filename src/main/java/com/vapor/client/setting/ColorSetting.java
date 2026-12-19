package com.vapor.client.setting;

/** An ARGB color stored as a packed int (0xAARRGGBB). */
public final class ColorSetting extends Setting<Integer> {
	public ColorSetting(String name, String description, int argb) {
		super(name, description);
		initDefault(argb);
	}

	@Override
	protected Integer sanitize(Integer input) {
		return input;
	}

	@Override
	public boolean fromRaw(Object raw) {
		return raw instanceof Number n && set((int) n.longValue());
	}

	@Override
	public Object toRaw() {
		return value;
	}
}
