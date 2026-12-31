package spellcrafter.core.editor;

import java.util.ArrayList;
import java.util.List;

import spellcrafter.core.json.Json;
import spellcrafter.core.json.JsonWriter;
import spellcrafter.core.power.Fixed;
import spellcrafter.core.power.Gta;
import spellcrafter.core.power.Placement;

/**
 * The live readout (design/editor.md section 4), shown after every command. Numbers are {@link Fixed} billionths,
 * already rounded as {@link Placement} rounds them; null where there's nothing to show.
 *
 * @param rated     false when some payload couldn't be rated ({@code unrated} says why): then only the warnings show
 * @param best      the value per cast with every rider active, after caps (prices the per-cast grade); for movement
 *                  and resources, the value their placement rule gives
 * @param expected  world-controlled riders at their frequency (prices the mana)
 * @param placement grade, fight grade, what placed it, zone, cost and mana; null when unrated
 * @param optIn     the zone is above 4: "needs an operator's opt-in from 1.1"
 * @param pace      for a spell that deals damage, its sustained damage beside the zone's sword; null otherwise
 */
public record Readout(boolean rated, List<String> unrated, Long best, Long expected, Placement.Placed placement,
        boolean optIn, List<String> warnings, Pace pace) {

    public Readout {
        unrated = List.copyOf(unrated);
        warnings = List.copyOf(warnings);
    }

    public Readout(boolean rated, List<String> unrated, Long best, Long expected, Placement.Placed placement,
            boolean optIn, List<String> warnings) {
        this(rated, unrated, best, expected, placement, optIn, warnings, null);
    }

    /**
     * The pace rule (release-1.0.1.md 2: "spamming the spell should match DPS with spamming the sword-swing"). Damage a
     * second, cast as fast as it can be ({@code max(cast time, cooldown)}, the cooldown running from the cast's start),
     * against the sword of {@code zone}. Fixed billionths; {@code sustained} is null when nothing paces it (no cast time
     * and no cooldown). {@code paceMs} is the cooldown that matches the sword: {@code max(cast time, the cycle it needs)},
     * rounded up to a tenth of a second.
     */
    public record Pace(Long sustained, long sword, String zone, long paceMs, boolean over) {
    }

    public static final String OPT_IN = "needs an operator's opt-in from 1.1";

    /** The radius field's hint: why the grade grows faster than the radius (release-1.0.2.md 2b). */
    public static final String BURST_HINT = "empty: no burst. A larger burst catches more creatures, and the grade counts each one";

    /**
     * The burst in words (release-1.0.2.md 2b): the creatures it's expected to catch at this radius (thousandths of a
     * block), and at one block less while that's still a burst. The same count the grade uses.
     */
    public static String burstLine(long radiusMilli) {
        String line = "Burst: catches about " + creatures(radiusMilli) + " creatures at radius " + spellcrafter.core.num.Milli.format(radiusMilli);
        long smaller = radiusMilli - 1000;
        return smaller > 0 ? line + " (" + creatures(smaller) + " at radius " + spellcrafter.core.num.Milli.format(smaller) + ")" : line;
    }

    private static String creatures(long radiusMilli) {
        long tenths = spellcrafter.core.power.Fixed.round(Rater.areaTargets(Rater.fx(radiusMilli)), 1);
        return tenths / 10 + "." + tenths % 10;
    }

    /** The mana the method prices the spell at; null when unrated. */
    public Long mana() {
        return placement == null ? null : placement.mana();
    }

    /** As JSON, for adapters and tests: numbers as decimal text. */
    public Json toJson() {
        Placement.Placed p = placement;
        return JsonWriter.obj(
                "rated", new Json.Bool(rated),
                "unrated", strs(unrated),
                "value_best", num(best, 2),
                "value_expected", num(expected, 2),
                "grade", p == null ? new Json.Null() : p.grade() != null ? num(p.grade(), 2)
                        : new Json.Str(best == null ? "unbounded" : Placement.COSMETIC),
                "fight_grade", p == null || p.fightGrade() == null ? new Json.Null()
                        : p.fightGrade() == Gta.INF ? new Json.Str("unbounded") : num(p.fightGrade(), 2),
                "placed_by", p == null ? new Json.Null() : new Json.Str(p.placedBy()),
                "zone", p == null ? new Json.Null() : new Json.Str(p.zone()),
                "opt_in", new Json.Bool(optIn),
                "cost", p == null ? new Json.Null() : num(p.cost(), 3),
                "mana", p == null || p.mana() == null ? new Json.Null() : new Json.Num(Long.toString(p.mana())),
                "casts_in_fight", p == null || p.castsInFight() == null ? new Json.Null()
                        : new Json.Num(Long.toString(p.castsInFight())),
                "pace", pace == null ? new Json.Null() : JsonWriter.obj(
                        "sustained_dps", pace.sustained() == null ? new Json.Str("unbounded") : num(pace.sustained(), 1),
                        "sword_dps", num(pace.sword(), 1),
                        "zone", new Json.Str(pace.zone()),
                        "pace_cooldown", new Json.Num(spellcrafter.core.num.Milli.format(pace.paceMs())),
                        "over", new Json.Bool(pace.over())),
                "warnings", strs(warnings));
    }

    static Json strs(List<String> v) {
        List<Json> out = new ArrayList<>();
        for (String s : v) out.add(new Json.Str(s));
        return new Json.Arr(out);
    }

    /** A billionths value as decimal text, to {@code decimals} places, trailing zeros dropped. */
    static Json num(Long fixed, int decimals) {
        if (fixed == null) return new Json.Null();
        long units = Fixed.round(fixed, decimals);
        long a = Math.abs(units);
        long scale = 1;
        for (int i = 0; i < decimals; i++) scale *= 10;
        String s = Long.toString(a / scale);
        String f = Long.toString(a % scale);
        while (f.length() < decimals) f = "0" + f;
        while (f.endsWith("0")) f = f.substring(0, f.length() - 1);
        if (!f.isEmpty()) s += "." + f;
        return new Json.Num(units < 0 ? "-" + s : s);
    }
}
