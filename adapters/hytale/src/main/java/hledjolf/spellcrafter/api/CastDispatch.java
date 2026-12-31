package hledjolf.spellcrafter.api;

import java.util.function.Consumer;

/**
 * SpellCrafter's own side of the API: publishes it and tells the listeners. Not in the API jar: no other mod calls
 * this.
 */
public final class CastDispatch {
    private CastDispatch() {
    }

    /** From the plugin's {@code setup()}: {@link SpellCrafterApi#capabilities()} now holds {@code "cast-events"}. */
    public static void publish() {
        SpellCrafterApi.published = true;
    }

    /** At shutdown: no capabilities, and no listeners. */
    public static void withdraw() {
        SpellCrafterApi.published = false;
        SpellCrafterApi.LISTENERS.clear();
    }

    /** Whether anyone is listening (so a cast builds no event when nobody is). */
    public static boolean listening() {
        return !SpellCrafterApi.LISTENERS.isEmpty();
    }

    /** Tells every listener, in the order added. One that throws is logged and kept. Returns how many heard it. */
    public static int fire(CastEvent e, Consumer<String> log) {
        int n = 0;
        for (CastListener l : SpellCrafterApi.LISTENERS) {
            try {
                l.onCast(e);
                n++;
            } catch (RuntimeException | LinkageError x) {
                log.accept("a cast listener (" + l.getClass().getName() + ") threw on " + e.spell() + ": " + x);
            }
        }
        return n;
    }
}
