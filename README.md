# SpellCrafter

**Spells you can read, craft and build, for Hytale.**

SpellCrafter adds magic as data: every spell is a short, readable definition, rated on the same power curve as Hytale's own gear. Craft scrolls, potions and wands at the Arcanebench and the Alchemy bench, cast them with a cast time and a cooldown, and watch the weather and the time of day change what they do.

## What's in it

- **34 spells**, from a Lesser Flame Bolt for your first night to a Prismatic Spray for zone 4: bolts, heals, wards, battle fury, stuns, snares, curses, a Vampiric Touch, a Magelight for dark caves, and a Ghost Form that turns you see-through and lets you slip past mobs.
- **New damage types:** shadow and holy, in Shadow Bolt and Smite, each with its own damage colour.
- **Scrolls, potions and wands:** 60 in all. Scrolls and potions are used up; wands draw on your mana. Every recipe is tiered to the zone its spell belongs in.
- **Spells that react to the world.** Shock is stronger in a storm; healing is stronger at dawn.
- **Area spells that tell friends from foes.** A burst can catch your allies and you, or only your enemies: a blessing for everyone on your side, a hex for the monsters around them.
- **Several effects in one spell.** A Fireball strikes its target and sets everyone around it burning. Prismatic Spray hits each creature in its burst with a ray at random.
- **A spell editor window** for server operators and modders (`/spell editor`). Start from a template, and watch a live stat block, the grade, the zone and the mana as you build. Roll a spell for ten creatures to see its chances, aim it at a zone, and save it to your own spell pack. A saved spell gets its own scroll and wand, with recipes at the Arcanebench. Delete your own spells, or remove an override, from the same window.
- **Balanced against Hytale's own progression,** with caps the server owner sets, and a power check for every spell from any author.
- **Server overrides.** Change one of SpellCrafter's own spells in the editor, and your version replaces it on your server, cast time and all.
- **Works with its neighbours.** With Generous Operator, five kits of scrolls and potions. With Quest Generator 1.0.1 or later, three short quests (showcase quests, off by default): one has you cast your first spell, Build a Spell takes an operator through the spell editor, from a template to a cast, and Friend or Foe makes area spells for allies and against enemies.
- **Settings through Mod Settings Manager:** caps, frequencies, PvP behaviour, and overrides for requirements and material components.
- **Commands:** `/spell list`, `info`, `give`, `cast`, `cooldowns`, `debug`, `reload` and `editor`, each in CommandDeck's browser with help.

## Requirements

- **BuffEffects 1.1.1** or later, which carries out the spells' effects.
- **CommandDeck 1.4.6** or later.
- **Mod Settings Manager 1.1.1** or later.

Server-side: players need no client mod beyond what Hytale downloads from the server.

## Install

Put `SpellCrafter-1.0.4.jar` in your mods folder (singleplayer: `%APPDATA%\Hytale\UserData\Mods`), beside BuffEffects, CommandDeck and Mod Settings Manager, and turn it on in the world's mod list. Play in Adventure mode to use mana: Creative refills it.

## For modders

Any mod can ship its own spells: a spell pack is a JSON file in your mod, with no code needed, and its effects come from BuffEffects sidecars. The format, a JSON Schema and examples are in the source repository's docs/ folder. A cast API tells other mods who cast what, and whom it reached. Your own scrolls, wands and spell effects can carry art you make yourself: the format document's "Making your own assets" section shows where it plugs in, with links to tutorials.

## Known limits

- A creature hit from long range, by a spell or an arrow alike, may lose track of you: that's the game's own behaviour.
- A bolt whose caster dies or logs out mid-flight does nothing.
- After a server restart, a deleted spell's scrolls and wands are no longer registered items.
- Ghost Form ends when you swing a weapon only with BuffEffects 1.0.2 or later.

## Notes

- Art is recoloured from Hytale's own.
- Part of the Hledjolf utility family: CommandDeck, BuffEffects, Mod Settings Manager, Generous Operator, Calendar & Seasons, WorldBackup.
- MIT licensed. Copyright (c) 2026 Hledjolf.

## Writing your own spells

Any mod can ship spells for SpellCrafter: a spell pack is a JSON file in your mod, with no code needed. The format is
published on purpose:

- [docs/spell-format.md](docs/spell-format.md): every field, the ids, what happens at load, and how to package it;
- [docs/spell-format.schema.json](docs/spell-format.schema.json): the JSON Schema;
- [docs/examples/](docs/examples/): a minimal bolt, and a complete Fireball with its scroll and wand.

## Download

The complete mod is on CurseForge: https://www.curseforge.com/hytale/mods/spell-crafter

## Building from source

See [BUILD.md](BUILD.md). The vessels' recoloured textures and icons are made from Hytale's own art, so they aren't in
this repository: see `adapters/hytale/src/main/resources/Common/Items/SpellCrafter/WITHHELD.md` and
`Common/Icons/ItemsGenerated/WITHHELD.md`. The released jar on CurseForge has them.
