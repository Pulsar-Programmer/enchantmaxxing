package net.nosam08.enchantmaxxing.config;

import main.walksy.lib.api.WalksyLibApi;

/**
 * WalksyLib entrypoint (registered under {@code walksylib} in fabric.mod.json). WalksyLib calls
 * {@link #getConfig()} during startup to discover FTT's config, load its saved values, and build the
 * ModMenu config screen. The inherited default returns the cached config from {@link EnchantifyConfigDefinition}.
 */
public class EnchantifyWalksyApi extends EnchantifyConfigDefinition implements WalksyLibApi {
}
