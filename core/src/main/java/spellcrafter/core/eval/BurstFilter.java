package spellcrafter.core.eval;

import java.util.function.Function;

import spellcrafter.core.model.Condition;

/**
 * Who a burst keeps (spell-format 7b), once the adapter has found the living entities in its radius and asked the
 * condition library about each one. The adapter asks; this decides, so the rule is the same on every game.
 *
 * <ul>
 * <li>The caster is kept by {@code all} and {@code allies}, and by nothing else, without asking.</li>
 * <li>{@code others} and {@code all} keep everyone else.</li>
 * <li>{@code allies} and {@code other_allies} keep a candidate the shared {@code allied} condition (subject the
 * candidate, with the caster) answers TRUE for.</li>
 * <li>{@code enemies} keeps a candidate the shared {@code hostile} condition answers TRUE for.</li>
 * <li>FALSE and UNKNOWN leave the candidate out.</li>
 * <li>Another player is only there to be kept where PvP is on, except for {@code allies} and {@code other_allies}
 * ({@link #mayCatch}).</li>
 * <li>Then the burst's {@code only}, when it has one: TRUE keeps, FALSE and UNKNOWN leave out.</li>
 * </ul>
 */
public final class BurstFilter {
    private BurstFilter() {
    }

    /**
     * Everyone in the burst's radius, once each. A game may keep players apart from its creatures (Hytale does), so
     * both are asked for by name: a search of the creatures alone never finds a friend. {@code struck}, what the bolt
     * hit (null for none), comes first: it's in its own burst however far its feet are from the centre.
     */
    public static <T> java.util.List<T> inReach(java.util.List<T> creatures, java.util.List<T> players, T struck) {
        java.util.LinkedHashSet<T> out = new java.util.LinkedHashSet<>();
        if (struck != null) out.add(struck);
        out.addAll(creatures);
        out.addAll(players);
        out.remove(null);
        return new java.util.ArrayList<>(out);
    }

    /**
     * Whether a candidate may be caught at all: another player only where PvP is on, except by an {@code allies} or
     * {@code other_allies} burst (a ward on a friend isn't PvP). Checked before anything is asked.
     */
    public static boolean mayCatch(String affects, boolean isCaster, boolean isPlayer, boolean pvp) {
        return !isPlayer || isCaster || pvp || "allied".equals(asks(affects));
    }

    /** Who a condition's placeholders name: {@code {self}}, {@code {target}} and the rest by name. */
    public record Subjects(String self, String target, java.util.Map<String, String> placeholders) {
    }

    /**
     * Who's who inside a burst's {@code only}: {@code {self}} is the candidate, so a condition with no
     * {@code subject} tests the candidate; {@code {caster}} is the caster; {@code {spell_target}} is the candidate
     * too. Everywhere else in a spell {@code {self}} is the caster.
     */
    public static Subjects onlySubjects(String caster, String candidate) {
        return new Subjects(candidate, candidate, java.util.Map.of("caster", caster, "spell_target", candidate));
    }

    /** The shared condition {@code affects} asks per candidate: {@code allied}, {@code hostile}, or null for none. */
    public static String asks(String affects) {
        return switch (affects) {
            case "allies", "other_allies" -> "allied";
            case "enemies" -> "hostile";
            default -> null;
        };
    }

    /** The leaf to ask for {@code affects}, as CommandDeck takes it, or null when it asks nothing. */
    public static String leaf(String affects) {
        String type = asks(affects);
        return type == null ? null : "{\"type\":\"" + type + "\",\"subject\":\"{spell_target}\",\"with\":\"{self}\"}";
    }

    /**
     * @param affects  the burst's {@code affects}
     * @param isCaster whether the candidate is the caster
     * @param relation the answer to {@link #asks}'s condition for this candidate (ignored when it asks none)
     * @param only     the burst's {@code only} for this candidate, or null when it has none
     */
    public static boolean keep(String affects, boolean isCaster, Tri relation, Tri only) {
        boolean kept;
        if (isCaster) {
            kept = affects.equals("all") || affects.equals("allies");
        } else {
            kept = asks(affects) == null || relation == Tri.TRUE;
        }
        return kept && (only == null || only == Tri.TRUE);
    }

    /**
     * Whether a payload lands on a candidate: a harmful payload skips a candidate the shared {@code noncombatant}
     * condition answers TRUE for; FALSE and UNKNOWN count as a combatant.
     */
    public static boolean lands(boolean harmful, Tri noncombatant) {
        return !(harmful && noncombatant == Tri.TRUE);
    }

    /** The leaf a payload asks about its target before a harmful effect lands, as CommandDeck takes it. */
    public static final String NONCOMBATANT_LEAF = "{\"type\":\"noncombatant\",\"subject\":\"{spell_target}\"}";

    /**
     * The spell's harmful {@code area} payloads on an {@code allies} or {@code other_allies} burst, for the warning
     * {@code harmful_on_allies}: legal (a sacrifice spell), but usually a slip. {@code harmful} answers an effect id,
     * null when it isn't known (then it isn't counted).
     */
    public static java.util.List<String> harmfulOnAllies(spellcrafter.core.model.Model.Spell spell,
            Function<String, Boolean> harmful) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String affects = spell.delivery() == null ? null : spell.delivery().burst();
        if (!"allies".equals(affects) && !"other_allies".equals(affects)) return out;
        for (spellcrafter.core.model.Model.Payload p : spell.payloads()) {
            if (!(p.fields().get("target") instanceof spellcrafter.core.json.Json.Str t) || !t.value().equals("area")) continue;
            if (!(p.fields().get("effect") instanceof spellcrafter.core.json.Json.Str e)) continue;
            if (Boolean.TRUE.equals(harmful.apply(e.value()))) out.add(p.id());
        }
        return out;
    }

    /** The warning's text for one payload. */
    public static String harmfulOnAlliesWarning(String payload) {
        return "harmful_on_allies: payload " + payload + " is harmful and lands on the caster's allies";
    }

    /** A condition tree in three-valued logic, each leaf answered by {@code leaf}. */
    public static Tri eval(Condition c, Function<Condition.Leaf, Tri> leaf) {
        if (c instanceof Condition.Leaf l) {
            Tri t = leaf.apply(l);
            return t == null ? Tri.UNKNOWN : t;
        }
        if (c instanceof Condition.Not n) {
            Tri t = eval(n.of(), leaf);
            return t == Tri.TRUE ? Tri.FALSE : t == Tri.FALSE ? Tri.TRUE : Tri.UNKNOWN;
        }
        boolean all = c instanceof Condition.All;
        java.util.List<Condition> of = all ? ((Condition.All) c).of() : ((Condition.Any) c).of();
        Tri out = all ? Tri.TRUE : Tri.FALSE;
        for (Condition k : of) {
            Tri t = eval(k, leaf);
            if (all ? t == Tri.FALSE : t == Tri.TRUE) return t;
            if (t == Tri.UNKNOWN) out = Tri.UNKNOWN;
        }
        return out;
    }
}
