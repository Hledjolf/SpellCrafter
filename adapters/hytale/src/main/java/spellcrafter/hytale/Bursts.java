package spellcrafter.hytale;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.joml.Vector3d;

import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.ResourceType;
import com.hypixel.hytale.component.spatial.SpatialResource;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.EntityModule;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import spellcrafter.core.eval.BurstFilter;
import spellcrafter.core.eval.CastResult;
import spellcrafter.core.eval.Resolve;
import spellcrafter.core.eval.Tri;
import spellcrafter.hytale.casting.ConditionPort;
import spellcrafter.hytale.casting.Settings;

/**
 * Who a burst catches on Hytale (spell-format 7b; probes B1-B3): the {@code ordered} query around the centre on the
 * game's two spatial indexes, its creatures and its players (the entity index leaves players out), living only, kept by the core's {@link BurstFilter} on CommandDeck's answers. The core
 * sorts, caps and rolls.
 */
final class Bursts {
    private Bursts() {
    }

    static List<Resolve.Caught> caught(ComponentAccessor<EntityStore> a, Ref<EntityStore> caster, Ref<EntityStore> struck,
            Vector3d centre, CastResult.CastPlan plan, Settings.PlayerHits players, Consumer<String> log) {
        return caught(a, caster, struck, centre, plan, players, log, new java.util.HashMap<>(), null);
    }

    /** As above; {@code refs} gets each caught entity's ref by its id, for the cast API's {@code affected}. */
    static List<Resolve.Caught> caught(ComponentAccessor<EntityStore> a, Ref<EntityStore> caster, Ref<EntityStore> struck,
            Vector3d centre, CastResult.CastPlan plan, Settings.PlayerHits players, Consumer<String> log,
            java.util.Map<String, Ref<EntityStore>> refs, ConditionPort conditions) {
        Long radiusMilli = plan.delivery().params().get("burst.radius");
        if (radiusMilli == null || radiusMilli <= 0) return List.of();
        double radius = radiusMilli / 1000.0;
        String affects = plan.burst();
        // The entity the projectile hit is in its own burst (spell-format 7b, T2: "A: hit and Burn"), at distance 0:
        // the burst centres on it. Measured from its feet, a big creature hit high up was outside a 2-block burst
        // (the author's playtest, 2026-11-07: a Prismatic Spray on a bear caught "0 of 1").
        List<Ref<EntityStore>> found = BurstFilter.inReach(
                near(a, EntityModule.get().getEntitySpatialResourceType(), centre, radius),
                near(a, EntityModule.get().getPlayerSpatialResourceType(), centre, radius),
                struck != null && struck.isValid() ? struck : null);
        World world = a.getExternalData().getWorld();
        // The server's setting may override the world's PvP flag (commands-settings.md section 3, Combat).
        boolean pvp = players == Settings.PlayerHits.ALWAYS
                || (players != Settings.PlayerHits.NEVER && world != null && world.getWorldConfig().isPvpEnabled());
        // Who's an ally or an enemy is CommandDeck's answer (conditions 1.4); without it, UNKNOWN leaves them out.
        String leaf = conditions != null && conditions.knowsRelations() ? BurstFilter.leaf(affects) : null;
        String casterId = HytaleCasting.uuid(a, caster);
        if (BurstFilter.asks(affects) != null && leaf == null) {
            log.accept("burst affects=" + affects + ": the condition library doesn't answer " + BurstFilter.asks(affects)
                    + " (CommandDeck 1.4.6 or later), so only the caster can be caught");
        }
        List<Resolve.Caught> out = new ArrayList<>();
        for (Ref<EntityStore> r : found) {
            if (r == null || !r.isValid()) continue;
            if (a.getComponent(r, EntityStatMap.getComponentType()) == null) continue; // not alive: items, bolts
            boolean isCaster = r.equals(caster);
            boolean player = a.getComponent(r, Player.getComponentType()) != null;
            // Other players only where PvP allows it, except for an allies burst: a ward on a friend isn't PvP.
            if (!BurstFilter.mayCatch(affects, isCaster, player, pvp)) continue;
            String id = HytaleCasting.uuid(a, r);
            TransformComponent t = a.getComponent(r, TransformComponent.getComponentType());
            if (id == null || t == null) continue;
            double d = r.equals(struck) ? 0 : t.getPosition().distance(centre);
            if (d > radius) continue;
            Tri relation = isCaster || leaf == null ? null : ask(conditions, leaf, casterId, id);
            Tri only = plan.burstOnly() == null ? null
                    : BurstFilter.eval(plan.burstOnly(), l -> askOnly(conditions, l.key(), casterId, id));
            if (!BurstFilter.keep(affects, isCaster, relation, only)) continue;
            out.add(new Resolve.Caught(id, Math.round(d * 1000)));
            refs.put(id, r);
        }
        log.accept("burst r=" + radius + " affects=" + affects + " pvp=" + pvp + ": " + out.size() + " of " + found.size());
        return out;
    }

    /** Everyone one of the game's spatial indexes holds within {@code radius} of {@code centre}, nearest first. */
    private static List<Ref<EntityStore>> near(ComponentAccessor<EntityStore> a,
            ResourceType<EntityStore, SpatialResource<Ref<EntityStore>, EntityStore>> index, Vector3d centre, double radius) {
        List<Ref<EntityStore>> out = new ArrayList<>();
        a.getResource(index).getSpatialStructure().ordered(centre, radius, out);
        return out;
    }

    /** A leaf of the burst's {@code only}, about the candidate. */
    private static Tri askOnly(ConditionPort conditions, String leafJson, String casterId, String candidateId) {
        if (conditions == null || casterId == null) return Tri.UNKNOWN;
        Tri t = conditions.answer(leafJson, BurstFilter.onlySubjects(casterId, candidateId)).value();
        return t == null ? Tri.UNKNOWN : t;
    }

    private static Tri ask(ConditionPort conditions, String leafJson, String casterId, String candidateId) {
        if (conditions == null || casterId == null) return Tri.UNKNOWN;
        Tri t = conditions.answer(leafJson, casterId, candidateId).value();
        return t == null ? Tri.UNKNOWN : t;
    }
}
