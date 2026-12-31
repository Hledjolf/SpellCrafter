package spellcrafter.hytale;

import java.math.BigDecimal;
import java.util.function.Consumer;

import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;

import hledjolf.conditions.api.Conditions;
import hledjolf.conditions.api.Context;
import hledjolf.conditions.api.Evaluation;
import hledjolf.conditions.api.JsonObjectView;
import hledjolf.conditions.api.Registered;
import hledjolf.conditions.api.TypeRegistration;

import spellcrafter.core.editor.DraftFacts;

/**
 * SpellCrafter's condition types in CommandDeck's library (design/showcase-quests.md section 3): {@code spellcrafter.draft}, about the player's spell editor draft, and {@code spellcrafter.built}, about
 * their last save. Public ids: they only gain fields.
 *
 * <p>Only touched when the library's classes are there ({@link LibraryConditions#find} checks first).
 */
final class EditorConditions {
    static final String DRAFT = "spellcrafter.draft";
    static final String BUILT = "spellcrafter.built";
    private static final String VESSEL = "\"vessel\":{\"enum\":[\"scroll\",\"potion\",\"wand\"]}";
    private static final String AFFECTS = "\"affects\":{\"enum\":[\"others\",\"all\",\"enemies\",\"allies\",\"other_allies\"]}";
    private static final String DRAFT_SCHEMA = "{\"type\":\"object\",\"required\":[\"type\"],\"properties\":{\"type\":{\"const\":\"" + DRAFT
            + "\"},\"subject\":{\"type\":\"string\"},\"template\":{\"enum\":[\"bolt\",\"hex\",\"touch\",\"blessing\"]},"
            + "\"effects_at_least\":{\"type\":\"integer\"},\"burst\":{\"type\":\"boolean\"},\"riders_at_least\":{\"type\":\"integer\"},"
            + "\"zone\":{\"enum\":[\"start\",\"1\",\"2-3\",\"4\"]}," + VESSEL + "," + AFFECTS + "},\"additionalProperties\":false}";
    private static final String BUILT_SCHEMA = "{\"type\":\"object\",\"required\":[\"type\"],\"properties\":{\"type\":{\"const\":\"" + BUILT
            + "\"},\"subject\":{\"type\":\"string\"},\"within\":{\"type\":\"integer\"},\"cast\":{\"type\":\"boolean\"}," + VESSEL
            + ",\"category\":{\"type\":\"string\"}," + AFFECTS + "},\"additionalProperties\":false}";

    private final EditorWindows editors;

    private EditorConditions(EditorWindows editors) {
        this.editors = editors;
    }

    static void register(EditorWindows editors, Consumer<String> log) {
        Conditions lib = Conditions.lookup();
        if (lib == null) return;
        EditorConditions e = new EditorConditions(editors);
        report(lib.registerType(new TypeRegistration(DRAFT, SpellCrafterPlugin.MOD_ID, DRAFT_SCHEMA, e::draft,
                "The player's spell editor draft meets every field given: its template, number of effects, burst, riders, zone, vessel and what its burst catches")),
                DRAFT, log);
        report(lib.registerType(new TypeRegistration(BUILT, SpellCrafterPlugin.MOD_ID, BUILT_SCHEMA, e::built,
                "The player saved a spell in the spell editor within this many seconds (1800 by default); with cast, they've cast it since; with affects, its burst catches that")),
                BUILT, log);
    }

    private static void report(Registered r, String type, Consumer<String> log) {
        log.accept(r.ok() ? "registered condition type " + type : "the condition library refused " + type + ": " + r.reason());
    }

    private Evaluation draft(JsonObjectView c, Context ctx) {
        String who = subject(c, ctx);
        if (who == null) return Evaluation.unknown("no player to ask about");
        DraftFacts f = editors.draftOf(who);
        return Evaluation.of(f != null && f.meets(c.string("template"), whole(c, "effects_at_least"), c.bool("burst"),
                whole(c, "riders_at_least"), c.string("zone"), c.string("vessel"), c.string("affects")));
    }

    private Evaluation built(JsonObjectView c, Context ctx) {
        String who = subject(c, ctx);
        if (who == null) return Evaluation.unknown("no player to ask about");
        return Evaluation.of(editors.built().matches(who, whole(c, "within"), c.bool("cast"), c.string("vessel"),
                c.string("category"), c.string("affects"), System.currentTimeMillis()));
    }

    private static Long whole(JsonObjectView c, String field) {
        BigDecimal n = c.number(field);
        return n == null ? null : n.longValue();
    }

    /** {@code {self}} (the default) is the actor, {@code {target}} the target, others the consumer's own, else a player's name. */
    private static String subject(JsonObjectView c, Context ctx) {
        String s = c.string("subject");
        if (s == null || s.equals("{self}")) return ctx.actor();
        if (s.equals("{target}")) return ctx.target();
        if (s.startsWith("{") && s.endsWith("}")) return ctx.placeholders().get(s.substring(1, s.length() - 1));
        for (PlayerRef p : Universe.get().getPlayers()) {
            if (p.getUsername().equalsIgnoreCase(s) || p.getUuid().toString().equalsIgnoreCase(s)) return p.getUuid().toString();
        }
        return null;
    }
}
