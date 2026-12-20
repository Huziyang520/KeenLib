package com.huziyang520.keenlib.config;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.platform.Services;
import com.huziyang520.keenlib.platform.services.SpecBinding;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class KeenBusinessConfig {

    /** JSON-only bookkeeping key for the migration gate; never registered as a spec option. */
    private static final String VERSION_KEY = "__config_version";

    private final String modId;
    private final Component displayName;
    private final KeenConfig file;
    private final List<KeenConfigEntry<?>> entries = new ArrayList<>();
    private KeenConfigScope scope = KeenConfigScope.CLIENT;
    private int declaredVersion;
    private Consumer<KeenConfig> migration;
    private String currentCategoryKey;
    private Component currentCategoryTitle;

    KeenBusinessConfig(String modId, Component displayName) {
        this.modId = modId;
        this.displayName = displayName;
        this.file = KeenConfig.create(modId);
    }

    /**
     * Which side owns these options. Must be set before {@link #submit()}; leaving it out keeps the
     * historical client-only behaviour.
     */
    public KeenBusinessConfig scope(KeenConfigScope configScope) {
        this.scope = configScope;
        return this;
    }

    public KeenConfigScope scope() {
        return this.scope;
    }

    /**
     * Declares the current config layout version and the one-shot upgrade for older installs.
     *
     * <p>Why it is needed: the loader spec only ever back-fills <b>missing</b> keys, so a player who
     * already has {@code enableThing = true} in the file never sees a changed default. Bumping the
     * version runs {@code migration} exactly once per install, which is where a mod rewrites the keys
     * whose default it just changed.
     *
     * @param current   version this build expects; {@code <= 0} disables migration
     * @param migration callback that rewrites the outdated keys, may be {@code null}
     */
    public KeenBusinessConfig version(int current, Consumer<KeenConfig> migration) {
        this.declaredVersion = current;
        this.migration = migration;
        return this;
    }

    public String modId() {
        return modId;
    }

    /**
     * Starts a new section on the config screen; every option added afterwards belongs to it until the
     * next call. Options registered before the first {@code category} call stay ungrouped.
     *
     * <p>The loader renders these as collapsible sections (the native screen's own mechanism), which is
     * what keeps a busy mod from dumping dozens of rows into one flat list. It changes presentation only:
     * the stored TOML keys are still flat.
     *
     * @param key   stable section id, also the loader's section name; keep it ascii
     * @param title screen title for the section
     */
    public KeenBusinessConfig category(String key, Component title) {
        this.currentCategoryKey = key;
        this.currentCategoryTitle = title;
        return this;
    }

    /** Adds an entry, stamping it with the current section. */
    private <T> KeenConfigEntry<T> add(KeenConfigEntry<T> entry) {
        if (currentCategoryKey != null) {
            entry.setCategory(currentCategoryKey, currentCategoryTitle);
        }
        entries.add(entry);
        return entry;
    }

    public Component displayName() {
        return displayName;
    }

    public List<KeenConfigEntry<?>> entries() {
        return entries;
    }

    public KeenConfig file() {
        return file;
    }

    public KeenBusinessConfig booleanToggle(String key, boolean defaultValue, Component label, Component... tooltip) {
        add(KeenConfigEntry.bool(key, label, defaultValue, List.of(tooltip),
                () -> file.getBoolean(key, defaultValue),
                value -> write(key, value)));
        return this;
    }

    public KeenBusinessConfig intSlider(String key, int defaultValue, int min, int max, Component label, Component... tooltip) {
        add(KeenConfigEntry.integer(key, label, defaultValue, min, max, List.of(tooltip),
                () -> file.getInt(key, defaultValue),
                value -> write(key, value)));
        return this;
    }

    public KeenBusinessConfig doubleSlider(String key, double defaultValue, double min, double max, Component label,
                                           Component... tooltip) {
        add(KeenConfigEntry.decimal(key, label, defaultValue, min, max, List.of(tooltip),
                () -> file.getDouble(key, defaultValue),
                value -> write(key, value)));
        return this;
    }

    public KeenBusinessConfig dependsOn(String otherKey) {
        if (!entries.isEmpty()) {
            entries.get(entries.size() - 1).setEnabled(() -> file.getBoolean(otherKey, true));
        }
        return this;
    }

    public KeenBusinessConfig stringField(String key, String defaultValue, Component label, Component... tooltip) {
        add(KeenConfigEntry.string(key, label, defaultValue, List.of(tooltip),
                () -> file.getString(key, defaultValue),
                value -> write(key, value)));
        return this;
    }

    public KeenBusinessConfig stringList(String key, List<String> defaultValue, Component label,
                                         Component... tooltip) {
        List<String> defaults = List.copyOf(defaultValue);
        add(KeenConfigEntry.stringList(key, label, defaults, List.of(tooltip),
                () -> file.getStringList(key, defaults),
                value -> write(key, value)));
        return this;
    }

    private void write(String key, Object value) {
        if (value instanceof Boolean bool) {
            file.set(key, bool);
        } else if (value instanceof Number number) {
            file.set(key, number);
        } else if (value instanceof String text) {
            file.set(key, text);
        } else if (value instanceof List<?> list) {
            List<String> strings = new ArrayList<>();
            for (Object element : list) {
                if (element instanceof String text) {
                    strings.add(text);
                }
            }
            file.set(key, strings);
        }
        file.save();
    }

    public void submit() {
        SpecBinding binding = Services.CONFIG_SPEC.register(this,
                modId + "-" + scope.suffix() + ".toml", scope);
        if (binding != null) {
            KeenConfigBindings.bind(modId, binding);
            migrate();
            return;
        }
        for (KeenConfigEntry<?> entry : entries) {
            entry.writeDefaultIfAbsent(file);
        }
        migrate();
        file.save();
    }

    /**
     * Runs the versioned default upgrade at most once per install.
     *
     * <p>The version marker lives in the JSON file, not in the loader spec: it is KeenLib bookkeeping,
     * not an option a player should ever see or edit. On a client with a spec bound the JSON is only a
     * sidecar, which is why {@link KeenConfig#saveJson()} is called explicitly after {@link KeenConfig#save()}
     * - saving through the binding alone would leave the marker unwritten and the migration would replay
     * on every launch.
     */
    private void migrate() {
        if (declaredVersion <= 0) {
            return;
        }
        int stored = file.getInt(VERSION_KEY, 0);
        if (stored >= declaredVersion) {
            return;
        }
        if (migration != null) {
            migration.accept(file);
        }
        file.set(VERSION_KEY, declaredVersion);
        file.save();
        file.saveJson();
        Constants.LOG.info("Config {} upgraded from version {} to {}", modId, stored, declaredVersion);
    }
}
