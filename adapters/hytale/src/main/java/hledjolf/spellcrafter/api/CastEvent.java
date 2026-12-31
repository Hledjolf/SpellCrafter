package hledjolf.spellcrafter.api;

import java.util.List;

import org.joml.Vector3d;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

/**
 * One cast, as {@link CastListener}s hear of it.
 *
 * <p><b>When:</b> once per cast, when its outcome is known: a fizzle when the spell is started or completed; a
 * {@code self} or {@code touch} spell after its payloads go out; a bolt where it lands, or with {@code affected} empty
 * when it lands on nothing or runs out of range. A cast whose payloads BuffEffects refused (the mana is refunded) is
 * still {@code "cast"}, with {@code affected} empty.
 *
 * @param caster     the player who cast (1.0: players only)
 * @param spell      the spell's qualified id, such as {@code Hledjolf:SpellCrafter/flame_bolt_lesser}
 * @param categories the spell's categories, as written
 * @param groups     every group the spell is in, resolved
 * @param vessel     {@code "scroll"}, {@code "potion"} or {@code "wand"}
 * @param result     {@code "cast"} or {@code "fizzled"}
 * @param affected   everyone a payload was applied to and BuffEffects accepted; may be empty
 * @param world      the name of the caster's world
 * @param at         where the caster stood when the cast completed
 */
public record CastEvent(PlayerRef caster, String spell, List<String> categories, List<String> groups, String vessel,
        String result, List<Ref<EntityStore>> affected, String world, Vector3d at) {
    public CastEvent {
        categories = List.copyOf(categories);
        groups = List.copyOf(groups);
        affected = List.copyOf(affected);
    }
}
