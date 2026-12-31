# Changelog

## 1.0.4 (2026-12-30), Hytale 0.8.1 to 0.8.3

- Area spells can tell friends from foes. A burst can catch your allies and you, only your allies, or only your enemies, as well as everyone else or everyone. For now, all players are allies. Other mods can name more through CommandDeck.
- In the spell editor, a new "Catches" choice sets this for any spell with a burst radius. A new Blessing starts on Allies and you, and its effect reaches them all. If an effect that harms would land on your allies, the editor and the server's log warn you.
- A burst can also check each creature it would catch: a heal that reaches only allies below half health, for example. This is set in a spell's file ("only"), not in the editor yet.
- Fixed: a burst never reached another player, even where PvP is on. Where PvP is on, or SpellCrafter's setting "Bursts and enemies spells may hit players" is always, Fireball and Prismatic Spray now catch other players in their burst. Where it's off, they still don't. A burst for allies reaches friends either way.
- Fixed: a server override that made one of SpellCrafter's spells slower to cast stopped its scroll and wand from casting at all, without a word. Now they take the spell's new cast time at once, and get their own back when the override is removed. The same goes for a spell of your own that you save again with another cast time. Another mod's items keep their own timing, and the editor says which.
- Fixed: a server running slowly could drop a cast. If a cast is lost anyway, its caster is told: "Your spell faded before it was cast."
- Fixed: the editor's number boxes took letters as numbers ("abc" became a number), and a half-typed "1e" was an error. Now anything that isn't a number is refused, and the box says so.
- Fixed: saving a new spell under a name already in use replaced the old spell without asking. Now the editor says so, and only a second Save replaces it.
- Harmful effects no longer land on creatures that can't be fought, such as essential townsfolk.
- "Enemies" now means whatever CommandDeck calls hostile to you, so every mod that asks gets the same answer.
- With Quest Generator 1.0.1 or later: Friend or Foe, a short quest for operators that makes a blessing for your side and a hex for theirs. It's one of Quest Generator's showcase quests, which are off by default.
- For modders: spell format 1.1 adds "allies", "other_allies" and "only" to a burst. Files in format 1.0 read exactly as before. The quest conditions spellcrafter.draft and spellcrafter.built take an optional "affects".
- Fixed, for modders: five things the spell format promised did nothing in a real cast. A condition about the target ("{spell_target}") is now answered when the bolt or touch reaches it. A pack's circumstances are now in force. Components marked consumed are used up. "recheck": "tick" now ends, adds or changes a spell's effects as its conditions change. A strength that conditions push past an effect's own limit is held to it, where the effect used to be refused. No spell SpellCrafter ships used them.
- Needs CommandDeck 1.4.6 or later.

## 1.0.3 (2026-12-13), Hytale 0.8.1

- For Hytale 0.8.1 (Update 8). This version doesn't load on 0.7.7, and 1.0.2 doesn't load on 0.8.1.
- Needs the 0.8.1 releases of its companions: BuffEffects 1.1.1, CommandDeck 1.4.3 and Mod Settings Manager 1.1.1, or later.
- The spell format document has a new section, "Making your own assets": where your own scrolls', wands' and effects' art plugs in, with links to tutorials.

## 1.0.2 (2026-12-06), Hytale 0.7.7

- With Quest Generator 1.0.1 or later: Build a Spell, a short quest for operators through the spell editor, from a template to a cast. It's one of Quest Generator's showcase quests, which are off by default.
- The spell editor can delete a spell you saved, and remove a server override so the mod's own spell is back: a button on the Spells tab (press it twice), or /spell delete and /spell unoverride. A deleted spell's scrolls and wands say so when used.
- The editor's title names the spell you're editing, and says when it has unsaved changes. The Spells tab shows it at the top, with Save and Discard, and opening another spell first asks whether to save it.
- A new spell starts with one of SpellCrafter's own effects: Flame Bolt, Weaken, Draining Touch or Fire Ward. The effect list puts the effects you can set first.
- The editor says how many creatures a burst is expected to catch at its radius, and at one less, so it's clear why a bigger burst raises the grade so fast.
- With Quest Generator 1.1 or later, Sample: Spellcraft can be offered to players, not only started by an operator.
- Shock, Mend, Fire Ward and Weaken have narrower strength and duration limits, so each stays within BuffEffects' power limit. Every spell SpellCrafter ships is inside them; a server's own spells above them still load, held to the new limits.

