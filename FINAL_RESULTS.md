# Halls of 7800 Final Quality Results

Reviewed commit `7226dda` on November 22, 2026, against commit `2a9a375` from the November 17 [quality baseline](BASELINE.md). The current checks ran on Windows with JDK 24.0.2 targeting Java 17.

## Test and coverage results

| Metric | Original baseline | Current headless run | Change |
| --- | ---: | ---: | ---: |
| Passing JUnit cases | 14 | 106 | +92 |
| JaCoCo line coverage | 30.5% (1,846/6,056) | 54.69% (3,451/6,310) | +24.2 percentage points |
| JaCoCo branch coverage | 20.6% (665/3,228) | 47.98% (1,607/3,349) | +27.4 percentage points |

The headless run had zero failures or errors and skipped one opt-in JavaFX test. It passed the new minimums of **54.5% line coverage** and **47.5% branch coverage**. With JavaFX enabled, all **107 cases passed**, and coverage reached **64.60% of lines** and **54.28% of branches**. The smoke test starts a game, saves it, continues from the title screen, drops and picks up an item, and checks that the second save replays correctly. [Build configuration](pom.xml) · [Test suite][Tests] · [Local JaCoCo report with JavaFX enabled](target/site/jacoco/index.html)

Headless line coverage rose from 51.2% to 90.91% in `gen`, 72.3% to 87.66% in `world`, 30.6% to 58.78% in `engine`, 19.9% to 34.55% in `persist`, and 17.8% to 47.47% in `quest`. From a baseline of zero, line coverage reached 73.85% in `Shop`, 42.19% in `SaveStore`, 63.64% in `StairsCommand`, and 45.76% in `BossAi`.

## Changes since the baseline

| Baseline issue | Change and regression evidence |
| --- | --- |
| Continue could lose turns spent stunned | Stun-consuming inputs now enter the action log. Replay reports malformed tokens with the action number, and both exit paths keep the run open if saving fails. Tests compare turn, position, health, effects, and monster state after a snare, and check inventory and dropped items across a floor revisit. [ReplayRunnerTest] · [HallsAppSaveTest] |
| A full pack could cost the player gold and shop stock | Conover deducts gold and removes stock after the pack accepts the item. Tests cover rejected armor and potions and a potion purchase that merges into a full pack. [ShopTest] |
| Stacked requirements pages counted as one | The Archivist counts each page in a stack. Tests check that three stacked pages complete the quest and that repeat turn-in grants no second reward. [ArchivistTest] |
| A fully absorbed hit could still inflict poison | On-hit effects require damage to get through the shield under current rules. Tests cover fully and partially absorbed hits. [CombatResolverTest] |
| A trapdoor could bypass a living guardian | Stairs and trapdoors use the same guardian check under current rules. A regression test covers the seed 4 Hydra floor. Shared action rules also govern stun timing, and typed and pressed shortcuts respect the same input modes. [DescentTest] · [InputMapperTest] |

