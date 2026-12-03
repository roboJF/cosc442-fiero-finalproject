# Halls of 7800 Quality Baseline

The November 17, 2026 local review measured starter commit `2a9a375` on Windows with JDK 24, targeting Java 17. The first successful GitHub Actions quality run measured commit `fc4e66d` on Ubuntu with Temurin 17. The game source and test suite were identical at both commits. Both measurements were headless. [First successful quality run]

## Code quality

- The game rules run independently of JavaFX. Small command classes, fixed test floors, and seeded random streams make gameplay behavior easier to isolate and reproduce.
- `GameSession` spans 841 lines and coordinates turns, floor changes, combat outcomes, trading, progression, and replay recording. Changes to turn handling can affect several of those systems at once. [GameSession]

## Test coverage

| Metric | Original Windows review (`2a9a375`) | First GitHub Actions quality run (`fc4e66d`) |
| --- | ---: | ---: |
| Passing JUnit cases | 14 | 14 |
| JUnit failures, errors, and skips | 0 | 0 |
| JaCoCo line coverage | 30.5% (1,846/6,056) | 30.50% (1,847/6,056) |
| JaCoCo branch coverage | 20.6% (665/3,228) | 20.60% (665/3,228) |

| Package | Original Windows line coverage |
| --- | ---: |
| Dungeon generation | 51.2% |
| World and terrain | 72.3% |
| Engine | 30.6% |
| Persistence | 19.9% |
| Quests | 17.8% |

- `Shop`, `SaveStore`, `StairsCommand`, `BossAi`, and the application and UI packages have zero line coverage.
- Generation testing compares one seed at one depth. The replay test checks turn, position, and rendered map after basic commands. [Tests](src/test/java/edu/towson/cosc442/halls7800)

## Mutation testing and static analysis

The earliest PIT and SpotBugs measurements come from the archived reports for `fc4e66d`. PIT counts the eight timeouts as detections in its reported mutation score. [First successful quality run]

| Metric | First GitHub Actions quality run (`fc4e66d`) |
| --- | ---: |
| PIT reported mutation score | 9% (442 detections/5,196 mutations) |
| Mutations killed by tests | 434 |
| Mutations that survived | 673 |
| Mutations without coverage | 4,081 |
| Mutation timeouts | 8 |
| Mutation memory errors | 0 |
| SpotBugs findings | 48 |
| SpotBugs findings involving exposed mutable state | 18 |

## Weaknesses and risks

Headless checks reproduced the failure paths in [BUGS.md](BUGS.md).

| Area | Observed behavior |
| --- | --- |
| Save and continue | A controlled snare check restored turn 1 with the player still stunned after saving on turn 2. Stunned turns advance the simulation without entering the action log. [GameSession] |
| Shop | A full-pack armor purchase removed the gold and stock even though the player received no item. [Shop] |
| Quest progress | Three requirements pages in one stack counted as one page. [QuestLog] |
| Combat | A fully absorbed hit still inflicted poison because the effect check uses damage before shielding. [CombatResolver] |
| Guardian progression | On seed 4, a trapdoor dropped the player from depth 3 to 4 with the Hydra alive. The stairs correctly refused descent. [Traps] |

## Further investigation

- Check whether existing saves survive changes to game rules or random rolls. Start with a multi-floor replay that checks health, effects, inventory, and monster state after Continue. [ReplayRunner]
- Sweep multiple seeds and difficulties for reachable exits, guardian placement, and required quest items, including fallback layouts. [DungeonGenerator]
- Verify CI on a clean Linux checkout. The workflow runs `./mvnw` directly, but Git tracks it without the executable bit. The workflow also has no coverage threshold. [Quality workflow](.github/workflows/quality.yml)

[GameSession]: src/main/java/edu/towson/cosc442/halls7800/engine/GameSession.java
[Shop]: src/main/java/edu/towson/cosc442/halls7800/quest/Shop.java
[QuestLog]: src/main/java/edu/towson/cosc442/halls7800/quest/QuestLog.java
[CombatResolver]: src/main/java/edu/towson/cosc442/halls7800/combat/CombatResolver.java
[Traps]: src/main/java/edu/towson/cosc442/halls7800/engine/Traps.java
[ReplayRunner]: src/main/java/edu/towson/cosc442/halls7800/persist/ReplayRunner.java
[DungeonGenerator]: src/main/java/edu/towson/cosc442/halls7800/gen/DungeonGenerator.java
[First successful quality run]: https://github.com/roboJF/cosc442-fiero-finalproject/actions/runs/44175301477
