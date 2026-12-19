package net.nosam08.enchantmaxxing.info.viewers;

import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.LanguageAdapterException;
import net.fabricmc.loader.api.ModContainer;

/**
 * Builds FTT's recipe viewer plugins without compiling against the viewers. {@code fabric.mod.json}
 * lists JEI's {@code jei_mod_plugin} entrypoint with this adapter, and Fabric asks it for an instance
 * of JEI's plugin interface only when JEI is installed and loads its plugins. Without JEI, Fabric
 * never calls {@link #create}, and nothing of JEI's is touched.
 */
public final class ViewerPluginAdapter implements LanguageAdapter {

    @Override
    public <T> T create(ModContainer mod, String value, Class<T> type) throws LanguageAdapterException {
        if ("jei".equals(value)) {
            try {
                return JeiBridge.createPlugin(type);
            } catch (RuntimeException e) {
                throw new LanguageAdapterException("Couldn't make FTT's JEI plugin: " + e);
            }
        }
        throw new LanguageAdapterException("Unknown FTT viewer plugin: " + value);
    }
}
