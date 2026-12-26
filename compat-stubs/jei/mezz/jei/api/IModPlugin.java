package mezz.jei.api;

import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

/** Compile-time stand-in for JEI's plugin interface: only the methods FTT implements. See ../README.md. */
public interface IModPlugin {
    Identifier getPluginUid();

    default void onRuntimeAvailable(IJeiRuntime jeiRuntime) {}

    default void onRuntimeUnavailable() {}
}
