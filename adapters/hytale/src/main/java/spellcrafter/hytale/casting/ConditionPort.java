package spellcrafter.hytale.casting;

import spellcrafter.core.eval.BurstFilter;
import spellcrafter.core.eval.Tri;

/**
 * Answers one condition leaf for a cast. Shaped like CommandDeck's condition library
 * ({@code hledjolf.conditions.api.Conditions.evaluate(conditionJson, Context(actor, target, ...))}), which answers
 * it in 1.0. Until that library ships, {@link FakeConditions} stands in.
 */
public interface ConditionPort {
    /** The answer and, for an UNKNOWN, why. */
    record Answer(Tri value, String reason) {
    }

    /**
     * @param leafJson the leaf's canonical JSON (the core's {@code Condition.Leaf.key()})
     * @param actor    the caster's id
     * @param target   the target's id, or null before there is one
     */
    Answer answer(String leafJson, String actor, String target);

    /**
     * The same, with who each placeholder names given: a burst's {@code only}, where {@code {self}} is the candidate
     * ({@link BurstFilter#onlySubjects}).
     */
    Answer answer(String leafJson, BurstFilter.Subjects who);

    /** Whether an item ({@code hytale:<id>}) is in an item tag or registry entry; false when nothing can say. */
    default boolean itemIs(String item, String tag) {
        return false;
    }

    /** A short name for logs: which library answers. */
    String name();

    /**
     * Whether it answers the shared {@code allied}, {@code hostile} and {@code noncombatant} types (CommandDeck's
     * conditions API 1.3 and later). Without them a burst asks nothing, and every answer is UNKNOWN.
     */
    default boolean knowsRelations() {
        return false;
    }
}
