package com.huziyang520.keenlib.fabric.platform;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.config.KeenBusinessConfig;
import com.huziyang520.keenlib.config.KeenConfig;
import com.huziyang520.keenlib.config.KeenConfigEntry;
import com.huziyang520.keenlib.config.KeenConfigMigration;
import com.huziyang520.keenlib.config.KeenConfigScope;
import com.huziyang520.keenlib.config.KeenLabelKeys;
import com.huziyang520.keenlib.platform.Services;
import com.huziyang520.keenlib.platform.services.SpecBinding;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the spec through Forge Config API Port and registers it under KeenLib's mod id.
 *
 * <p>Only reached when that mod is installed; the caller keeps its types out of the always-loaded path.
 */
final class FcapConfigBridge {

    private FcapConfigBridge() {
    }

    static SpecBinding register(KeenBusinessConfig config, String fileName, KeenConfigScope scope) {
        boolean missing = !Files.exists(Services.PLATFORM.getConfigDir().resolve(fileName));
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        Map<String, ModConfigSpec.ConfigValue<?>> values = new LinkedHashMap<>();
        defineGrouped(builder, config.entries(), values);
        ModConfigSpec spec = builder.build();
        ConfigRegistry.INSTANCE.register(config.modId(), type(scope), spec, fileName);
        Binding binding = new Binding(spec, values);
        if (missing && spec.isLoaded()) {
            KeenConfigMigration.importJson(KeenConfig.create(config.modId()), config.entries(), binding);
        }
        registerScreen(config.modId());
        return binding;
    }

    /** Maps a business scope onto Forge Config API Port's config types (26.4: LOCAL / CLIENT / SYNCED). */
    private static ModConfig.Type type(KeenConfigScope scope) {
        return switch (scope) {
            case CLIENT -> ModConfig.Type.CLIENT;
            case SERVER -> ModConfig.Type.SYNCED;
            default -> ModConfig.Type.LOCAL;
        };
    }

    /**
     * Gives the business mod its own entry in the mod list, next to the one KeenLib's aggregate screen
     * already shows. Without this only KeenLib's screen reaches those options, which is the opposite of
     * what NeoForge users see.
     *
     * <p>The screen registry is client-only; on a dedicated server the class is missing, so the call is
     * contained rather than guarded by a side check that would depend on loader internals.
     */
    private static void registerScreen(String modId) {
        try {
            fuzs.forgeconfigapiport.fabric.api.v6.client.ConfigScreenFactoryRegistry.INSTANCE.register(
                    modId, (container, parent) -> new fuzs.forgeconfigapiport.fabric.neoforge.client.gui.ConfigurationScreen(
                            container, parent));
        } catch (Throwable ignored) {
            // no client screen registry here (dedicated server)
        }
    }

    /** Defines every entry, opening a spec section whenever the category changes (see the NeoForge twin). */
    private static void defineGrouped(ModConfigSpec.Builder builder, java.util.List<KeenConfigEntry<?>> entries,
                                      Map<String, ModConfigSpec.ConfigValue<?>> values) {
        String open = null;
        for (KeenConfigEntry<?> entry : entries) {
            String category = entry.categoryKey();
            if (!java.util.Objects.equals(category, open)) {
                if (open != null) {
                    builder.pop();
                }
                if (category != null) {
                    // push() consumes the pending translation key into the section path, so it must be set first.
                    String titleKey = KeenLabelKeys.keyOf(entry.categoryTitle());
                    if (titleKey != null) {
                        builder.translation(titleKey);
                    }
                    builder.push(category);
                }
                open = category;
            }
            define(builder, entry, values);
        }
        if (open != null) {
            builder.pop();
        }
    }

    private static void define(ModConfigSpec.Builder builder, KeenConfigEntry<?> entry,
                               Map<String, ModConfigSpec.ConfigValue<?>> values) {
        String comment = KeenLabelKeys.commentOf(entry.tooltip());
        if (comment != null) {
            builder.comment(comment);
        }
        String labelKey = KeenLabelKeys.keyOf(entry.label());
        if (labelKey != null) {
            builder.translation(labelKey);
        }
        String key = entry.key();
        // The primitive overloads return BooleanValue / IntValue / DoubleValue; the generic one returns a plain
        // ConfigValue, which the native screen renders as an unsupported element.
        switch (entry.kind()) {
            case BOOLEAN -> values.put(key, builder.define(key, ((Boolean) entry.defaultValue()).booleanValue()));
            case INT -> values.put(key, builder.defineInRange(key, ((Integer) entry.defaultValue()).intValue(),
                    entry.min(), entry.max()));
            case DOUBLE -> values.put(key, builder.defineInRange(key, ((Double) entry.defaultValue()).doubleValue(),
                    entry.minDecimal(), entry.maxDecimal()));
            case STRING -> values.put(key, builder.define(key, (String) entry.defaultValue()));
            case STRING_LIST -> values.put(key, builder.defineListAllowEmpty(key,
                    stringList(entry.defaultValue()), () -> "", element -> element instanceof String));
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> stringList(Object value) {
        return (List<String>) value;
    }

    private static final class Binding implements SpecBinding {

        private final ModConfigSpec spec;
        private final Map<String, ModConfigSpec.ConfigValue<?>> values;

        private Binding(ModConfigSpec spec, Map<String, ModConfigSpec.ConfigValue<?>> values) {
            this.spec = spec;
            this.values = values;
        }

        private boolean loaded() {
            return spec.isLoaded();
        }

        @Override
        public boolean has(String key) {
            return values.containsKey(key);
        }

        @Override
        public boolean getBoolean(String key, boolean fallback) {
            Object value = loaded() ? get(key) : null;
            return value instanceof Boolean flag ? flag : fallback;
        }

        @Override
        public int getInt(String key, int fallback) {
            Object value = loaded() ? get(key) : null;
            return value instanceof Number number ? number.intValue() : fallback;
        }

        @Override
        public double getDouble(String key, double fallback) {
            Object value = loaded() ? get(key) : null;
            return value instanceof Number number ? number.doubleValue() : fallback;
        }

        @Override
        public String getString(String key, String fallback) {
            Object value = loaded() ? get(key) : null;
            return value instanceof String text ? text : fallback;
        }

        @Override
        public List<String> getStringList(String key, List<String> fallback) {
            Object value = loaded() ? get(key) : null;
            if (value instanceof List<?> list) {
                List<String> strings = new ArrayList<>();
                for (Object element : list) {
                    if (element instanceof String text) {
                        strings.add(text);
                    }
                }
                return strings;
            }
            return fallback;
        }

        private Object get(String key) {
            ModConfigSpec.ConfigValue<?> value = values.get(key);
            return value == null ? null : value.get();
        }

        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public void set(String key, Object value) {
            if (!loaded()) {
                return;
            }
            ModConfigSpec.ConfigValue target = values.get(key);
            if (target != null) {
                target.set(value);
            }
        }

        @Override
        public boolean save() {
            if (!loaded()) {
                return false;
            }
            try {
                spec.save();
                return true;
            } catch (Throwable t) {
                Constants.LOG.error("Failed to save config spec", t);
                return false;
            }
        }
    }
}
