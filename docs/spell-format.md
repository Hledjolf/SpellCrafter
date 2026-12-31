# SpellCrafter spell format 1.0

This is how to write spells for SpellCrafter in your own mod. A spell pack is a JSON file your mod ships. SpellCrafter reads it at boot and on `/spell reload` (from SpellCrafter 1.0.1). Your mod doesn't need SpellCrafter to load: without it, the pack is simply ignored.

**Contents:**
1. A first spell
2. Files and ids
3. The spell
4. Payloads: what a spell does
5. Delivery, targets and bursts
6. Chance and pick groups
7. Requirements and riders
8. Components
9. Groups and circumstances
10. Vessels: scrolls, potions and wands
11. Numbers, caps and what happens at load
12. Packaging
13. Making your own assets

The schema is `spell-format.schema.json`, next to this file. The examples are in `examples/`.

## 1. A first spell

The smallest useful pack: one bolt that deals 25 fire damage, using SpellCrafter's own Flame Bolt effect.

```json
{
  "format": "spellcrafter.spells", "format_version": "1.0",
  "mod": { "id": "YourName:YourMod" },
  "spells": [
    {
      "id": "YourName:YourMod/ember_dart",
      "name": "Ember Dart",
      "origin": { "kind": "native" },
      "categories": ["spellcrafter:fire"],
      "delivery": { "kind": "projectile", "params": { "range": 24, "speed": 30 } },
      "cast": { "time": 1.0, "cooldown": 2.0 },
      "payloads": [
        { "id": "hit", "provider": "BuffEffects", "op": "apply",
          "effect": "Hledjolf:SpellCrafter/flame_bolt", "params": { "strength": 1.0 } }
      ],
      "cost": { "mana": 12 },
      "provenance": { "author": "YourName", "created": "2026-12-01" }
    }
  ]
}
```

A spell does nothing until something casts it. In 1.0 that's a **vessel**: a scroll, potion or wand (section 10).

## 2. Files and ids

**Every document starts with its format line:** `"format": "<format id>", "format_version": "MAJOR.MINOR"`. A reader refuses a major version it doesn't know, and accepts a newer minor (ignoring fields it doesn't know only where this document says so).

| Format id | What it holds |
| --- | --- |
| `spellcrafter.spells` | A pack: `mod`, then `spells`, `groups` and `circumstances` (each optional) |
| `spellcrafter.spell` | One spell (section 3). Inside a pack its own `format` line is optional |
| `spellcrafter.group` | A named set of spells (section 9) |
| `spellcrafter.circumstance` | A rider that lives outside any one spell (section 9) |
| `spellcrafter.vessels` | Scrolls, potions and wands (section 10) |

**The pack's `mod`:** `id` is required; `name` and `version` are optional. Every id in the pack must start with `mod.id`. If one doesn't, the load fails with `mod_mismatch`. `mod.id` must be the id of the mod whose files hold the pack (on Hytale, `Group:Name` from your manifest), or SpellCrafter refuses the file. Beside `mod`, a file may have a `game` and a `note` (both text).

**Ids:**
- **A qualified id** is `<mod id>/<local id>`: `YourName:YourMod/ember_dart`. The mod id runs up to the last `/`.
- **A local id** (a payload's, rider's, gate's or component's) is lower-case letters, digits, `_`, `.` and `-`. It's unique within its spell.
- **Use the full form for anyone else's content:** `Hledjolf:SpellCrafter/flame_bolt`. Your own content may use the short form where a field says so.
- **Game ids** are written `<game>:<the game's own id>`: `hytale:Ingredient_Bar_Copper`, `hytale:Burn`. SpellCrafter strips the prefix before asking the game.
- **Spells made in the in-game editor** go in the `default` mod (`default/<name>`), saved in SpellCrafter's data folder as `default.spells.json` and `default.vessels.json`. To ship one, copy it into your own pack and change its id (and its vessels' ids and `spell`) to your mod's.

Keys are case-sensitive. An unknown top-level key in a spell is a load error; keys inside a payload belong to its provider and pass through untouched.

## 3. The spell

