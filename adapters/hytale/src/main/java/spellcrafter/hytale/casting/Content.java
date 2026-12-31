package spellcrafter.hytale.casting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import spellcrafter.core.eval.CastInput;
import spellcrafter.core.format.Formats;
import spellcrafter.core.format.Loader;
import spellcrafter.core.format.Parsed;
import spellcrafter.core.format.Problem;
import spellcrafter.core.json.Json;
import spellcrafter.core.model.Model;
import spellcrafter.core.model.Model.Profile;
import spellcrafter.core.model.Model.ServerSettings;
import spellcrafter.core.model.Model.Spell;
import spellcrafter.core.model.Model.Vessel;

/**
 * The loaded spells and vessels, read through the core. A vessel is found by its game item id (its
 * {@code bindings.hytale.item}). Anything the core refuses is reported in {@link #problems()} and left out; what
 * the server's overrides did is in {@link #notices()}.
 */
public final class Content {
    private final Map<String, Spell> spells = new LinkedHashMap<>();
    private final Map<String, Vessel> vessels = new LinkedHashMap<>();
    private final Map<String, Model.Group> groups = new LinkedHashMap<>();
    private final Map<String, Model.Circumstance> circumstances = new LinkedHashMap<>();
    private final Map<String, Vessel> byItem = new LinkedHashMap<>();
    private final List<String> problems = new ArrayList<>();
    private Profile profile;
    private ServerSettings settings = Model.DEFAULT_SETTINGS;
    private Settings options;
    private final List<String> disabled = new ArrayList<>();
    private final List<String> notices = new ArrayList<>();
    private final List<String> held = new ArrayList<>();
    private final java.util.Set<String> overridden = new java.util.LinkedHashSet<>();

    /** A document to read: where it came from (for messages) and its text. */
    public record Source(String name, String text) {
    }

    public static Content load(Source profileDoc, List<Source> spellPacks, List<Source> vesselFiles) {
        return load(profileDoc, spellPacks, vesselFiles, List.of());
    }

    /** As {@link #load(Source, List, List)}, leaving out the spell packs of the mods in {@code disabledMods}. */
    public static Content load(Source profileDoc, List<Source> spellPacks, List<Source> vesselFiles,
            List<String> disabledMods) {
        return load(profileDoc, spellPacks, vesselFiles, List.of(), List.of(), disabledMods);
    }

    /**
     * Every pack, then the server's override files (release-1.0.1.md 6 and 7), through the core's {@link Loader}.
     * A vessel must also name its Hytale item ({@code bindings.hytale.item}) to be used here.
     */
    public static Content load(Source profileDoc, List<Source> spellPacks, List<Source> vesselFiles,
            List<Source> overrideSpells, List<Source> overrideVessels, List<String> disabledMods) {
        Content c = new Content();
        Json pj = c.json(profileDoc);
        if (pj != null) c.profile = c.ok(profileDoc.name(), Formats.profile(pj));
        Loader.Result r = Loader.load(new Loader.Input(sources(spellPacks), sources(vesselFiles), sources(overrideSpells),
                sources(overrideVessels), disabledMods), Formats.Options.DEFAULT);
        for (Loader.Note n : r.notes()) {
            switch (n.kind()) {
                case "refused" -> c.problems.add(n.line() + " (the whole file is refused)");
                case "skipped" -> c.problems.add(n.line() + " (skipped)");
                case "warning" -> c.problems.add(n.line());
                default -> c.notices.add(n.line());
            }
        }
        c.spells.putAll(r.spells());
        c.groups.putAll(r.groups());
        c.circumstances.putAll(r.circumstances());
        c.disabled.addAll(r.disabledMods());
        c.held.addAll(r.heldMods());
        c.overridden.addAll(r.overridden());
        for (Vessel v : r.vessels().values()) {
            String item = hytaleItem(v);
            if (item == null) {
                c.problems.add(v.id() + ": no bindings.hytale.item, so it can't be used here");
                continue;
            }
            c.vessels.put(v.id(), v);
            c.byItem.put(item, v);
        }
        return c;
    }

    private static List<Loader.Source> sources(List<Source> in) {
        List<Loader.Source> out = new ArrayList<>();
        for (Source s : in) out.add(new Loader.Source(s.name(), s.text()));
        return out;
    }

