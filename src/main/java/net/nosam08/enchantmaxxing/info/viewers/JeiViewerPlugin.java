package net.nosam08.enchantmaxxing.info.viewers;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

/**
 * FTT's JEI plugin, listed under JEI's {@code jei_mod_plugin} entrypoint. It only keeps JEI's runtime
 * so {@link JeiBridge} can ask what's under the mouse. JEI loads it only when JEI is installed, so
 * without JEI this class is never touched. FTT compiles it against small stand-ins for JEI's API
 * (see {@code compat-stubs/}) that aren't shipped; in game the real JEI classes are used.
 */
public class JeiViewerPlugin implements IModPlugin {

    private static final Identifier UID = Identifier.fromNamespaceAndPath("enchantify", "viewer_hotkey");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        JeiBridge.setRuntime(jeiRuntime);
    }

    @Override
    public void onRuntimeUnavailable() {
        JeiBridge.setRuntime(null);
    }
}
