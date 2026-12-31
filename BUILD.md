# Building SpellCrafter

You need a JDK 25 and the Gradle wrapper in this repository, and three jars (none is bundled):

- **Hytale's server jar.** By default the build looks in the launcher's install folder:
  `%APPDATA%\\Hytale\\install\\release\\package\\game\\latest\\Server\\HytaleServer.jar`.
- **BuffEffects 1.1.1's jar** and **CommandDeck 1.4.6's jar**, for their APIs. By default:
  `%APPDATA%\\Hytale\\UserData\\Mods\\BuffEffects-1.1.1.jar` and `...\\Mods\\CommandDeck-1.4.6.jar`.

Elsewhere? Pass their paths:

```
gradlew jar -PreleaseBuild -PhytaleServerJar=<HytaleServer.jar> -PbuffEffectsJar=<BuffEffects jar> -PcommandDeckJar=<CommandDeck jar>
```

**The art is withheld.** The vessels' textures and icons are recoloured from Hytale's own art, so they aren't in this
repository (each art folder's `WITHHELD.md` lists them), and the build stops to say so. The complete mod, art and all,
is on CurseForge. To build a jar without the art anyway, add `-PwithoutArt`: its scrolls and wands will have no
textures.

The plugin is written to `build\\mods\\SpellCrafter-1.0.4.jar`. Put it in your mods folder, with BuffEffects 1.1.1,
CommandDeck 1.4.6 and Mod Settings Manager 1.1.1 or later.

`core\\` is the game-agnostic engine; `adapters\\hytale\\` is the Hytale plugin. The spell pack, vessels and
effects it ships are in `adapters\\hytale\\src\\main\\resources\\` (`spellcrafter\\`, `Effects\\`, `Server\\`).
