package spellcrafter.hytale;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.hypixel.hytale.assetstore.AssetPack;
import com.hypixel.hytale.common.plugin.PluginManifest;
import com.hypixel.hytale.server.core.asset.AssetModule;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.PluginBase;
import com.hypixel.hytale.server.core.plugin.PluginManager;

import spellcrafter.core.format.Formats;
import spellcrafter.core.format.Parsed;
import spellcrafter.core.json.Json;
import spellcrafter.hytale.casting.Content;

/**
 * Other mods' spell packs (the published format, docs/spell-format.md section 12): inside every loaded plugin's jar or
 * folder, {@code Spells/<Group>_<Name>.spells.json} and {@code Spells/<Group>_<Name>.vessels.json}, one of each at
 * most. The path mirrors BuffEffects' {@code Effects/<Group>_<Name>.effects.json} and Mod Settings Manager's
 * {@code Settings/<Group>_<Name>.settings.json}, until CommandDeck's shared loader finds sidecars for everyone
 * (UME-D085). SpellCrafter's own pack comes from its jar's data folder, not from here.
 *
 * <p>A file whose {@code mod.id} isn't the mod that ships it is refused, so no mod can publish spells under another's
 * id.
 */
final class PackDiscovery {
    static final String FOLDER = "Spells/";

    final List<Content.Source> spells = new ArrayList<>();
    final List<Content.Source> vessels = new ArrayList<>();

    private PackDiscovery() {
    }

    /** The file names found, for comparing two scans. */
    List<String> names() {
        List<String> out = new ArrayList<>();
        for (Content.Source s : spells) out.add(s.name());
        for (Content.Source s : vessels) out.add(s.name());
        return out;
    }

    static PackDiscovery scan(String self, Consumer<String> log) {
        PackDiscovery d = new PackDiscovery();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(self);
        // Every mod's asset pack, content-only mods included (a manifest and files, no code).
        try {
            for (AssetPack pack : AssetModule.get().getAssetPacks()) {
                PluginManifest m = pack.getManifest();
                if (m == null || pack.isCoreMod() || pack.getRoot() == null) continue;
                String mod = m.getGroup() + ":" + m.getName();
                if (!seen.add(mod)) continue;
                String base = FOLDER + m.getGroup() + "_" + m.getName();
                for (String kind : List.of("spells", "vessels")) {
                    String entry = base + "." + kind + ".json";
                    d.add(mod, kind, pack.getName() + "!/" + entry, readIn(pack.getRoot(), entry, log), log);
                }
            }
        } catch (RuntimeException e) {
            log.accept("couldn't list the asset packs: " + e);
        }
        // Then a Java mod without an asset pack: its jar or folder.
        List<PluginBase> plugins;
        try {
            plugins = List.copyOf(PluginManager.get().getPlugins());
        } catch (RuntimeException e) {
            log.accept("couldn't list the loaded mods: " + e);
            return d;
        }
        for (PluginBase p : plugins) {
            String mod = p.getManifest().getGroup() + ":" + p.getManifest().getName();
            if (!(p instanceof JavaPlugin jp) || jp.getFile() == null || !seen.add(mod)) continue;
            String base = FOLDER + p.getManifest().getGroup() + "_" + p.getManifest().getName();
            Path file = jp.getFile();
            for (String kind : List.of("spells", "vessels")) {
                String entry = base + "." + kind + ".json";
                d.add(mod, kind, file.getFileName() + "!/" + entry, read(file, entry, log), log);
            }
        }
        return d;
    }

    private void add(String mod, String kind, String name, String text, Consumer<String> log) {
        if (text == null) return;
        String named = modId(text);
        if (named != null && !named.equals(mod)) {
            log.accept("refused: " + name + " names mod " + named + ", but it's in " + mod + "'s files");
            return;
        }
        (kind.equals("spells") ? spells : vessels).add(new Content.Source(name, text));
        log.accept("found " + kind + " of " + mod + ": " + name);
    }

    private static String readIn(Path root, String entry, Consumer<String> log) {
        try {
            Path f = root.resolve(entry);
            return Files.isRegularFile(f) ? Files.readString(f, StandardCharsets.UTF_8) : null;
        } catch (IOException | RuntimeException e) {
            log.accept("couldn't read " + entry + " in " + root + ": " + e);
            return null;
        }
    }

    /** The document's {@code mod.id}, or null if it has none (the loader reports that). */
    private static String modId(String text) {
        Parsed<Json> p = Formats.json(text);
        return p instanceof Parsed.Ok<Json> ok && ok.value() instanceof Json.Obj o && o.get("mod") instanceof Json.Obj m
                && m.get("id") instanceof Json.Str s ? s.value() : null;
    }

    private static String read(Path file, String entry, Consumer<String> log) {
        try {
            if (Files.isDirectory(file)) {
                Path f = file.resolve(entry);
                return Files.isRegularFile(f) ? Files.readString(f, StandardCharsets.UTF_8) : null;
            }
            if (!Files.isRegularFile(file)) return null;
            try (FileSystem fs = FileSystems.newFileSystem(file, Map.of())) {
                Path f = fs.getPath(entry);
                return Files.isRegularFile(f) ? Files.readString(f, StandardCharsets.UTF_8) : null;
            }
        } catch (IOException | RuntimeException e) {
            log.accept("couldn't read " + entry + " in " + file + ": " + e);
            return null;
        }
    }
}
