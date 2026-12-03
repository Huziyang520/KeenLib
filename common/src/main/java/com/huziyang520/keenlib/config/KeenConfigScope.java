package com.huziyang520.keenlib.config;

/**
 * Which side owns a business mod's options.
 *
 * <p>This is the KeenLib-side twin of the loader's config type: the loader backend maps it to its own
 * enum, and the file name carries the same suffix so the two loaders agree on where the values live.
 */
public enum KeenConfigScope {

    /** Per-client preferences. The only scope that never reaches the server. */
    CLIENT("client"),
    /**
     * Gameplay values that both sides must agree on. Loaded on a dedicated server as well, and pushed to
     * clients by the loader (NeoForge) or shared through the same file (Fabric).
     */
    COMMON("common"),
    /** Server-owned gameplay values; like {@link #COMMON} but never edited on the client. */
    SERVER("server");

    private final String suffix;

    KeenConfigScope(String suffix) {
        this.suffix = suffix;
    }

    /** File name suffix: {@code <modId>-<suffix>.toml}. */
    public String suffix() {
        return this.suffix;
    }

    /** @return whether the options of this scope are meaningful on a dedicated server. */
    public boolean serverSide() {
        return this != CLIENT;
    }
}
