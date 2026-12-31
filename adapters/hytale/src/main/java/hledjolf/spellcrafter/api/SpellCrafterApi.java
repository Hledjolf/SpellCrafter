package hledjolf.spellcrafter.api;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * SpellCrafter's API for other mods, {@code hledjolf.spellcrafter.api} 1.0: tells a listener about every cast.
 *
 * <p>Find it through SpellCrafter's plugin ({@code Hledjolf:SpellCrafter}): this class is in its jar, and its methods
 * are static. Gate on {@link #apiVersion()} (any {@code 1.x}) and on {@link #capabilities()} holding
 * {@code "cast-events"}, which it does from SpellCrafter's {@code setup()}. To compile against it, use
 * {@code SpellCrafter-api-<version>.jar}, compile-only; at run time the classes come from SpellCrafter's own jar.
 *
 * <p>A listener is called once per cast, on the caster's world thread, when the outcome is known (see
 * {@link CastEvent}). Listeners run in the order added. One that throws is logged and kept, and never stops the cast.
 */
public final class SpellCrafterApi {
    /** This API's version. A minor version only adds. */
    public static final String API_VERSION = "1.0";
    /** The capability of cast events: {@link #addCastListener}. */
    public static final String CAST_EVENTS = "cast-events";

    static final List<CastListener> LISTENERS = new CopyOnWriteArrayList<>();
    static volatile boolean published;

    private SpellCrafterApi() {
    }

    /** {@code "1.0"}. */
    public static String apiVersion() {
        return API_VERSION;
    }

    /** What this server's SpellCrafter offers: {@code "cast-events"} once it's set up; empty before. */
    public static Set<String> capabilities() {
        return published ? Set.of(CAST_EVENTS) : Set.of();
    }

    /** Adds a listener for every cast. True if added; false for null, or one already added. */
    public static boolean addCastListener(CastListener listener) {
        if (listener == null || LISTENERS.contains(listener)) return false;
        LISTENERS.add(listener);
        return true;
    }

    /** Removes a listener. True if it was there. */
    public static boolean removeCastListener(CastListener listener) {
        return listener != null && LISTENERS.remove(listener);
    }
}
