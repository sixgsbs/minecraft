package com.vapor.client.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Owns all modules. Registration happens once at startup; ticking allocates nothing. */
public final class ModuleManager {
	private static final System.Logger LOGGER = System.getLogger("Vapor");

	private final List<Module> modules = new ArrayList<>();
	private final List<Module> view = Collections.unmodifiableList(modules);

	public <M extends Module> M register(M module) {
		Objects.requireNonNull(module, "module");
		if (get(module.name()) != null) {
			throw new IllegalArgumentException("Duplicate module '" + module.name() + "'");
		}
		modules.add(module);
		return module;
	}

	public List<Module> all() {
		return view;
	}

	public Module get(String name) {
		for (int i = 0; i < modules.size(); i++) {
			Module m = modules.get(i);
			if (m.name().equalsIgnoreCase(name)) {
				return m;
			}
		}
		return null;
	}

	public <M extends Module> M get(Class<M> type) {
		for (int i = 0; i < modules.size(); i++) {
			Module m = modules.get(i);
			if (type.isInstance(m)) {
				return type.cast(m);
			}
		}
		return null;
	}

	public List<Module> inCategory(Category category) {
		List<Module> out = new ArrayList<>();
		for (Module m : modules) {
			if (m.category() == category) {
				out.add(m);
			}
		}
		return out;
	}

	/** Case-insensitive match on module name or description, for the GUI search bar. */
	public List<Module> search(String query) {
		String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		if (q.isEmpty()) {
			return new ArrayList<>(modules);
		}
		List<Module> out = new ArrayList<>();
		for (Module m : modules) {
			if (m.name().toLowerCase(Locale.ROOT).contains(q) || m.description().toLowerCase(Locale.ROOT).contains(q)) {
				out.add(m);
			}
		}
		return out;
	}

	/** Runs enabled modules. A module that throws is disabled so it cannot crash the game. */
	public void tick() {
		for (int i = 0; i < modules.size(); i++) {
			Module m = modules.get(i);
			try {
				m.tick();
			} catch (RuntimeException e) {
				LOGGER.log(System.Logger.Level.ERROR, "Module " + m.name() + " failed and was disabled", e);
				try {
					m.setEnabled(false);
				} catch (RuntimeException ignored) {
					// Already logged; keep the game running.
				}
			}
		}
	}

	/** Tells every module the world changed so none keeps stale entity references. */
	public void worldChanged() {
		for (int i = 0; i < modules.size(); i++) {
			try {
				modules.get(i).worldChanged();
			} catch (RuntimeException e) {
				LOGGER.log(System.Logger.Level.ERROR, "Module " + modules.get(i).name() + " failed on world change", e);
			}
		}
	}

	public void disableAll() {
		for (Module m : modules) {
			if (m.isEnabled()) {
				m.setEnabled(false);
			}
		}
	}

	/** Toggles every module bound to the given key. Returns how many were toggled. */
	public int handleKey(int key) {
		if (key < 0) {
			return 0;
		}
		int toggled = 0;
		for (int i = 0; i < modules.size(); i++) {
			Module m = modules.get(i);
			if (m.key() == key) {
				m.toggle();
				toggled++;
			}
		}
		return toggled;
	}
}
