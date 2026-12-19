package com.vapor.client.setting;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Base class for a module setting. Values are always validated through
 * {@link #sanitize(Object)} so a setting can never hold an invalid value.
 * {@link #toRaw()} / {@link #fromRaw(Object)} use plain Java types so the
 * config system can persist them without knowing the concrete setting class.
 */
public abstract class Setting<T> {
	private final String name;
	private final String description;
	private T defaultValue;
	private final List<Consumer<T>> listeners = new ArrayList<>(1);
	private String group = "General";
	private BooleanSupplier visibleWhen = () -> true;
	protected T value;

	protected Setting(String name, String description) {
		this.name = Objects.requireNonNull(name, "name");
		this.description = description == null ? "" : description;
	}

	/**
	 * Subclasses call this at the end of their constructor, after their own
	 * fields (ranges, enum type) are assigned, because sanitize() may use them.
	 */
	protected final void initDefault(T input) {
		T clean = sanitize(input);
		if (clean == null) {
			throw new IllegalArgumentException("Invalid default value for setting '" + name + "'");
		}
		this.defaultValue = clean;
		this.value = clean;
	}

	/** Returns the cleaned value, or null if the input is invalid. */
	protected abstract T sanitize(T input);

	/** Converts a persisted raw value (Boolean, Number, String) and applies it. Returns false if invalid. */
	public abstract boolean fromRaw(Object raw);

	/** Plain Java representation for persistence. */
	public abstract Object toRaw();

	public final T get() {
		return value;
	}

	/** Sets the value if valid. Returns true if the value is now the requested one. */
	public final boolean set(T input) {
		T clean = sanitize(input);
		if (clean == null) {
			return false;
		}
		if (!clean.equals(value)) {
			value = clean;
			for (int i = 0; i < listeners.size(); i++) {
				listeners.get(i).accept(clean);
			}
		}
		return true;
	}

	public final void reset() {
		set(defaultValue);
	}

	public final void onChange(Consumer<T> listener) {
		listeners.add(Objects.requireNonNull(listener));
	}

	public final String name() {
		return name;
	}

	public final String description() {
		return description;
	}

	public final T defaultValue() {
		return defaultValue;
	}

	public final String group() {
		return group;
	}

	public final boolean isVisible() {
		return visibleWhen.getAsBoolean();
	}

	final void assignGroup(String group) {
		this.group = group;
	}

	final void assignVisibility(BooleanSupplier visibleWhen) {
		this.visibleWhen = visibleWhen;
	}

	/** Called by Module when the setting is registered. */
	public final void bind(String group, BooleanSupplier visibleWhen) {
		assignGroup(group);
		if (visibleWhen != null) {
			assignVisibility(visibleWhen);
		}
	}
}
