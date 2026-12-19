package com.vapor.client.module;

import com.vapor.client.setting.Setting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Base class for every Vapor module. A module owns its settings and keybind.
 * Subclasses override onEnable / onDisable / onTick and may veto enabling with
 * {@link #canEnable()} (used for server-permission checks).
 */
public abstract class Module {
	public static final int NO_KEY = -1;

	private final String name;
	private final String description;
	private final Category category;
	private final List<Setting<?>> settings = new ArrayList<>();
	private final List<Setting<?>> settingsView = Collections.unmodifiableList(settings);
	private String currentGroup = "General";
	private boolean enabled;
	private int key = NO_KEY;

	protected Module(String name, String description, Category category) {
		this.name = Objects.requireNonNull(name, "name");
		this.description = description == null ? "" : description;
		this.category = Objects.requireNonNull(category, "category");
	}

	/** Subsequent {@link #add} calls are placed in this settings group. */
	protected final void group(String groupName) {
		this.currentGroup = groupName;
	}

	protected final <S extends Setting<?>> S add(S setting) {
		return add(setting, null);
	}

	protected final <S extends Setting<?>> S add(S setting, BooleanSupplier visibleWhen) {
		for (Setting<?> existing : settings) {
			if (existing.name().equalsIgnoreCase(setting.name())) {
				throw new IllegalArgumentException("Duplicate setting '" + setting.name() + "' in module " + name);
			}
		}
		setting.bind(currentGroup, visibleWhen);
		settings.add(setting);
		return setting;
	}

	protected void onEnable() {
	}

	protected void onDisable() {
	}

	protected void onTick() {
	}

	/** Called on join, disconnect and world change. Drop every world reference here. */
	protected void onWorldChange() {
	}

	/** Return false to refuse enabling (for example, server not permitted). */
	protected boolean canEnable() {
		return true;
	}

	public final boolean isEnabled() {
		return enabled;
	}

	/** Returns true if the module is now in the requested state. */
	public final boolean setEnabled(boolean wanted) {
		if (wanted == enabled) {
			return true;
		}
		if (wanted) {
			if (!canEnable()) {
				return false;
			}
			enabled = true;
			onEnable();
		} else {
			enabled = false;
			onDisable();
		}
		return true;
	}

	public final boolean toggle() {
		return setEnabled(!enabled);
	}

	final void worldChanged() {
		onWorldChange();
	}

	/** Called every client tick by the manager; only runs while enabled. */
	final void tick() {
		if (enabled) {
			onTick();
		}
	}

	public final String name() {
		return name;
	}

	public final String description() {
		return description;
	}

	public final Category category() {
		return category;
	}

	public final int key() {
		return key;
	}

	public final void setKey(int key) {
		this.key = key < 0 ? NO_KEY : key;
	}

	public final List<Setting<?>> settings() {
		return settingsView;
	}

	public final Setting<?> setting(String settingName) {
		for (Setting<?> s : settings) {
			if (s.name().equalsIgnoreCase(settingName)) {
				return s;
			}
		}
		return null;
	}
}
