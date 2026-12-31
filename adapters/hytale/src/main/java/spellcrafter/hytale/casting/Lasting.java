package spellcrafter.hytale.casting;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

import spellcrafter.core.eval.CastInput;
import spellcrafter.core.eval.CastResult;
import spellcrafter.core.eval.CastResult.CastPlan;
import spellcrafter.core.eval.Evaluator;
import spellcrafter.core.eval.Facts;
import spellcrafter.core.eval.Recheck;
import spellcrafter.core.eval.Resolve;
import spellcrafter.core.model.Condition;
import spellcrafter.core.model.Model.ServerCaps;

/**
 * Rechecks (spell-format.md section 11), without the game. A cast whose plan has items marked {@code recheck: tick} is
 * kept here while any effect it applied still runs. Every {@code recheck.intervalMs()} those items' conditions are
 * asked again, the spell is evaluated with the fresh answers, and the difference is carried out:
 *
 * <ul>
 *   <li>a requirement that's no longer TRUE ends every effect the cast still has running;</li>
 *   <li>a rider that went off ends the effects it added, and one that came on applies them, to those the same cast
 *       and seed give them to;</li>
 *   <li>a changed strength or duration changes each running effect, keeping the time it has already run.</li>
 * </ul>
 *
 * <p>No lock is held while a condition is asked: one about a player in another world waits for that world's thread. A
 * cast is only rechecked on its own world's thread.
 *
 * <p>Kept in memory only: after a restart, an effect that's still running runs out its time without rechecks.
 */
public final class Lasting {
    /** How long an effect's bearer may be away (logged out, or in an unloaded chunk) before the cast is let go. */
    public static final long AWAY_MS = 600_000;

    /** One effect a cast applied: which payload it was, and its provider's id for it. */
    public record Held(String payload, PayloadPort.Apply as, String applicationId) {
    }

    /** A cast that went out: what it was evaluated from, who it reached, and the effects it left running. */
    public record Cast(Object world, String spell, String caster, String struck, List<Resolve.Caught> caught, long seed,
            String source, ServerCaps caps, CastInput asked, CastPlan plan, List<Held> held) {
    }

    private static final class Running {
        final Cast cast;
        volatile CastPlan plan;
        final List<Held> held;
        long nextMs;
        long seenMs;

        Running(Cast c, long now) {
            cast = c;
            plan = c.plan();
            held = new CopyOnWriteArrayList<>(c.held());
            nextMs = now + c.plan().recheck().intervalMs();
            seenMs = now;
        }
    }

    private final ConditionPort conditions;
    private final PayloadPort payloads;
    private final Function<PayloadPort.Apply, PayloadPort.Result> land;
    private final Consumer<String> log;
    private final List<Running> running = new CopyOnWriteArrayList<>();

    /** {@code land} applies one payload as a cast does, or returns null when it doesn't land on its target. */
    public Lasting(ConditionPort conditions, PayloadPort payloads, Function<PayloadPort.Apply, PayloadPort.Result> land,
            Consumer<String> log) {
        this.conditions = conditions;
        this.payloads = payloads;
        this.land = land;
        this.log = log;
    }

    /**
     * A cast's effects went out. An effect it refreshed belongs to it from now on, not to the earlier cast. Kept only
     * when something in the plan is rechecked and something is still running.
     */
    public void track(Cast c, long now) {
        Set<String> ids = new HashSet<>();
        for (Held h : c.held()) ids.add(h.applicationId());
        for (Running r : running) r.held.removeIf(h -> ids.contains(h.applicationId()));
        running.removeIf(r -> r.held.isEmpty());
        if (c.asked() == null || c.plan().recheck().intervalMs() <= 0 || c.held().isEmpty()) return;
        running.add(new Running(c, now));
        log.accept("rechecking " + c.spell() + " by " + c.caster() + " every " + c.plan().recheck().intervalMs() + " ms: "
                + c.plan().recheck().ids() + ", " + c.held().size() + " running");
    }

    /** How many casts are being rechecked. */
    public int size() {
        return running.size();
    }

    /** Forgets the casts of worlds that are gone. */
    public void keepWorlds(java.util.function.Predicate<Object> alive) {
        running.removeIf(r -> !alive.test(r.cast.world()));
    }

