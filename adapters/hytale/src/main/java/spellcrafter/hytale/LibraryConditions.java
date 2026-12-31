package spellcrafter.hytale;

import java.util.Map;
import java.util.function.Consumer;

import hledjolf.conditions.api.Conditions;
import hledjolf.conditions.api.Context;
import hledjolf.conditions.api.Evaluation;

import spellcrafter.core.eval.BurstFilter;
import spellcrafter.core.eval.Tri;
import spellcrafter.hytale.casting.ConditionPort;

/**
 * The condition port on CommandDeck's condition library ({@code hledjolf.conditions.api} 1.0, CommandDeck 1.2.0).
 * The caster is the actor ({@code {self}}); the spell's target, once there is one, is {@code {spell_target}}
 * (CommandDeck's conditions.md); inside a burst's {@code only} the candidate is {@code {self}}. Evaluated on the caster's world thread, as the library asks: SpellCrafter only
 * evaluates inside the caster's interactions.
 *
 * <p>Only loaded when the library's classes are there; {@link #find} checks first, so without CommandDeck this class
 * is never touched.
 */
final class LibraryConditions implements ConditionPort {
    private final Conditions lib;

    private LibraryConditions(Conditions lib) {
        this.lib = lib;
    }

    /** The library, when CommandDeck is installed and started and speaks 1.x; else null, with the reason logged. */
    static ConditionPort find(Consumer<String> log) {
        try {
            Class.forName("hledjolf.conditions.api.Conditions", false, LibraryConditions.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            log.accept("CommandDeck's condition library isn't installed: every condition is UNKNOWN");
            return null;
        }
        return attach(log);
    }

    private static ConditionPort attach(Consumer<String> log) {
        Conditions c = Conditions.lookup();
        if (c == null) {
            log.accept("CommandDeck's condition library hasn't started: every condition is UNKNOWN");
            return null;
        }
        if (!c.apiVersion().startsWith("1.")) {
            log.accept("the condition library speaks " + c.apiVersion() + "; SpellCrafter knows 1.x: every condition is UNKNOWN");
            return null;
        }
        return new LibraryConditions(c);
    }

    @Override
    public Answer answer(String leafJson, String actor, String target) {
        return answer(leafJson, new BurstFilter.Subjects(actor, target,
                target == null ? Map.of() : Map.of("spell_target", target)));
    }

    @Override
    public Answer answer(String leafJson, BurstFilter.Subjects who) {
        Evaluation e = lib.evaluate(leafJson, new Context(who.self(), who.target(), who.placeholders(), null, 0));
        Tri t = switch (e.answer()) {
            case TRUE -> Tri.TRUE;
            case FALSE -> Tri.FALSE;
            default -> Tri.UNKNOWN;
        };
        return new Answer(t, t == Tri.UNKNOWN ? e.reason() : null);
    }

    @Override
    public boolean knowsRelations() {
        String[] v = lib.apiVersion().split("\\.");
        try {
            return Integer.parseInt(v[0]) > 1 || (Integer.parseInt(v[0]) == 1 && v.length > 1 && Integer.parseInt(v[1]) >= 3);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public boolean itemIs(String item, String tag) {
        return Boolean.TRUE.equals(lib.matches("item_tag", item, tag)); // since API 1.2, and our manifest needs 1.3
    }

    @Override
    public String name() {
        return "CommandDeck's condition library " + lib.apiVersion();
    }
}
