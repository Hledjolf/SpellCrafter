package spellcrafter.hytale.casting;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import spellcrafter.core.editor.Editor;
import spellcrafter.core.format.Formats;
import spellcrafter.core.format.Parsed;
import spellcrafter.core.json.Json;
import spellcrafter.core.json.JsonWriter;

/**
 * Each player's last save in the spell editor, and whether they've cast that spell since (design/showcase-quests.md
 * section 3, the condition {@code spellcrafter.built}). Kept in {@code built.json} in the plugin's data folder, so it
 * survives a restart.
 */
public final class BuiltSpells {
    public static final String FILE = "built.json";
    public static final long WITHIN_SECONDS = 1800;

    /** One player's last save. {@code at}: milliseconds since 1970; {@code affects}: what its burst catches, or null. */
    public record Built(String spell, long at, boolean cast, List<String> vessels, List<String> categories, String affects) {
        public Built {
            vessels = List.copyOf(vessels);
            categories = List.copyOf(categories);
        }

        public Built(String spell, long at, boolean cast, List<String> vessels, List<String> categories) {
            this(spell, at, cast, vessels, categories, null);
        }
    }

    private final Path file;
    private final Consumer<String> log;
    private final Map<String, Built> byPlayer = new ConcurrentHashMap<>();

    public BuiltSpells(Path dataDir, Consumer<String> log) {
        this.file = dataDir.resolve(FILE);
        this.log = log;
        read();
    }

    public Built of(String player) {
        return player == null ? null : byPlayer.get(player);
    }

    /** The player saved this draft now. Call {@link #write} after. */
    public void saved(String player, Editor.Draft d, long now) {
        byPlayer.put(player, new Built(d.id(), now, false, d.vessels(), strings(d.spell().get("categories")),
                spellcrafter.core.editor.DraftFacts.affectsOf(d.spell())));
    }

    /** The player cast a spell from a vessel. True when that changed their record (then {@link #write} it). */
    public boolean cast(String player, String spell) {
        Built b = of(player);
        if (b == null || b.cast() || !b.spell().equals(spell)) return false;
        return byPlayer.replace(player, b, new Built(b.spell(), b.at(), true, b.vessels(), b.categories(), b.affects()));
    }

    /** The condition's answer; null for a field that isn't asked ({@code within}: {@link #WITHIN_SECONDS}). */
    public boolean matches(String player, Long within, Boolean cast, String vessel, String category, long now) {
        return matches(player, within, cast, vessel, category, null, now);
    }

    /** The same, with what the saved spell's burst catches. */
    public boolean matches(String player, Long within, Boolean cast, String vessel, String category, String affects, long now) {
        Built b = of(player);
        return b != null && (affects == null || affects.equals(b.affects())) && now - b.at() <= (within == null ? WITHIN_SECONDS : within) * 1000
                && (cast == null || !cast || b.cast())
                && (vessel == null || b.vessels().contains(vessel))
                && (category == null || b.categories().contains(category));
    }

    private void read() {
        if (!Files.isRegularFile(file)) return;
        try {
            if (!(Formats.json(Files.readString(file, StandardCharsets.UTF_8)) instanceof Parsed.Ok<Json> ok)
                    || !(ok.value() instanceof Json.Obj o) || !(o.get("players") instanceof Json.Obj ps)) {
                log.accept(FILE + " is unreadable: nobody has built a spell");
                return;
            }
            for (Map.Entry<String, Json> e : ps.members().entrySet()) {
                if (!(e.getValue() instanceof Json.Obj b) || !(b.get("spell") instanceof Json.Str s)
                        || !(b.get("at") instanceof Json.Num at)) continue;
                byPlayer.put(e.getKey(), new Built(s.value(), Long.parseLong(at.text()),
                        b.get("cast") instanceof Json.Bool c && c.value(), strings(b.get("vessels")), strings(b.get("categories")),
                        b.get("affects") instanceof Json.Str a ? a.value() : null));
            }
        } catch (IOException | NumberFormatException e) {
            log.accept("couldn't read " + FILE + ": " + e);
        }
    }

    /** Writes the file: whole, then moved into place. */
    public synchronized void write() {
        Map<String, Json> ps = new TreeMap<>();
        for (Map.Entry<String, Built> e : byPlayer.entrySet()) {
            Built b = e.getValue();
            Json.Obj o = JsonWriter.obj("spell", new Json.Str(b.spell()), "at", new Json.Num(Long.toString(b.at())),
                    "cast", new Json.Bool(b.cast()), "vessels", strs(b.vessels()), "categories", strs(b.categories()));
            if (b.affects() != null) {
                Map<String, Json> m = new java.util.LinkedHashMap<>(o.members());
                m.put("affects", new Json.Str(b.affects()));
                o = new Json.Obj(m);
            }
            ps.put(e.getKey(), o);
        }
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(FILE + ".tmp");
            Files.writeString(tmp, DefaultPack.pretty(JsonWriter.obj("players", new Json.Obj(ps))), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.accept("couldn't write " + FILE + ": " + e);
        }
    }

    private static List<String> strings(Json j) {
        List<String> out = new ArrayList<>();
        if (j instanceof Json.Arr a) for (Json x : a.items()) if (x instanceof Json.Str s) out.add(s.value());
        return out;
    }

    private static Json strs(List<String> in) {
        List<Json> out = new ArrayList<>();
        for (String s : in) out.add(new Json.Str(s));
        return new Json.Arr(out);
    }
}
