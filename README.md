# Beyond Food

[![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-62B47A)](https://www.minecraft.net/)
[![NeoForge 21.1](https://img.shields.io/badge/NeoForge-21.1-EF6C35)](https://neoforged.net/)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00)](https://adoptium.net/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Beyond Food is a data-driven, Valheim-style food overhaul for Minecraft. Hunger is replaced by three temporary meal slots: every food can provide bonus maximum health, gradual recovery, and additional effects for a limited duration.

> **Development status:** Beyond Food is an early local-mod release. Worlds should be backed up before testing, and mechanics or data formats may change before `1.0.0`.

## Features

- Removes the normal hunger loop while retaining indefinite sprinting.
- Disables vanilla natural regeneration and starvation damage.
- Gives survival players three temporary meal slots.
- Prevents a food from being eaten while that same meal is already active.
- Prevents further food from being eaten while all three meal slots are occupied.
- Grants temporary bonus maximum health and gradual health recovery.
- Preserves meal state across logout and dimension changes; meals clear on death.
- Keeps existing food effects from Minecraft and other mods working normally.
- Calculates useful fallback stats for foods that do not have a custom profile.

## Configurable HUD

The hunger bar is replaced by a standalone food widget. It appears in the bottom-right by default and is independent of Minecraft's vanilla HUD stacking.

Press `F8` (rebindable under **Controls > Beyond Food**) to open the HUD editor. The widget can be dragged anywhere, and its normalized position adapts to window-size and GUI-scale changes.

Four display profiles are included:

- **Detailed** — one row per meal with its food icon, exact `m:ss` timer, bonus hearts, and recovery rate.
- **Compact** — food icons with exact timers.
- **Minimal** — food icons only.
- **Hidden** — disables the widget.

Scale, background opacity, timers, health and recovery fields, and empty slots are independently configurable. Client preferences are stored in `config/beyondfood-hud.json`; they do not affect the server or other players.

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

Foods receive fallback profiles from NeoForge's dynamic `FoodProperties`, including properties supplied or changed by another mod.

The resolver also walks recipes. It composes valid ingredient choices, divides values by recipe output count, applies diminishing returns to large recipes, and then uses a preparation multiplier based on recipe type. Smelting, smoking, campfire cooking, Farmer's Delight cooking, and recipe types whose names contain terms such as `cooking`, `baking`, `frying`, or `grilling` receive cooking-aware treatment.

Minecraft does not normally preserve the exact inputs used by third-party recipes on their output stack. For tag ingredients with multiple alternatives, Beyond Food therefore uses the strongest matching alternative. This keeps the resolver broadly useful without mixins or hard dependencies.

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

## Commands

- `/beyondfood status` — lists active meals and their combined stats.
- `/beyondfood inspect` — displays the calculated profile for the held item.
- `/beyondfood clear` — clears the player's active meals for testing.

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
