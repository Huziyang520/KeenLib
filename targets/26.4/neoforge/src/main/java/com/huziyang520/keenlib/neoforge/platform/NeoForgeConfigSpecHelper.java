package com.huziyang520.keenlib.neoforge.platform;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.config.KeenBusinessConfig;
import com.huziyang520.keenlib.config.KeenConfig;
import com.huziyang520.keenlib.config.KeenConfigEntry;
import com.huziyang520.keenlib.config.KeenConfigMigration;
import com.huziyang520.keenlib.config.KeenConfigScope;
import com.huziyang520.keenlib.config.KeenLabelKeys;
import com.huziyang520.keenlib.platform.Services;
import com.huziyang520.keenlib.platform.services.IConfigSpecHelper;
import com.huziyang520.keenlib.platform.services.SpecBinding;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds one {@link ModConfigSpec} per business config and registers it under KeenLib's own container,
 * so the native configuration screen lists every business mod as one file.
 */
public final class NeoForgeConfigSpecHelper implements IConfigSpecHelper {

    private static final Map<String, Pending> PENDING = new ConcurrentHashMap<>();
    private static IEventBus modBus;
    private static Boolean clientSide;

    /** Called from the mod constructor; the loading event is where the legacy JSON is moved into the spec. */
    public static void install(IEventBus eventBus) {
        if (modBus != null) {
            return;
        }
        modBus = eventBus;
        eventBus.addListener(NeoForgeConfigSpecHelper::onConfigLoading);
    }

    /** @return whether Minecraft's client classes are present, which a dedicated server never has */
    private static boolean clientSide() {
        if (clientSide == null) {
            try {
                Class.forName("net.minecraft.client.gui.screens.Screen");
                clientSide = Boolean.TRUE;
            } catch (ClassNotFoundException e) {
                clientSide = Boolean.FALSE;
            }
        }
        return clientSide;
    }

    @Override
    public SpecBinding register(KeenBusinessConfig config, String fileName, KeenConfigScope scope) {
        try {
            ModContainer container = ModList.get().getModContainerById(config.modId()).orElse(null);
            if (container == null) {
                Constants.LOG.error("No mod container for {}; config {} stays JSON", config.modId(), fileName);
                return null;
            }
            boolean missing = !Files.exists(Services.PLATFORM.getConfigDir().resolve(fileName));
            ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
            Map<String, ModConfigSpec.ConfigValue<?>> values = new LinkedHashMap<>();
            defineGrouped(builder, config.entries(), values);
            ModConfigSpec spec = builder.build();
            container.registerConfig(type(scope), spec, fileName);
            if (clientSide()) {
                try {
                    com.huziyang520.keenlib.neoforge.client.NeoForgeScreenBridge.attachTo(container);
                } catch (Throwable t) {
                    Constants.LOG.error("Failed to attach a config screen to {}", config.modId(), t);
                }
            }
            Binding binding = new Binding(spec, values);
            Pending pending = new Pending(binding, config, missing);
            PENDING.put(fileName, pending);
            if (spec.isLoaded()) {
                pending.importLegacy();
            }
            return binding;
        } catch (Throwable t) {
            Constants.LOG.error("Failed to register config spec {}", fileName, t);
            return null;
        }
    }

    /** Maps a business scope onto NeoForge's config types (26.4: LOCAL / CLIENT / SYNCED). */
    private static ModConfig.Type type(KeenConfigScope scope) {
        return switch (scope) {
            case CLIENT -> ModConfig.Type.CLIENT;
            case SERVER -> ModConfig.Type.SYNCED;
            default -> ModConfig.Type.LOCAL;
        };
    }

    private static void onConfigLoading(ModConfigEvent.Loading event) {
        Pending pending = PENDING.get(event.getConfig().getFileName());
        if (pending != null) {
            pending.importLegacy();
        }
    }

    /**
     * Defines every entry, opening a spec section whenever the category changes.
     *
     * <p>{@code ModConfigSpec.Builder#push}/{@code pop} is exactly the loader's own section mechanism, so
     * the native screen renders collapsible groups instead of one long list. Entries with no category stay
     * at the root. A category title given as a translatable component is passed to the builder so the
     * section header is localized; a literal title is left to the section path.
     */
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

    private record Pending(Binding binding, KeenBusinessConfig config, boolean specFileMissing) {

        void importLegacy() {
            if (!specFileMissing || !binding.loaded()) {
                return;
            }
            KeenConfigMigration.importJson(KeenConfig.create(config.modId()), config.entries(), binding);
        }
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