    /** Rechecks the casts of {@code world} that are due. On that world's thread. */
    public void tick(Object world, long now) {
        for (Running r : running) {
            if (r.cast.world() != world || now < r.nextMs) continue;
            r.nextMs = now + Math.max(1, r.plan.recheck().intervalMs());
            boolean away = false;
            for (Held h : r.held) {
                PayloadPort.Live l = payloads.live(h);
                if (l == PayloadPort.Live.GONE) r.held.remove(h);
                else if (l == PayloadPort.Live.AWAY) away = true;
            }
            if (!away) r.seenMs = now;
            if (r.held.isEmpty() || now - r.seenMs > AWAY_MS) {
                running.remove(r);
                continue;
            }
            recheck(r);
            if (r.held.isEmpty()) running.remove(r);
        }
    }

    private void recheck(Running r) {
        Cast c = r.cast;
        Facts.Builder b = new Facts.Builder();
        for (Condition.Leaf leaf : Evaluator.neededFacts(c.asked(), true)) {
            ConditionPort.Answer a = conditions.answer(leaf.key(), c.caster(), c.struck());
            b.put(leaf, a.value(), a.reason());
        }
        CastResult after = Evaluator.evaluate(c.asked().recheck(b.build()));
        Recheck.Diff d = Recheck.diff(r.plan, after);
        if (d.ended()) {
            log.accept("recheck " + c.spell() + " by " + c.caster() + ": a requirement no longer holds; "
                    + end(r, r.held.stream().map(Held::payload).toList()) + " ended");
            return;
        }
        if (d.removed().isEmpty() && d.added().isEmpty() && d.changed().isEmpty()) return;
        CastPlan next = (CastPlan) after;
        int ended = end(r, d.removed());
        int changed = 0;
        Set<String> touched = new HashSet<>();
        for (Recheck.ParamChange p : d.changed()) touched.add(p.payload());
        for (Held h : r.held) {
            if (!touched.contains(h.payload())) continue;
            CastResult.Planned now = planned(next, h.payload());
            Double strength = Casting.num(now.params().get("strength"));
            Double duration = Casting.num(now.params().get("duration"));
            double longer = duration == null || h.as().durationSeconds() == null ? 0 : duration - h.as().durationSeconds();
            PayloadPort.Apply as = h.as().with(strength, duration);
            PayloadPort.Result x = payloads.change(h, as, longer);
            if (x.applied()) {
                r.held.remove(h);
                r.held.add(new Held(h.payload(), as, x.applicationId() == null ? h.applicationId() : x.applicationId()));
                changed++;
            } else {
                log.accept("recheck " + c.spell() + ": " + h.as().effect() + " on " + h.as().target() + " keeps its numbers ("
                        + x.code() + ")");
            }
        }
        int added = 0;
        if (!d.added().isEmpty()) {
            Resolve.Resolution res = Resolve.resolve(next, c.caster(), c.struck(), c.caught(), c.seed(), c.caps());
            List<PayloadPort.Apply> as = Casting.applications(res, c.caster(), c.source());
            for (int i = 0; i < as.size(); i++) {
                String id = res.applications().get(i).payload().id();
                if (!d.added().contains(id)) continue;
                PayloadPort.Result x = land.apply(as.get(i));
                if (x == null || !x.applied()) continue;
                added++;
                if (x.applicationId() != null) r.held.add(new Held(id, as.get(i), x.applicationId()));
            }
        }
        r.plan = next;
        log.accept("recheck " + c.spell() + " by " + c.caster() + ": " + ended + " ended, " + added + " added, " + changed
                + " changed");
    }

    /** Ends the running effects of these payloads; returns how many. */
    private int end(Running r, List<String> payloadIds) {
        int n = 0;
        for (Held h : r.held) {
            if (!payloadIds.contains(h.payload())) continue;
            payloads.end(h);
            r.held.remove(h);
            n++;
        }
        return n;
    }

    private static CastResult.Planned planned(CastPlan p, String id) {
        for (CastResult.Planned x : p.payloads()) if (x.id().equals(id)) return x;
        throw new IllegalStateException(id); // the diff only names payloads of both plans
    }
}
