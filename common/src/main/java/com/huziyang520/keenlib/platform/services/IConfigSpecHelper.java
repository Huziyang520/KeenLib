package com.huziyang520.keenlib.platform.services;

import com.huziyang520.keenlib.config.KeenBusinessConfig;
import com.huziyang520.keenlib.config.KeenConfigScope;

/**
 * Builds a loader config spec for one business config and registers it under KeenLib's own container,
 * so the loader's native config screen lists every business mod as one file.
 */
public interface IConfigSpecHelper {

    /**
     * Registers a client scoped spec. Kept for compatibility; new code goes through
     * {@link #register(KeenBusinessConfig, String, KeenConfigScope)}.
     *
     * @param config   the business config whose entries become spec values
     * @param fileName file name to register, {@code <modId>-client.toml}
     * @return the binding for those values, or {@code null} when this loader has no spec backend available
     */
    default SpecBinding register(KeenBusinessConfig config, String fileName) {
        return register(config, fileName, KeenConfigScope.CLIENT);
    }

    /**
     * @param config   the business config whose entries become spec values
     * @param fileName file name to register, {@code <modId>-<scope>.toml}
     * @param scope    which loader config type the file belongs to
     * @return the binding for those values, or {@code null} when this loader has no spec backend available
     */
    default SpecBinding register(KeenBusinessConfig config, String fileName, KeenConfigScope scope) {
        return null;
    }
}
