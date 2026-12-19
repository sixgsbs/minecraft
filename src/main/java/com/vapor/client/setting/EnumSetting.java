package com.vapor.client.setting;

/** A choice from an enum, shown as a dropdown. */
public final class EnumSetting<E extends Enum<E>> extends Setting<E> {
	private final E[] options;

	public EnumSetting(String name, String description, E defaultValue) {
		super(name, description);
		this.options = defaultValue.getDeclaringClass().getEnumConstants();
		initDefault(defaultValue);
	}

	@Override
	protected E sanitize(E input) {
		return input;
	}

	public E[] options() {
		return options.clone();
	}

	public void cycle() {
		set(options[(value.ordinal() + 1) % options.length]);
	}

	@Override
	public boolean fromRaw(Object raw) {
		if (!(raw instanceof String s)) {
			return false;
		}
		for (E option : options) {
			if (option.name().equalsIgnoreCase(s)) {
				return set(option);
			}
		}
		return false;
	}

	@Override
	public Object toRaw() {
		return value.name();
	}
}
