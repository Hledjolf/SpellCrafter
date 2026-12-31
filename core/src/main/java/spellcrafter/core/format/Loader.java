package spellcrafter.core.format;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import spellcrafter.core.json.Json;
import spellcrafter.core.model.Model.Circumstance;
import spellcrafter.core.model.Model.Group;
import spellcrafter.core.model.Model.Spell;
import spellcrafter.core.model.Model.Vessel;

/**
 * A server's content load (release-1.0.1.md 6 and 7): every mod's spells, then every mod's vessels, then the
 * server's override files. Game-free, and the same on every adapter; the adapter finds the files.
 *
 * <ul>
 * <li>A file that can't be read (JSON, its {@code format} line, its {@code mod.id}) is refused whole; inside a
 * readable file, a bad entry skips only itself.
 * <li>A vessel whose spell didn't load is skipped ({@code unknown_spell}).
 * <li>An override file names the mod it overrides in {@code mod.id}. Each entry replaces the loaded spell (or vessel)
 * with its id, or with {@code { "id", "disabled": true }} switches it off. An id the mod doesn't have is refused
 * ({@code override_unknown}): overrides never add. A file for a mod that isn't loaded is held, and applies once it is.
 * A replacement vessel without {@code bindings} keeps the original's, so the game's existing item casts the new spell.
 * </ul>
 */
public final class Loader {
    private Loader() {
    }

    /** A file to read: where it came from (for messages) and its text. */
    public record Source(String name, String text) {
    }

    /** The files of one load. Override files are the server's ({@code overrides/<mod>/}). */
    public record Input(List<Source> spellPacks, List<Source> vesselFiles, List<Source> overrideSpells,
            List<Source> overrideVessels, List<String> disabledMods) {
        public Input(List<Source> spellPacks, List<Source> vesselFiles) {
            this(spellPacks, vesselFiles, List.of(), List.of(), List.of());
        }
    }

    /**
     * One line of the load's report. {@code kind}: {@code refused} (the whole file), {@code skipped} (one entry),
     * {@code warning}, {@code replaced} and {@code disabled} (an override applied), {@code held} (an override file for
     * a mod that isn't loaded), {@code off} (a pack left out by {@code DisabledPacks}). {@code code} and
     * {@code pointer} are empty for the last four.
     */
    public record Note(String kind, String file, String code, String pointer, String message) {
        /** The note as one log line. */
        public String line() {
            return switch (kind) {
                case "warning" -> file + pointer + ": warning " + code + ": " + message;
                case "refused", "skipped" -> file + pointer + ": " + code + ": " + message;
                default -> message;
            };
        }
    }

    /** What loaded: spells and vessels by id, in load order, and what the overrides touched. */
    public record Result(Map<String, Spell> spells, Map<String, Vessel> vessels, Map<String, Group> groups,
            Map<String, Circumstance> circumstances, Set<String> overridden, List<String> disabledMods, List<String> heldMods, List<Note> notes) {
        public Result {
            spells = Collections.unmodifiableMap(spells);
            groups = Collections.unmodifiableMap(groups);
            circumstances = Collections.unmodifiableMap(circumstances);
            vessels = Collections.unmodifiableMap(vessels);
            overridden = Collections.unmodifiableSet(overridden);
            disabledMods = List.copyOf(disabledMods);
            heldMods = List.copyOf(heldMods);
            notes = List.copyOf(notes);
        }
    }

