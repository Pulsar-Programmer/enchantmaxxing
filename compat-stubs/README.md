# Compile-time stand-ins

FTT reads the hovered item from JEI through a JEI plugin, and a JEI plugin has to implement JEI's
`IModPlugin`. So that FTT builds without downloading JEI (its 26.4 builds and Maven host aren't
needed), `jei/` holds a copy of just the parts of that interface FTT uses, with the same names.

- They are compiled by the `compileViewerStubs` task in `build.gradle` and put on the compile
  classpath only. They are never packaged in the mod jar: in game, the names resolve to the real JEI
  classes, and only when JEI is installed (otherwise JEI never asks for FTT's plugin).
- `mc/` holds an empty `Identifier` so the stubs compile on their own. It is read from the source
  path only (`-implicit:none`), so no class is produced for it; FTT itself compiles against the real
  Minecraft `Identifier`.

If JEI renames these methods, update the stubs to match; everything else FTT asks JEI goes through
reflection in `info/viewers/JeiBridge.java` and simply switches JEI support off if it's gone.
