package hledjolf.spellcrafter.api;

/** Told about every cast ({@link SpellCrafterApi#addCastListener}). */
@FunctionalInterface
public interface CastListener {
    /** A cast's outcome is known. On the caster's world thread; keep it quick. */
    void onCast(CastEvent event);
}