## 1.0.1 (2026-12-05), Hytale 0.7.7

- Bolts are paced to a sword: casting one again and again now does about the damage of swinging the zone's sword. The Flame Bolts and Shadow Bolt have cooldowns of 2.0 to 2.1 seconds (were 1.5), and Smite 2.0 (was 4.0). A cooldown now runs from the start of the cast.
- Magelight lights a radius of 8 blocks (was 4).
- Ghost Form ends when you cast a scroll or a wand, and with BuffEffects 1.0.2 or later, when you attack with a weapon. Its cooldown is 90 seconds (was 60).
- Magelight, Ghost Form, Fire Ward and Battle Fury show an icon while they last.
- The spell editor shows a damage spell's pace beside the zone's sword, and a Pace button sets the cooldown that matches. Opening or starting another spell no longer drops unsaved changes without a word, and your own spells are first in the list.
- Server overrides work: save your own version of SpellCrafter's spells in the editor and it replaces them on your server, names of scrolls and wands included. A file can also switch a spell off. In 1.0.0 the editor wrote these files, but nothing read them.
- Any mod can ship spells: SpellCrafter now reads other mods' spell packs, with no code needed. The format, a JSON Schema and two examples are in the source repository's docs/ folder.
- A mistake in one spell skips that spell only, with a line in the log, and the rest of its file loads.
- With Generous Operator: five kits of scrolls and potions, one for each stage of the game.
- With Quest Generator 1.0.1 or later: a short quest, Sample: Spellcraft, that hands you scrolls and has you cast your first spell. It's one of Quest Generator's showcase quests, which are off by default.
- For other mods: a cast API (hledjolf.spellcrafter.api 1.0) that says who cast what, and whom it reached. SpellCrafter-api-1.0.1.jar is there to compile against.
- Fixed: opening another window just after typing or clicking in the spell editor could disconnect you.
- Fixed: characters the game's font lacks, which showed as ? in game text, and Prismatic Spray's mana cost, which the editor's tabs disagreed on.
- Known limits: the editor can't delete a saved spell or undo an override yet; delete it from SpellCrafter's data folder instead. Sample: Spellcraft counts the game's own animals and monsters, not other mods' creatures.

## 1.0.0 (2026-11-08), Hytale 0.7.6

First release.

- 34 spells: bolts, heals, wards, battle fury, stuns, snares, curses, Vampiric Touch, Magelight, Ghost Form, Fireball, Thunderclap, Shadow Bolt, Smite and Prismatic Spray, with Lesser to Grand tiers for the staples.
- 60 vessels: 33 scrolls and 11 potions, used up when cast or drunk, and 16 wands that draw on your mana. Scrolls and wands are crafted at the Arcanebench, potions at the Alchemy bench, each tiered to its spell's zone.
- Casting: a cast time (moving or switching items interrupts it), a cooldown per spell, and mana for wands. A cast that can't take effect refunds its mana or keeps its scroll.
- Deliveries: bolts, touch spells, spells on yourself, and bursts where a bolt lands.
- Riders: spells that change with the world (Shock in a storm, healing at dawn), and requirements that gate a spell.
- Several effects in one spell, with chances and random picks (Prismatic Spray's rays).
- Damage types from BuffEffects 1.0, including shadow and holy, with their own damage colours.
- Power ratings on the game's own progression curve, with zones, and server caps set in Mod Settings Manager: burst targets and radius, bonuses, PvP behaviour, frequencies, and overrides for requirements and material components.
- The spell editor window (/spell editor): templates, a live stat block, grade, zone and mana, a tab per effect, riders from presets, Roll it for ten creatures, Aim for a zone, Undo and Redo, a scroll of the draft, and saving to the server's own spell pack. Saved spells get a scroll and a wand with Arcanebench recipes, without a restart.
- Commands: /spell list, info, give, cast, cooldowns, debug, reload and editor, described in CommandDeck's browser. Permissions: spellcrafter.editor, give, cast.any, debug and admin.
- For modders: spells, vessels and groups as JSON sidecars in your own mod; effects come from BuffEffects sidecars.
- Requires BuffEffects 1.0, CommandDeck 1.2 and Mod Settings Manager 1.0 or later.