    public static Result load(Input in, Formats.Options opt) {
        Map<String, Spell> spells = new LinkedHashMap<>();
        Map<String, Vessel> vessels = new LinkedHashMap<>();
        Map<String, Group> groups = new LinkedHashMap<>();
        Map<String, Circumstance> circumstances = new LinkedHashMap<>();
        Set<String> overridden = new LinkedHashSet<>();
        Set<String> mods = new LinkedHashSet<>();
        List<String> off = new ArrayList<>();
        List<String> held = new ArrayList<>();
        List<Note> notes = new ArrayList<>();

        for (Source s : in.spellPacks()) {
            Formats.Loaded<Formats.Pack> l = read(s, notes, j -> Formats.loadPack(j, opt, false));
            if (l == null) continue;
            String mod = l.value().modId();
            if (in.disabledMods().contains(mod)) {
                if (!off.contains(mod)) {
                    off.add(mod);
                    notes.add(info("off", s, "spell pack of " + mod + " is off (DisabledPacks)"));
                }
                continue;
            }
            report(s, l, notes);
            mods.add(mod);
            for (Group g : l.value().groups()) groups.putIfAbsent(g.id(), g);
            for (Circumstance c : l.value().circumstances()) {
                if (circumstances.putIfAbsent(c.id(), c) != null) {
                    notes.add(new Note("skipped", s.name(), "duplicate_id", "", "circumstance " + c.id() + " is loaded twice"));
                }
            }
            for (int i = 0; i < l.value().spells().size(); i++) {
                Spell sp = l.value().spells().get(i);
                if (spells.putIfAbsent(sp.id(), sp) != null) {
                    notes.add(new Note("skipped", s.name(), "duplicate_id", "", "spell " + sp.id() + " is loaded twice"));
                }
            }
        }

        // Spell overrides first, so vessels are checked against the spells that will be cast.
        for (Source s : in.overrideSpells()) {
            Formats.Loaded<Formats.Pack> l = read(s, notes, j -> Formats.loadPack(j, opt, true));
            if (l == null) continue;
            String mod = l.value().modId();
            if (!mods.contains(mod)) {
                held.add(mod);
                notes.add(info("held", s, "override of " + mod + " held: " + (off.contains(mod) ? "its pack is off" : "it isn't loaded")));
                continue;
            }
            report(s, l, notes);
            List<Spell> list = l.value().spells();
            for (int i = 0; i < list.size(); i++) {
                Spell sp = list.get(i);
                if (!spells.containsKey(sp.id())) {
                    notes.add(unknown(s, "spell", sp.id(), mod));
                    continue;
                }
                spells.put(sp.id(), sp);
                overridden.add(sp.id());
                notes.add(info("replaced", s, "override: " + sp.id() + " replaced (server)"));
            }
            for (String id : l.disabled()) {
                if (spells.remove(id) == null) {
                    notes.add(unknown(s, "spell", id, mod));
                    continue;
                }
                overridden.add(id);
                notes.add(info("disabled", s, "override: " + id + " disabled (server)"));
            }
        }

        for (Source s : in.vesselFiles()) {
            Formats.Loaded<Formats.VesselPack> l = read(s, notes, j -> Formats.loadVessels(j, false));
            if (l == null) continue;
            if (in.disabledMods().contains(l.value().modId())) continue;
            report(s, l, notes);
            mods.add(l.value().modId());
            List<Vessel> list = l.value().vessels();
            for (int i = 0; i < list.size(); i++) {
                Vessel v = list.get(i);
                Problem p = spellProblem(v, spells);
                if (p != null) {
                    notes.add(new Note("skipped", s.name(), p.code(), "/vessels/" + i + p.pointer(), p.message()));
                } else if (vessels.putIfAbsent(v.id(), v) != null) {
                    notes.add(new Note("skipped", s.name(), "duplicate_id", "", "vessel " + v.id() + " is loaded twice"));
                }
            }
        }

        for (Source s : in.overrideVessels()) {
            Formats.Loaded<Formats.VesselPack> l = read(s, notes, j -> Formats.loadVessels(j, true));
            if (l == null) continue;
            String mod = l.value().modId();
            if (!mods.contains(mod)) {
                if (!held.contains(mod)) held.add(mod);
                notes.add(info("held", s, "override of " + mod + " held: " + (off.contains(mod) ? "its pack is off" : "it isn't loaded")));
                continue;
            }
            report(s, l, notes);
            for (Vessel v : l.value().vessels()) {
                Vessel was = vessels.get(v.id());
                if (was == null) {
                    notes.add(unknown(s, "vessel", v.id(), mod));
                    continue;
                }
                Vessel now = v.bindings() == null ? new Vessel(v.id(), v.kind(), v.spell(), v.recipe(), was.bindings()) : v;
                Problem p = spellProblem(now, spells);
                if (p != null) {
                    notes.add(new Note("skipped", s.name(), p.code(), "", v.id() + ": " + p.message()));
                    continue;
                }
                vessels.put(v.id(), now);
                overridden.add(v.id());
                notes.add(info("replaced", s, "override: " + v.id() + " replaced (server)"));
            }
            for (String id : l.disabled()) {
                if (vessels.remove(id) == null) {
                    notes.add(unknown(s, "vessel", id, mod));
                    continue;
                }
                overridden.add(id);
                notes.add(info("disabled", s, "override: " + id + " disabled (server)"));
            }
        }

        // A vessel override can't undo a spell override: recheck every vessel against the spells as they stand.
        for (var it = vessels.values().iterator(); it.hasNext();) {
            Vessel v = it.next();
            Problem p = spellProblem(v, spells);
            if (p == null) continue;
            it.remove();
            notes.add(new Note("skipped", "overrides", p.code(), "", v.id() + ": " + p.message()));
        }
        return new Result(spells, vessels, groups, circumstances, overridden, off, held, notes);
    }