    /**
     * Takes everything {@code other} loaded (spells, vessels, profile, problems), keeping this object, so the casting
     * rules that hold it see a {@code /spell reload}. Settings are set separately.
     */
    public synchronized void replaceWith(Content other) {
        spells.clear();
        spells.putAll(other.spells);
        vessels.clear();
        vessels.putAll(other.vessels);
        groups.clear();
        groups.putAll(other.groups);
        circumstances.clear();
        circumstances.putAll(other.circumstances);
        byItem.clear();
        byItem.putAll(other.byItem);
        problems.clear();
        problems.addAll(other.problems);
        disabled.clear();
        disabled.addAll(other.disabled);
        notices.clear();
        notices.addAll(other.notices);
        held.clear();
        held.addAll(other.held);
        overridden.clear();
        overridden.addAll(other.overridden);
        profile = other.profile;
    }

    /** The vessel's Hytale item id, or null. */
    public static String hytaleItem(Vessel v) {
        if (v.bindings() == null || !(v.bindings().get("hytale") instanceof Json.Obj h)) return null;
        return h.get("item") instanceof Json.Str s ? s.value() : null;
    }

    private Json json(Source s) {
        Parsed<Json> p = Formats.json(s.text());
        return ok(s.name(), p);
    }

    private <T> T ok(String name, Parsed<T> p) {
        if (p instanceof Parsed.Ok<T> ok) {
            for (Problem w : ok.warnings()) problems.add(name + w.pointer() + ": warning " + w.code() + ": " + w.message());
            return ok.value();
        }
        for (Problem x : ((Parsed.Invalid<T>) p).problems()) {
            problems.add(name + x.pointer() + ": " + x.code() + ": " + x.message());
        }
        return null;
    }

    public Profile profile() {
        return profile;
    }

    /** The server's caps and overrides ({@code spellcrafter.settings}); the defaults until set. */
    public ServerSettings settings() {
        return settings;
    }

    /** Sets the server's settings (from Mod Settings Manager, or the settings file). */
    public void settings(ServerSettings s) {
        settings = s == null ? Model.DEFAULT_SETTINGS : s;
    }

    /** Sets everything from {@code config.json}: the core's settings, the frequencies and the adapter's options. */
    public void options(Settings o) {
        options = o;
        settings(o == null ? null : o.server());
    }

    /** The adapter's options from {@code config.json}; null until set (then the defaults apply). */
    public Settings options() {
        return options;
    }

    /** Blocks a caster may move before a cast is interrupted (0.5 until set). */
    public double interruptDistance() {
        return options == null ? 0.5 : options.interruptDistance();
    }

    /** The mod ids whose spell packs were left out, being disabled. */
    public List<String> disabledPacks() {
        return Collections.unmodifiableList(disabled);
    }

    /** Every group the spell is in, resolved (spell-format 9); for the cast API's events. */
    public synchronized List<String> groupsOf(Spell s) {
        return Loader.groupsOf(s, groups);
    }

    /**
     * The circumstances in force for every cast: each loaded pack's, since a pack's are always in force and their
     * {@code when} does the gating (spell-format 6.2). The core keeps those that reach the spell.
     */
    public synchronized List<CastInput.InForce> inForce() {
        List<CastInput.InForce> out = new ArrayList<>();
        for (Model.Circumstance c : circumstances.values()) out.add(new CastInput.InForce(c, "server"));
        return out;
    }

    /** Every loaded spell group. */
    public synchronized List<Model.Group> groups() {
        return List.copyOf(groups.values());
    }

    public Spell spell(String id) {
        return spells.get(id);
    }

    public Map<String, Spell> spells() {
        return Collections.unmodifiableMap(spells);
    }

    public Map<String, Vessel> vessels() {
        return Collections.unmodifiableMap(vessels);
    }

    /** The vessel for a game item id, or null. */
    public Vessel vesselForItem(String itemId) {
        return byItem.get(itemId);
    }

    /** What the overrides did, and packs left out: {@code override: <id> replaced (server)}, held files, and so on. */
    public List<String> notices() {
        return Collections.unmodifiableList(notices);
    }

    /** The mods whose override files are held, the mod not being loaded. */
    public List<String> heldOverrides() {
        return Collections.unmodifiableList(held);
    }

    /** Whether the server's overrides replaced this spell or vessel (for {@code /spell info}). */
    public boolean overridden(String id) {
        return overridden.contains(id);
    }

    public List<String> problems() {
        return Collections.unmodifiableList(problems);
    }
}