- **Generation and replay.** The original same-seed map check now runs alongside a progression sweep of 432 floors across 16 seeds, three difficulties, and depths 1–9. The sweep checks reachable exits, guardians, requirements pages, and vault keys. Separate fallback tests check connectivity, borders, and progression. Save records use versioned rules so versions 1–3 can continue under their original rules, while new runs use version 4. [DungeonGeneratorTest] · [Save and replay notes](README.md#seeds-saves-and-replays)
- **State ownership.** `FloorContents` owns floor item piles and returns unmodifiable collections of detached copies. JavaFX reads terrain through a read-only view and uses display snapshots for floor items, traps, fires, inventory, and shop offers. Player actions still go through engine commands. Other SpotBugs cleanup replaced exposed message and title-screen state with snapshots. [Improvement plan](PLAN.md#5-give-the-engine-control-of-mutable-game-state-completed) · [FloorContentsTest]
- **New gameplay and presentation.** Shrine altars on floors 1–9 use limited charges to identify items or cleanse known curses. Replay restores each altar’s charges and identification state from recorded drops without adding generation rolls. The `Kris` Easter egg adds an alternate avatar, music, and sound effects for landing hits, taking damage, defeating enemies, and using items. [Feature specification](FEATURES.md) · [ShrineAltarsTest] · [AudioPlayerTest]
- **Quality automation.** The Ubuntu workflow now invokes the Maven Wrapper through Bash, which works with the wrapper’s non-executable Git file mode. On pushes and pull requests it is configured to run JUnit with JavaFX under Xvfb, enforce JaCoCo minimums, run PIT and SpotBugs, publish coverage summaries and artifacts, and upload SpotBugs SARIF after a successful quality build. [Quality workflow](.github/workflows/quality.yml)

## Mutation testing and static analysis

PIT and SpotBugs were outside the scope of the original baseline. Both now produce reports during the quality build. JaCoCo coverage is the enforced quality threshold.

| Tool | Current findings |
| --- | --- |
| PIT | Of 5,363 mutations, tests killed 1,493, 819 survived, and 3,026 had no coverage. PIT also counted 24 timeouts and one memory error as detections, giving a reported mutation score of 28% (1,518/5,363). The JavaFX smoke test is excluded from PIT. [Mutation report](target/pit-reports/index.html) |
| SpotBugs | 16 findings remain. Twelve concern exposed mutable state, including session and player objects. Four flag constructors that can throw. [SpotBugs XML](target/spotbugsXml.xml) · [SARIF](target/spotbugs.sarif) |

## Remaining weaknesses

- **Engine coupling.** `GameSession` grew from 841 to 920 lines and still coordinates turns, combat, trading, progression, floor changes, and replay. Public APIs still expose live objects such as the player, inventory, and event bus. Changes to those objects can affect multiple systems. [GameSession] · [Player]
- **Older save recovery.** A legacy record that omitted a stunned turn still lacks the input needed to reconstruct it. Continue depends on replaying a complete log from the original seed. The regression suite covers selected legacy records and floor transitions. [Save and replay notes](README.md#seeds-saves-and-replays) · [ReplayRunnerTest]
- **Fallback layout quality.** Tests confirm that the two-room fallback remains traversable and keeps progression items reachable. These layouts still fall below the standard validator’s 12% open-tile minimum. The seed sweep covers a finite sample. [Improvement plan](PLAN.md#3-expand-regression-coverage-across-systems-completed) · [FloorValidator] · [DungeonGeneratorTest]
- **Uneven test coverage and assertions.** Even with JavaFX enabled, persistence reaches 20.00% branch coverage, the core `ui` package 29.71%, and quests 38.62%. `GameSession` alone had 77 surviving mutations. The smoke test exercises one desktop path. Visual rendering, audible playback of the new sound effects, and a full playthrough were outside this review. [Local JaCoCo report](target/site/jacoco/index.html) · [Mutation report](target/pit-reports/index.html)

## Verification

- `.\mvnw.cmd -B clean verify -Pquality` passed the headless JUnit and JaCoCo stages before PIT failed to initialize in the sandbox.
- `.\mvnw.cmd -B clean verify -Pquality "-Dhalls7800.javafxSmoke=true"` passed outside the sandbox, which allowed the test app to access Windows preferences and PIT to initialize. The current local reports are from this run. [JUnit reports](target/surefire-reports/)
- Hosted execution on Ubuntu with Temurin 17 and the GitHub SARIF upload remain unverified in this review. [Quality workflow](.github/workflows/quality.yml)

[Tests]: src/test/java/edu/towson/cosc442/halls7800
[ReplayRunnerTest]: src/test/java/edu/towson/cosc442/halls7800/persist/ReplayRunnerTest.java
[HallsAppSaveTest]: src/test/java/edu/towson/cosc442/halls7800/app/HallsAppSaveTest.java
[ShopTest]: src/test/java/edu/towson/cosc442/halls7800/quest/ShopTest.java
[ArchivistTest]: src/test/java/edu/towson/cosc442/halls7800/quest/ArchivistTest.java
[CombatResolverTest]: src/test/java/edu/towson/cosc442/halls7800/combat/CombatResolverTest.java
[DescentTest]: src/test/java/edu/towson/cosc442/halls7800/engine/DescentTest.java
[InputMapperTest]: src/test/java/edu/towson/cosc442/halls7800/ui/InputMapperTest.java
[DungeonGeneratorTest]: src/test/java/edu/towson/cosc442/halls7800/gen/DungeonGeneratorTest.java
[FloorContentsTest]: src/test/java/edu/towson/cosc442/halls7800/engine/FloorContentsTest.java
[ShrineAltarsTest]: src/test/java/edu/towson/cosc442/halls7800/engine/ShrineAltarsTest.java
[AudioPlayerTest]: src/test/java/edu/towson/cosc442/halls7800/ui/audio/AudioPlayerTest.java
[GameSession]: src/main/java/edu/towson/cosc442/halls7800/engine/GameSession.java
[Player]: src/main/java/edu/towson/cosc442/halls7800/entity/Player.java
[FloorValidator]: src/main/java/edu/towson/cosc442/halls7800/gen/FloorValidator.java
