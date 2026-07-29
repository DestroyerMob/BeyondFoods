# Beyond Food

[![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-62B47A)](https://www.minecraft.net/)
[![NeoForge 21.1](https://img.shields.io/badge/NeoForge-21.1-EF6C35)](https://neoforged.net/)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00)](https://adoptium.net/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Beyond Food is a data-driven, Valheim-style food overhaul and culinary alchemy system for Minecraft. Hunger is replaced by three temporary meal slots: every food can provide bonus maximum health, gradual recovery, and recipe-created boons for a limited duration.

> **Development status:** Beyond Food is an early local-mod release. Worlds should be backed up before testing, and mechanics or data formats may change before `1.0.0`.

## Features

- Removes the normal hunger loop while retaining indefinite sprinting.
- Disables vanilla natural regeneration and starvation damage.
- Gives survival players three temporary meal slots.
- Classifies foods as balanced, hearty, restorative, sustaining, or utility-focused.
- Applies diminishing returns across stacked meals so one set cannot dominate every combat stat.
- Prevents a food from being eaten while that same meal is already active.
- Prevents further food from being eaten while all three meal slots are occupied.
- Gives foods absent from the last nine eaten meals a 10% variety bonus to health, recovery, and duration.
- Provides a confirmation-based meal manager for deliberately discarding a slot.
- Grants temporary bonus maximum health and gradual health recovery.
- Preserves meal state across logout and dimension changes; meals clear on death.
- Keeps existing food effects from Minecraft and other mods working normally.
- Calculates useful fallback stats for foods that do not have a custom profile.
- Gives ingredients shared identities and culinary traits, then creates new effects when traits react in a recipe.
- Keeps recipe-created boons active only while their source meal occupies a slot.

## Configurable HUD

The hunger bar is replaced by a standalone food widget. It appears in the bottom-right by default and is independent of Minecraft's vanilla HUD stacking.

Press `F8` (rebindable under **Controls > Beyond Food**) to open the HUD editor. The widget can be dragged anywhere, and its normalized position adapts to window-size and GUI-scale changes.

Four display profiles are included:

- **Detailed** — one row per meal with its food icon, exact `m:ss` timer, bonus hearts, and recovery rate.
- **Compact** — food icons with exact timers.
- **Minimal** — food icons only.
- **Hidden** — disables the widget.

Scale, background opacity, timers, health and recovery fields, and empty slots are independently configurable. Client preferences are stored in `config/beyondfood-hud.json`; they do not affect the server or other players.

The HUD editor also opens the meal manager. Discarding is explicit and confirmed, so normal eating never silently destroys an active meal. The HUD warns when a meal reaches its final minute, and food tooltips compare a held food with the weakest occupied slot.

## Requirements

- Minecraft `1.21.1`
- NeoForge `21.1.234` or newer compatible `21.1.x` build
- Java `21`

Beyond Food must be installed on both the client and server. It has no required food-mod dependency.

## Installation

1. Install the required NeoForge version for Minecraft `1.21.1`.
2. Place the Beyond Food jar in the instance or server's `mods` directory.
3. Install the same version on every connecting client and restart the game.

## Mod compatibility

Foods receive fallback profiles from NeoForge's dynamic `FoodProperties`, including properties supplied or changed by another mod. The server resolves profiles authoritatively and answers client tooltip requests, so server datapack overrides are displayed correctly in multiplayer.

The resolver also walks recipes. It composes valid ingredient choices, divides values by recipe output count, applies diminishing returns to large recipes, and then uses a preparation multiplier based on recipe type. Smelting, smoking, campfire cooking, Farmer's Delight cooking, and recipe types whose names contain terms such as `cooking`, `baking`, `frying`, or `grilling` receive cooking-aware treatment.

Minecraft does not normally preserve the exact inputs used by third-party recipes on their output stack. For tag ingredients with multiple alternatives, Beyond Food therefore uses the median-valued matching food rather than the strongest one. This avoids inflating cheap interchangeable recipes. Ordinary item effects never propagate automatically from ingredients. Culinary traits do propagate through recipe composition, and matching combinations can create a configured meal-bound boon.

Automatically resolved foods receive a role from their relative health, recovery, and duration values. Across a three-meal set, the strongest contribution receives full value, the second receives 72%, and the third receives 50%. Combined bonus health is capped at 28 health points and combined recovery at 30 health points per minute.

## Variety bonus

Beyond Food remembers the last nine meals each player successfully ate, representing three complete meal-slot rotations. A food not present in that rolling history receives 10% more bonus health, recovery, and duration when it enters a meal slot. The history records meal events rather than permanent discoveries, so rotating among ten or more foods keeps the bonus available while repeatedly relying on a smaller set does not.

Recent-meal history persists through logout, dimension changes, and death. Death and `/beyondfood clear` still remove active meal effects, but they do not reset the rotation. The food tooltip reports when the next serving is eligible for the bonus, and the boosted values appear in the active-meal HUD after eating.

## Datapack profiles

Custom profiles load from:

```text
data/<namespace>/beyondfood/food_profiles/*.json
```

Selectors under `values` are item IDs or item tags prefixed with `#`. Every stat is optional and overrides the automatically calculated value:

```json
{
  "values": {
    "examplemod:hearty_stew": {
      "role": "hearty",
      "health_bonus": 10.0,
      "regeneration_per_minute": 8.0,
      "duration_ticks": 18000,
      "effects": [
        {
          "effect": "minecraft:resistance",
          "duration_ticks": 600,
          "amplifier": 0,
          "chance": 1.0
        }
      ]
    },
    "#examplemod:foods/spicy": {
      "regeneration_per_minute": 10.0
    }
  },
  "preparations": {
    "examplemod:oven_baking": {
      "health_multiplier": 0.9,
      "recovery_multiplier": 1.25,
      "duration_multiplier": 1.2
    }
  }
}
```

Stats use health points internally, where `2.0` health points equal one heart. Durations use game ticks, where `20` ticks equal one second.

`role` is optional and accepts `balanced`, `hearty`, `restorative`, `sustaining`, or `utility`. When omitted, the role is inferred from the resolved stats. Supplying an empty `effects` array explicitly clears inherited tag effects; recipe ingredients never contribute effects on their own.

## Culinary alchemy

Culinary alchemy data loads from:

```text
data/<namespace>/beyondfood/culinary_alchemy/*.json
```

An ingredient family owns several interchangeable selectors and one trait profile. This is the compatibility boundary: five mods' onions should all match the same `beyondfood:onion` family and therefore contribute the same traits exactly once. Selectors inside a family are alternatives, not cumulative bonuses. The included data prefers this modpack's `minecraft_beyond:food_unification/...` tags, with common tags and vanilla item IDs as fallbacks.

Families represent equivalence, not broad categories. Cod and salmon, red and brown mushrooms, crimson and warped fungi, and the individual berry and shellfish varieties therefore retain separate family IDs even when their trait profiles overlap. The bundled catalogue currently contains 234 families and covers all 100 raw or processed ingredient tags maintained by Minecraft Beyond's food-unification data, plus high-use prepared ingredients, produce, fungi, Nether foods, and seafood identified by the live pack audit.

Direct family matches are authoritative and are never re-derived through conversion recipes. Repeated slots from the same family contribute once, while the same trait arriving from distinct families receives a diminishing one-level synergy. Trait levels are capped at six throughout recursive intermediate recipes; this prevents flour, dough, bread, and slicing or unification recipes from multiplying a raw ingredient's potency indefinitely.

```json
{
  "families": {
    "beyondfood:onion": {
      "selectors": [
        "#minecraft_beyond:food_unification/raw/onion",
        "#c:vegetables/onion"
      ],
      "traits": {
        "beyondfood:savory": 2,
        "beyondfood:aromatic": 1
      }
    }
  },
  "reactions": {
    "beyondfood:emberblood": {
      "requires": {
        "beyondfood:warming": 4,
        "beyondfood:hearty": 2
      },
      "min_families": 2,
      "preparations": ["boiled", "fried", "roasted", "smoked"],
      "boon": { "effect": "minecraft:fire_resistance", "amplifier": 0 },
      "role": "utility",
      "priority": 30,
      "duration_multiplier": 1.05
    }
  },
  "preparation_transforms": {
    "juiced": {
      "add": { "fresh": 1, "cleansing": 1 },
      "subtract": { "sustaining": 1 },
      "health_multiplier": 0.95,
      "recovery_multiplier": 1.4,
      "duration_multiplier": 0.8
    }
  }
}
```

The optional top-level `ignored` array uses the same item and `#tag` selector syntax. It marks reusable containers, tools, dyes, water carriers, ice, and similar recipe catalysts separately in the culinary audit instead of inventing food traits for them. Ignored items are also hard recipe-propagation boundaries, so a dye cannot inherit traits from its manufacturing recipe and pass them into an unrelated decorated food. A direct ingredient-family match takes precedence over this boundary, allowing deliberately classified edible seeds and similar tag overlaps to remain ingredients.

Unqualified family, trait, and reaction names default to the `beyondfood` namespace. Supported preparations are `crafted`, `boiled`, `baked`, `fried`, `roasted`, `smoked`, `fermented`, and `juiced`. Preparation transforms preserve the contributing families while changing their composed traits and final stat multipliers. This lets apple juice remain apple while becoming fresher, more cleansing, less sustaining, and shorter-lived.

`min_families` defaults to two, so a single multi-trait ingredient cannot create a combination reaction by itself; datapacks can explicitly set it to one for an intentional single-ingredient reaction. A reaction may declare a `neutralizes` array of trait IDs. The bundled Tainted trait reduces health, recovery, and duration for unsafe hostile-creature ingredients, applies Slowness, and pins the suppressed hunger value to six so vanilla sprint eligibility rejects sprinting while the meal occupies a slot. The high-priority Purged Essence reaction neutralizes both the stat and movement penalties when sufficient Cleansing is combined with boiling, roasting, or fermentation, restoring the normal hunger sentinel of 17. If several reactions match, only the highest-priority and then most-specific reaction is selected, keeping meals distinctive without building an uncontrolled stack of permanent potion effects.

The initial vocabulary includes savory, aromatic, cleansing, warming, invigorating, fresh, cooling, keen, earthy, umbral, sustaining, soothing, rich, sweet, hearty, briny, and tainted traits. The default reactions are Emberblood, Moonlit Focus, Trailblazer, Deep Delver, Tidecaller, Hearthbound, Harvest Grace, and Purged Essence. Tooltips show the traits and resulting reaction; holding Shift also reveals the resolved ingredient families.

## Commands

- `/beyondfood status` — lists active meals and their combined stats.
- `/beyondfood inspect` — displays the calculated profile, traits, and reaction for the held item.
- `/beyondfood discard <1-3>` — deliberately removes one active meal slot.
- `/beyondfood clear` — operator-only command that clears all active meals for testing.
- `/beyondfood audit` — operator-only command that exports every resolved food, role, provenance, stat, ingredient family, trait, reaction, and boon to `beyondfood-audit.csv`.
- `/beyondfood audit culinary` — operator-only coverage audit that writes `beyondfood-culinary-ingredients.csv` and `beyondfood-culinary-recipes.csv`. Ingredients are classified as direct families, recipe-derived intermediates, ignored catalysts, family collisions, unclassified foods, or unclassified non-food inputs. The recipe report shows preparation, bounded accumulated traits, selected reaction, and meal boon for every edible output recipe.

## Building from source

Clone the repository and build with the included Gradle wrapper:

```bash
git clone https://github.com/DestroyerMob/BeyondFoods.git
cd BeyondFoods
./gradlew build
```

On Windows, use `gradlew.bat build`. The finished jar is written to `build/libs/`.

The repository uses the NeoForge ModDev plugin and a Java 21 toolchain. IDE run configurations can be generated through Gradle after importing the project.

## Contributing

Bug reports and focused pull requests are welcome. When reporting food-calculation problems, include the food's item ID, recipe type, expected values, and the versions of Minecraft, NeoForge, Beyond Food, and the food mod involved.

## License

Beyond Food is available under the [MIT License](LICENSE).