| Field | Type | Required | Default | Meaning |
| --- | --- | --- | --- | --- |
| `id` | qualified id | yes | | |
| `name` | text | yes | | Shown in game |
| `origin` | `{ "kind": "native" }` or `{ "kind": "derived", "from": "<id>" }` | yes | | Made with SpellCrafter, or wrapping a spell from a game or another mod. Record only: it limits nothing |
| `categories` | list of category ids | no | `[]` | What the spell is: element, school, kind. Circumstances aim at these (section 9) |
| `groups` | list of group ids | no | `[]` | Groups this spell puts itself in (section 9) |
| `delivery` | object | yes | | How it reaches its target (section 5) |
| `cast` | `{ "time": seconds, "cooldown": seconds }` | yes | | The cooldown runs from the start of the cast, per caster |
| `payloads` | list, at least one | yes | | What it does (section 4) |
| `picks` | list | no | `[]` | Pick groups (section 6) |
| `requires` | list of gates | no | `[]` | Conditions for the spell to work at all (section 7) |
| `riders` | list | no | `[]` | Conditions that change it (section 7) |
| `components` | list | no | `[]` | Materials needed to cast (section 8) |
| `caps` | object | no | | Your own caps. They can only tighten the server's (section 11) |
| `cost` | `{ "mana": whole number }` | **yes in 1.0** | | Mana a wand spends per cast. In a later version of the format, it's worked out at load from the spell's power, and an authored cost is ignored |
| `bindings` | `{ "<game>": { ... } }` | no | | Game-specific looks and sounds. Each game reads only its own entry |
| `provenance` | `{ "author", "created", "made_from" }` | yes (`author` at least) | | Who made it, when, from what. The editor fills it in |

**Spell categories** are an open list, not a fixed one. SpellCrafter's own are `spellcrafter:fire`, `frost`, `lightning`, `poison`, `shadow`, `holy`, `healing`, `abjuration`, `alteration`, `evocation`, `control` and `utility`. A mod can add its own as `<mod>:<name>`, through CommandDeck's registry format (`hledjolf.conditions.registry`, registry `spell_category`), and say which of ours they belong to (`"in": ["spellcrafter:fire"]`).

## 4. Payloads: what a spell does

**In 1.0 every payload is a BuffEffects effect:**
- its own effects;
- other mods' effects, from their BuffEffects sidecars;
- SpellCrafter's effects (`Hledjolf:SpellCrafter/...`);
- the game's own effects by id (`hytale:Burn`, `hytale:Stun`).

How to write an effect is BuffEffects' effects format: see its published `effects-format.md`. A spell that needs a stronger or longer version of an effect ships its own tuned effect in its mod's BuffEffects sidecar.

| Field | Type | Required | Default | Meaning |
| --- | --- | --- | --- | --- |
| `id` | local id | yes | | Unique in the spell |
| `provider` | `"BuffEffects"` | yes | | The mod that carries it out |
| `op` | `"apply"` | yes | | |
| `effect` | effect id | yes | | |
| `params` | `{ "strength": number, "duration": seconds }` | no | the effect's own | `strength` scales every amount in the effect. Both must lie within the effect's `caller_may_set` bounds; riders are clamped to them |
| `tags` | list of local names | no | `[]` | Lets a rider aim at some payloads only (`only_tags`) |
| `target` | `target`, `caster`, `area` | no | `target` (`caster` for `self` delivery) | Who gets it (section 5) |
| `chance` | whole percent, 1–100 | no | 100 | Section 6 |
| `pick`, `weight` | pick group id; whole number ≥ 1 | no | none; 1 | Section 6 |

**Direct damage** is an instant effect with one `hit` part (`"duration": { "seconds": 0 }`). Its `strength` scales the hit. `Hledjolf:SpellCrafter/flame_bolt` is 25 fire, `shadow_hit` is 25 shadow and `holy_hit` is 25 holy.

**If BuffEffects refuses a payload** (an unknown effect, a cap, the target immune or already affected), the rest of the spell goes ahead. If it was the only payload, nothing is spent: the wand's mana is refunded and the scroll kept.

**Every application is credited** to the caster, with the spell's id (or the wand's) as its source. So other mods can ask "who did this, with what": kill credit, `buffeffects.has_effect` and quest objectives all work from that.

## 5. Delivery, targets and bursts

| `delivery.kind` | Reaches | `params` |
| --- | --- | --- |
| `self` | The caster | none |
| `touch` | The creature in front of the caster | `range` (blocks, default 3) |
| `projectile` | Whatever the bolt hits | `range` (blocks), `speed` (blocks a second) |

`aura` and `placed` are reserved for later releases; a 1.0 reader refuses them.

**Any delivery can burst:**

```json
"delivery": { "kind": "projectile", "params": { "range": 24, "speed": 25, "burst.radius": 2 },
              "burst": { "affects": "others" } }
```

