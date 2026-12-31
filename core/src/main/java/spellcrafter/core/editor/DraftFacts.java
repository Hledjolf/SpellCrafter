package spellcrafter.core.editor;

import java.util.List;

import spellcrafter.core.json.Json;

/**
 * What can be asked about an editor draft (design/showcase-quests.md section 3, the condition
 * {@code spellcrafter.draft}): a snapshot, so it can be read while the draft changes.
 *
 * @param template the short name of the template it started from ({@code bolt}), or null
 * @param effects  how many payloads it has (the window's tabs)
 * @param burst    whether its delivery bursts
 * @param riders   its riders, the spell's and its payloads' together
 * @param zone     the readout's zone ({@code start}, {@code 1}, {@code 2-3}, {@code 4}), or null while it isn't rated
 * @param vessels  the vessel kinds it makes
 * @param affects  what its burst catches ({@code others}, {@code allies}, ...), or null when it doesn't burst
 */
public record DraftFacts(String template, int effects, boolean burst, int riders, String zone, List<String> vessels,
        String affects) {

    public DraftFacts {
        vessels = List.copyOf(vessels);
    }

    public DraftFacts(String template, int effects, boolean burst, int riders, String zone, List<String> vessels) {
        this(template, effects, burst, riders, zone, vessels, null);
    }

    /** What a spell's burst catches, or null when it has none. */
    public static String affectsOf(Json.Obj spell) {
        return spell.get("delivery") instanceof Json.Obj del && del.get("burst") instanceof Json.Obj b
                && b.get("affects") instanceof Json.Str s ? s.value() : null;
    }

    /** The facts of a draft, or null when there's none. */
    public static DraftFacts of(Editor.Draft d, Readout r) {
        if (d == null) return null;
        String t = d.template();
        if (t != null) t = t.substring(t.lastIndexOf('.') + 1);
        List<Json> payloads = Editor.arr(d.spell(), "payloads");
        int riders = Editor.arr(d.spell(), "riders").size();
        for (Json p : payloads) if (p instanceof Json.Obj o) riders += Editor.arr(o, "riders").size();
        boolean burst = d.spell().get("delivery") instanceof Json.Obj del && del.get("burst") != null;
        String zone = r != null && r.rated() && r.placement() != null ? r.placement().zone() : null;
        return new DraftFacts(t, payloads.size(), burst, riders, zone, d.vessels(), affectsOf(d.spell()));
    }

    /** Whether every field given holds; null means not asked. */
    public boolean meets(String wantTemplate, Long effectsAtLeast, Boolean wantBurst, Long ridersAtLeast, String wantZone,
            String vessel) {
        return meets(wantTemplate, effectsAtLeast, wantBurst, ridersAtLeast, wantZone, vessel, null);
    }

    /** The same, with what the burst catches. */
    public boolean meets(String wantTemplate, Long effectsAtLeast, Boolean wantBurst, Long ridersAtLeast, String wantZone,
            String vessel, String wantAffects) {
        return (wantAffects == null || wantAffects.equals(affects))
                && (wantTemplate == null || wantTemplate.equals(template))
                && (effectsAtLeast == null || effects >= effectsAtLeast)
                && (wantBurst == null || wantBurst == burst)
                && (ridersAtLeast == null || riders >= ridersAtLeast)
                && (wantZone == null || wantZone.equals(zone))
                && (vessel == null || vessels.contains(vessel));
    }
}