    /**
     * Every group {@code s} is in (spell-format 9), in the groups' order: the group lists it, the spell lists the
     * group, or it matches the group's {@code include} (its categories, or a group it includes) and {@code exclude}
     * doesn't name it. Groups the spell lists that aren't loaded still count: the spell says it's in them.
     */
    public static List<String> groupsOf(Spell s, Map<String, Group> groups) {
        Set<String> out = new LinkedHashSet<>();
        for (Group g : groups.values()) if (inGroup(s, g, groups, new LinkedHashSet<>())) out.add(g.id());
        out.addAll(s.groups());
        return List.copyOf(out);
    }

    private static boolean inGroup(Spell s, Group g, Map<String, Group> groups, Set<String> seen) {
        if (!seen.add(g.id())) return false; // the loader refuses loops; this only guards
        if (g.members().contains(s.id()) || s.groups().contains(g.id())) return true;
        if (g.exclude().contains(s.id())) return false;
        for (String c : g.includeCategories()) if (s.categories().contains(c)) return true;
        for (String inc : g.includeGroups()) {
            Group in = groups.get(inc);
            if (in != null && inGroup(s, in, groups, seen)) return true;
        }
        return false;
    }

    /** Whether a vessel can hold its spell: the spell is loaded, and a potion's is self-delivered. */
    private static Problem spellProblem(Vessel v, Map<String, Spell> spells) {
        Formats.VesselPack one = new Formats.VesselPack("1.0", "", null, List.of(v));
        List<Problem> ps = Formats.checkVessels(one, spells);
        if (ps.isEmpty()) return null;
        Problem p = ps.get(0);
        return new Problem(p.code(), p.pointer().substring("/vessels/0".length()), p.message());
    }

    private interface Reader<T> {
        Parsed<Formats.Loaded<T>> read(Json doc);
    }

    private static <T> Formats.Loaded<T> read(Source s, List<Note> notes, Reader<T> r) {
        Parsed<Json> j = Formats.json(s.text());
        Parsed<Formats.Loaded<T>> p = j instanceof Parsed.Ok<Json> ok ? r.read(ok.value())
                : new Parsed.Invalid<>(((Parsed.Invalid<Json>) j).problems());
        if (p instanceof Parsed.Ok<Formats.Loaded<T>> ok) return ok.value();
        for (Problem x : ((Parsed.Invalid<Formats.Loaded<T>>) p).problems()) {
            notes.add(new Note("refused", s.name(), x.code(), x.pointer(), x.message()));
        }
        return null;
    }

    private static void report(Source s, Formats.Loaded<?> l, List<Note> notes) {
        for (Problem p : l.skipped()) notes.add(new Note("skipped", s.name(), p.code(), p.pointer(), p.message()));
        for (Problem p : l.warnings()) notes.add(new Note("warning", s.name(), p.code(), p.pointer(), p.message()));
    }

    private static Note info(String kind, Source s, String message) {
        return new Note(kind, s.name(), "", "", message);
    }

    private static Note unknown(Source s, String what, String id, String mod) {
        return new Note("skipped", s.name(), "override_unknown", "", "override of " + what + " " + id + ": " + mod
                + " has no such " + what + " (overrides replace or disable, never add)");
    }
}