- **Where it bursts:** a projectile bursts where it lands, on a creature or a block. A bolt that runs out of range doesn't burst. `touch` bursts at the target, and `self` around the caster.
- **`burst.radius`** is in blocks. It's a delivery param, so riders can grow it.
- **`affects`:**
  - `others` (the default): everyone in range but the caster;
  - `all`: the caster too;
  - `enemies`: only creatures hostile to the caster, and players only where the server allows PvP. Creatures that can't be harmed (merchants and quest-givers a mod protects) are never enemies;
  - `allies` (format 1.1): the caster and every ally of the caster in range. For group buffs and heals;
  - `other_allies` (format 1.1): the caster's allies in range, without the caster.
- **Who counts as an ally or an enemy** is answered by CommandDeck's shared `allied` and `hostile` conditions, so every mod agrees. For now every player is an ally of every other player; a creature is a player's ally only if it can't be harmed (a protected quest-giver, say); creatures are enemies by their own attitude. Mods for factions, followers and pets can refine all of that. In a PvP world another player is both an ally and a possible enemy: the spell's `affects` says which it wants. If the answer isn't available, the creature is left out, so an `allies` burst never buffs a monster by mistake.
- **`only`** (format 1.1, optional): a condition checked for each creature the burst would catch. Inside it, `{self}` is that creature, so a condition with no `subject` tests the creature, and `{caster}` is the caster. Only those for whom it's true are kept. BuffEffects' aura filters read the same way. This heals only allies below half health:

  ```json
  "burst": { "affects": "allies",
             "only": { "type": "health", "unit": "percent", "op": "lt", "value": 50 } }
  ```

- **A file using `allies`, `other_allies` or `only`** says `"format_version": "1.1"`. These need SpellCrafter 1.0.4 or later.
- **Who gets each payload:**
  - `target`: only the creature the bolt hit (nobody, if it hit a block);
  - `area`: everyone the burst catches;
  - `caster`: the caster.
- **The server caps every burst:** at most 16 creatures and an 8-block radius by default, nearest first (after `affects` and `only`).

## 6. Chance and pick groups

- **`chance`:** each affected creature rolls separately. A payload with `"chance": 30` lands on about 3 in 10 of them.
- **Pick groups** give each creature one effect out of several, like Prismatic Spray's rays. Declare the group on the spell:

  ```json
  "picks": [ { "id": "ray", "rolls": 1 } ]
  ```

  Each payload with `"pick": "ray"` is one option, with its `weight`.
- **A `reroll` option:** `{ "id": "two_rays", "pick": "ray", "weight": 1, "reroll": 2 }` means "roll twice more, ignoring this option".
- **Order, for each creature:**
  1. every payload with a chance below 100, in the order written;
  2. then each pick group, in the order of `picks`.
- **Riders apply before the rolls.** They change the numbers of what wins, never which one wins.
- **The rolls are reproducible.** The generator is xorshift32 (shifts 13, 17, 5), one seed per cast, one stream per creature. `/spell debug on` shows the seed and the rolls.

## 7. Requirements and riders

**Conditions are CommandDeck's shared format** (`commanddeck.conditions` 1.0; see CommandDeck's published `conditions.md`). A condition is `{ "type": ..., fields }`; `all`, `any` and `not` combine them. Every condition answers TRUE, FALSE or UNKNOWN. In a spell:
- `subject` defaults to the caster (`{self}`);
- `{spell_target}` is whoever the spell reaches.

Types other mods register use their namespace (`buffeffects.has_effect`). A type with no dot that CommandDeck doesn't know is a load error.

Types spells use most:

| Type | Fields | Example |
| --- | --- | --- |
| `weather` | `category`: weather categories | `{ "type": "weather", "category": ["core:storm"] }` |
| `time_of_day` | `from`, `to`: hours, 0–24 | dawn is `5` to `8` |
| `is_night` | | |
| `wielding`, `wearing` | `item` (game id) or `tag` | |
| `in_fluid`, `near_fluid` | `fluid`, `radius` | |
| `health` | `unit` (`points`, `percent`), `op`, `value` | "below half health", on every game |
| `stat` | `stat` (the game's id for it, such as `hytale:Mana`), `unit` (`points`, `percent`), `op`, `value` | "only at full mana" |
| `buffeffects.has_effect` | `effect`, `subject` | "while the caster is Overcharged" |

**Weather categories** are an open list: `core:clear`, `core:precipitation`, `core:rain`, `core:snow`, `core:storm`, `core:fog`, plus whatever games and mods add. A Hytale storm counts as precipitation, rain and storm at once.

**Requirements** (`requires`) decide whether the spell works at all:

```json
"requires": [ { "id": "needs_rain", "when": { "type": "weather", "category": ["core:precipitation"] } } ]
```

| The condition answers | What happens |
| --- | --- |
| TRUE | The spell works |
| FALSE | The cast fizzles. Nothing is spent |
| UNKNOWN (for example, the mod that answers it isn't installed) | The spell is unavailable, shown with the reason |

Server operators can ignore a requirement: one, a whole condition type, or every UNKNOWN one.

**Riders** change the spell while their condition holds:

```json
"riders": [ { "id": "storm", "when": { "type": "weather", "category": ["core:storm"] },
              "bonus_pct": { "strength": 50 } } ]
```

| Field | Meaning |
| --- | --- |
| `id`, `when` | Active only while `when` is TRUE. UNKNOWN leaves it off |
| `plus` | Flat amounts added to named params: `{ "strength": 0.2, "delivery.burst.radius": 1 }` |
| `bonus_pct` | Percent bonuses. All of a cast's bonuses are summed, then applied once |
| `more_pct` | Percent multipliers, each applied in turn |
| `add` | Extra payloads, written like the spell's own. Other riders don't scale them |
| `only_tags` | `plus`, `bonus_pct` and `more_pct` touch only payloads with one of these tags |
| `recheck`, `recheck_every` | `cast` (the default: checked once) or `tick` (rechecked every `recheck_every` seconds while the spell's effects last) |

**Riders combine in the game's own order.** On Hytale that's flat additions first, then percentages, with `more_pct` counted as percentages too, because that's how Hytale combines its own modifiers. A rider can't change the cost, the delivery kind or another rider.

## 8. Components

```json
"components": [ { "id": "copper", "item": "hytale:Ingredient_Bar_Copper", "count": 1, "consumed": true } ]
```

| Field | Meaning |
| --- | --- |
| `id` | Unique in the spell |
| `item` or `tag` | A game item id, or an item tag ("any gem") |
| `count` | How many the caster must carry |
| `consumed` | `true`: used up by a successful cast. `false`: a focus, carried but kept |

A missing component makes the cast fizzle, and says which component. Operators can switch components off, D&D-style.

## 9. Groups and circumstances

**A group** is a named set of spells, for kits, traditions and quest lines:

```json
{ "id": "YourName:YourMod/stormcaller_kit", "name": "Stormcaller's Kit",
  "members": ["YourName:YourMod/ember_dart"],
  "include": { "categories": ["spellcrafter:lightning"] },
  "exclude": [] }
```

A spell is in a group if:
- the group lists it;
- the spell lists the group;
- or it matches `include` and `exclude` doesn't name it.

Groups can include groups, but not in a loop.

**A circumstance** is a rider that reaches many spells at once:

```json
{ "id": "YourName:YourMod/storm_touched", "name": "Storm-Touched",
  "applies_to": { "categories": ["spellcrafter:lightning"] },
  "when": { "type": "weather", "category": ["core:storm"] },
  "bonus_pct": { "strength": 20 },
  "provenance": { "author": "YourName", "created": "2026-12-01" } }
```

`applies_to` takes `ids`, `categories` and `groups`; a circumstance may also have `exclude` and `requires`. Its `when` is optional.

**In 1.0, circumstances in a pack are always in force** (their `when` does the gating). Circumstances carried by items, effects or places come later.

## 10. Vessels: scrolls, potions and wands

A player casts a spell from a vessel:

| Kind | Use | Mana | Used up |
| --- | --- | --- | --- |
| `scroll` | Casts the spell | none | On a successful cast; a fizzle keeps it |
| `potion` | Applies the spell to the drinker (`self` spells only) | none | When drunk |
| `wand` | Casts the spell | the spell's `cost.mana` | Never; the cooldown applies |

```json
{ "format": "spellcrafter.vessels", "format_version": "1.0",
  "mod": { "id": "YourName:YourMod" },
  "vessels": [
    { "id": "YourName:YourMod/scroll_ember_dart", "kind": "scroll",
      "spell": "YourName:YourMod/ember_dart",
      "recipe": { "bench": "Arcanebench", "category": "Arcane_Misc", "output": 3,
                  "inputs": [ { "item": "hytale:Ingredient_Fabric_Scrap_Linen", "count": 2 },
                              { "item": "hytale:Ingredient_Fire_Essence", "count": 1 } ] },
      "bindings": { "hytale": { "item": "YourMod_Scroll_EmberDart" } } }
  ] }
```

- **`bindings.hytale.item`** is the id of the item the vessel is. It's required on Hytale (a vessel without it is left out, with a log line). Pick an id of your own, such as `YourMod_Scroll_EmberDart`.
  - **SpellCrafter makes the item for you:** when no asset pack has an item with that id, SpellCrafter registers one at boot. It's SpellCrafter's scroll, potion or wand in the colour of the spell's school, with its recipe, its name ("Scroll of Ember Dart") and the casting interactions. You don't need an item file.
  - **Or ship your own:** an item with that id in your asset pack is used as it is, and SpellCrafter makes nothing. It must carry SpellCrafter's interactions to cast: copy the item file of a vessel of the same kind from SpellCrafter's jar (`Server/Item/Items/SpellCrafter/`), keeping its `Interactions`, and change the model, texture and icon.
- **One spell per vessel,** fixed by its recipe.
- **Recipe benches:** scrolls and wands at `Arcanebench` (`Arcane_Misc`), potions at `Alchemybench` (`Alchemy_Potions`).

## 11. Numbers, caps and what happens at load

**Numbers:**
- at most 3 decimal places (`12.3456` is a load error);
- between -100,000,000 and 100,000,000; percentages are whole numbers between -10,000 and 10,000;
- times in seconds, distances in blocks.

**At load,** SpellCrafter checks every file and logs one line per problem, naming the file, the place in it (a JSON pointer such as `/spells/0/cast/time`), a code and a message. **A spell with an error is skipped, and the rest of the file loads.** The whole file is refused only when it can't be read at all: unreadable JSON, a wrong or unknown-major `format` line, or a `mod.id` that isn't the mod shipping it. A vessel with an error is likewise left out, and so is a vessel whose spell was skipped. A group or circumstance that names a skipped spell works without it. Warnings are logged and load anyway. The codes:

| Code | What's wrong |
| --- | --- |
| `not_json` | The file isn't valid JSON |
| `unsupported_format` | `format` isn't the one expected here |
| `unsupported_version` | `format_version`'s major version isn't 1 |
| `unknown_key` | A key the format doesn't have, or a rider changing something that isn't `plus`, `bonus_pct` or `more_pct` |
| `invalid` | A missing required field, a wrong type, or a value the field doesn't take |
| `out_of_range` | A number outside its range (a chance of 0, a negative cost, a count below 1) |
| `too_many_decimals` | A number with more than 3 decimal places |
| `not_whole` | A whole number (a count, a percentage) with decimals |
| `bad_id` | An id that isn't the right shape (qualified, local or `<namespace>:<name>`) |
| `duplicate_id` | The same id twice where ids must be unique |
| `mod_mismatch` | An id that doesn't start with the file's `mod.id` |
| `unknown_type` | A condition type with no dot that CommandDeck's conditions don't define |
| `unknown_pick` | A payload naming a pick group that isn't in `picks` |
| `group_cycle` | Groups that include each other |
| `depth_exceeded` | Conditions nested deeper than the server's `condition_depth`, or groups deeper than its `group_depth` |
| `too_many_riders` | More requirements and riders than the server's `riders_per_cast` |
| `unsupported_stage` | A rider field this game can't combine (see section 7) |
| `reserved` | `same_as` in a category registry, which 1.0 can't use |
| `unknown_spell` | A vessel naming a spell that isn't loaded |
| `vessel_delivery` | A potion holding a spell that isn't `self` |
| `override_unknown` | A server override naming a spell or vessel the mod doesn't have |
| `override_only` | `{ "id", "disabled": true }` in a mod's own pack: it works only in a server override file |
| `recheck_every_unused` (warning) | `recheck_every` without `"recheck": "tick"` |

Two more lines come from the game's side: a spell **loaded twice** (the same id in two files: the first one stays), and a vessel with **no `bindings.hytale.item`**.

**What isn't checked at load:** a payload's `strength` and `duration` against the effect's `caller_may_set` bounds. BuffEffects checks those when the spell is cast. If it refuses the only payload, nothing is spent. The editor shows the bounds and refuses a value outside them as you type.

**Server caps** bound what riders can do, whoever wrote the spell. A spell's own `caps` can only tighten them:

| Cap | Default |
| --- | --- |
| Total percent bonus (`bonus_pct`) | 200 |
| Each `more_pct` multiplier; how many per param | 50; 2 |
| Payloads added by riders, per cast | 3 |
| Requirements and riders per cast, from every source | 16 |
| Circumstances in force at once | 8 |
| Creatures in a burst; burst radius | 16; 8 blocks |

**Power.** In 1.0 a spell's power is shown, not enforced: the editor and `/spell info` show its grade and zone, and BuffEffects' caps limit every effect. **In a later version of the format,** every spell, from any author, is checked against the power curve at load. One above the zone it's learned in stays off unless the server operator opts in, for that spell or for your whole mod. To stay inside the curve:
- **match a sword:** a damage spell cast as fast as it allows shouldn't out-damage the zone's own weapon over the same time;
- **pay the zone's mana:** about 8 reference casts fill a mana pool.

The editor's readout shows both as you build.

**Switching off someone else's spells:** a server operator can switch off every spell of a mod without editing that mod, with SpellCrafter's `DisabledPacks` setting (a list of mod ids). **Replacing or switching off one spell:** the operator puts a `spellcrafter.spells` file with that mod's `mod.id` at `overrides/<Group>_<Name>/spells.json` in SpellCrafter's data folder (`mods/Hledjolf_SpellCrafter/` on the server); vessels go beside it in `vessels.json`. An entry with the same id replaces the spell, and `{ "id": "...", "disabled": true }` switches it off. An id the mod doesn't have is refused (`override_unknown`): overrides replace or disable, never add. A replacement vessel without `bindings` keeps the original's item. An override of a mod that isn't installed waits until it is. The in-game editor writes these files for you when you save another mod's spell.

## 12. Packaging

- **Where the files go:** one spells file and one vessels file per mod, at most, in a `Spells` folder at the top of your mod, named after your manifest's `Group` and `Name`:

  ```
  manifest.json
  Spells/YourName_YourMod.spells.json
  Spells/YourName_YourMod.vessels.json
  ```

  SpellCrafter looks for exactly those two names (as BuffEffects looks for `Effects/<Group>_<Name>.effects.json` and Mod Settings Manager for `Settings/<Group>_<Name>.settings.json`). Other files in `Spells/` are ignored. Your BuffEffects effects go where BuffEffects says, in its format document.
- **A mod with no code** is a `.zip` with `"IncludesAssetPack": true` and no `Main` in its manifest. A `.jar` is loaded as Java code, and one with no `Main` stops the server.
- **Your manifest:** list SpellCrafter under `OptionalDependencies`, so your mod still loads without it. Spells, groups and circumstances lie dormant until SpellCrafter is installed. If your payloads use your own effects, list BuffEffects too:

  ```json
  "IncludesAssetPack": true,
  "OptionalDependencies": { "Hledjolf:SpellCrafter": "*", "Hledjolf:BuffEffects": "*" }
  ```
- **Test it:** `/spell reload` re-reads every pack and logs what changed; `/spell info <spell>` shows its stat block; `/spell cast <spell>` (operators) casts it without a vessel.
- **The examples:**
  - `examples/minimal.spells.json` is section 1's bolt;
  - `examples/fireball.spells.json` is a complete spell: a hit on the target, a burn on everyone in a 2-block burst, and a rider that strengthens the hit in a storm. Its scroll and wand are in `examples/fireball.vessels.json`.

## 13. Making your own assets

SpellCrafter reads your art from your own asset pack. It never needs to be in SpellCrafter's jar. These are the places it plugs in:
- **A vessel's look:** the item named in `bindings.hytale.item` (section 10). That's your model, texture and icon.
- **A spell's look and sound:** the effect's own look, in your BuffEffects sidecar (BuffEffects' format document), and a spell's `bindings.hytale`.

How to make the assets themselves is covered well elsewhere:
- [Hytale's Asset Editor (CurseForge guide)](https://blog.curseforge.com/hytale-asset-editor-guide/)
- [A guide to Hytale's JSON asset systems](https://ijaco25.github.io/guides/hytale_json_systems_review/)
- [Art assets (HytaleModding)](https://hytalemodding.dev/en/docs/established-information/server/content-categories/art-assets)
- [Useful tools and links (CurseForge)](https://support.curseforge.com/support/solutions/articles/9000273190-useful-tools-links)
