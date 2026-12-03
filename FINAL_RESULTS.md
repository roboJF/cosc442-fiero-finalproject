# Halls of 7800 Final Quality Results

The November 30 review followed the test expansion from commit `7226dda` to `afb2af7`. The December 3 review adds the fallback floor fix. The [original quality baseline](BASELINE.md) reviewed starter commit `2a9a375` on November 17. The local reviews ran on Windows with JDK 24 targeting Java 17. The archived GitHub Actions reports add measurements from the first successful quality run and the run for the expanded suite.

## Test and coverage results

| Metric | Original Windows baseline (`2a9a375`) | November 22 headless | November 30 headless | December 3 headless |
| --- | ---: | ---: | ---: | ---: |
| Passing JUnit cases | 14 | 106 | 192 | 199 |
| JaCoCo line coverage | 30.5% (1,846/6,056) | 54.69% (3,451/6,310) | 75.78% (4,782/6,310) | **75.93% (4,804/6,327)** |
| JaCoCo branch coverage | 20.6% (665/3,228) | 47.98% (1,607/3,349) | 69.78% (2,337/3,349) | **69.90% (2,345/3,355)** |

The December 3 headless run passed the raised minimums of **75.5% line coverage** and **69.5% branch coverage**, with one opt-in JavaFX smoke test skipped. With JavaFX enabled, all 200 cases passed, and coverage reached **81.71% of lines** and **73.03% of branches**. The smoke test starts a game, saves it, continues from the title screen, drops and picks up an item, and checks that the second save replays correctly. [Maven coverage gates](pom.xml) · [Test suite][Tests] · [Local JaCoCo report with JavaFX enabled](target/site/jacoco/index.html)

| Package | Original headless line coverage | November 22 | November 30 |
| --- | ---: | ---: | ---: |
| Dungeon generation | 51.2% | 90.91% | 94.21% |
| World and terrain | 72.3% | 87.66% | 90.70% |
| Engine | 30.6% | 58.78% | 88.44% |
| Persistence | 19.9% | 34.55% | 95.12% |
| Quests | 17.8% | 47.47% | 88.55% |

The first successful Ubuntu run at `fc4e66d` measured the starter source and tests. The final Ubuntu run at `afb2af7` included the JavaFX smoke test. The Windows headless table above provides the comparison with matching smoke test settings. [First successful quality run] · [Final quality run]

| Metric | First CI run, headless (`fc4e66d`) | Final CI run, JavaFX enabled (`afb2af7`) |
| --- | ---: | ---: |
| Passing JUnit cases | 14 | 193 |
| JaCoCo line coverage | 30.50% (1,847/6,056) | 81.19% (5,123/6,310) |
| JaCoCo branch coverage | 20.60% (665/3,228) | 72.53% (2,429/3,349) |

## November 30 regression tests

- **Items and ranged combat.** Check potion and scroll effects, cursed equipment, food, shots blocked by closed doors, dart recovery, and wand charge use and recharge timing. [UseItemCommandTest] · [RangedCombatTest]
- **Exploration and encounters.** Check door occupancy, trap discovery, teleport destinations, fire spread, water, what the examine screen reveals, monster pursuit and retreat, boss phases, and Doc’s combat and recovery. [FloorInteractionsTest] · [MonsterBehaviorTest] · [CompanionAiTest]
- **Quests and run completion.** Check paid and free deciphering, vault keys, survey and Warden rewards, the statue blessing, Orientation completion, and escaping with the Diploma. [ConversationsTest] · [RunCompletionTest]
- **Persistence and replay.** Check replacing and deleting current saves, preserving finished replays, ignoring malformed score and statistics entries, storing achievements, and replaying a requested prefix from the command line. [SaveStoreTest] · [ReplayToolTest]
- **Controls and audio data.** Check keyboard aliases, modal input priority, title-menu callbacks, soundtrack selection, generated PCM, and decoding the bundled MIDI. [InputMapperTest] · [TitleScreenTest] · [SynthesizedAudioTest]

## Changes since the baseline

| Baseline issue | Change and regression evidence |
| --- | --- |
| Continue could lose turns spent stunned | Stun-consuming inputs now enter the action log. Replay reports malformed tokens with the action number, and both exit paths keep the run open if saving fails. Tests compare turn, position, health, effects, and monster state after a snare, and check inventory and dropped items across a floor revisit. [ReplayRunnerTest] · [HallsAppSaveTest] |
| A full pack could cost the player gold and shop stock | Conover deducts gold and removes stock after the pack accepts the item. Tests cover rejected armor and potions and a potion purchase that merges into a full pack. [ShopTest] |
| Stacked requirements pages counted as one | The Archivist counts each page in a stack. Tests check that three stacked pages complete the quest and that repeat turn-in grants no second reward. [ArchivistTest] |
| A fully absorbed hit could still inflict poison | On-hit effects require damage to get through the shield under current rules. Tests cover fully and partially absorbed hits. [CombatResolverTest] |
| A trapdoor could bypass a living guardian | Stairs and trapdoors use the same guardian check under current rules. A regression test covers the seed 4 Hydra floor. Shared action rules also govern stun timing, and typed and pressed shortcuts respect the same input modes. [DescentTest] · [InputMapperTest] |

- **Generation and replay.** The original same-seed map check now runs alongside a progression sweep of 432 floors across 16 seeds, three difficulties, and depths 1–9. The sweep checks reachable exits, guardians, requirements pages, and vault keys. Save records retain versioned rules when replayed or continued. [DungeonGeneratorTest] · [Save and replay notes](README.md#seeds-saves-and-replays)
- **State ownership.** `FloorContents` owns floor item piles and returns unmodifiable collections of detached copies. JavaFX reads terrain through a read-only view and uses display snapshots for floor items, traps, fires, inventory, and shop offers. Player actions still go through engine commands. Other SpotBugs cleanup replaced exposed message and title-screen state with snapshots. [Improvement plan](PLAN.md#5-give-the-engine-control-of-mutable-game-state-completed) · [FloorContentsTest]
- **New gameplay and presentation.** Shrine altars on floors 1–9 use limited charges to identify items or cleanse known curses. Replay restores each altar’s charges and identification state from recorded drops without adding generation rolls. The `Kris` Easter egg adds an alternate avatar, music, and sound effects for landing hits, taking damage, defeating enemies, and using items. [Feature specification](FEATURES.md) · [ShrineAltarsTest] · [AudioPlayerTest]
- **Quality automation.** The Ubuntu workflow now invokes the Maven Wrapper through Bash, which works with the wrapper’s non-executable Git file mode. On pushes and pull requests it is configured to run JUnit with JavaFX under Xvfb, enforce JaCoCo minimums, run PIT and SpotBugs, publish coverage summaries and artifacts, and upload SpotBugs SARIF after a successful quality build. [Quality workflow](.github/workflows/quality.yml)

## Fallback floor fix

The original two-room fallback was traversable but fell below the floor validator’s 12% open-tile minimum. Version 5 uses three connected rooms when normal generation exhausts its attempt budget. Tests force that path at all nine generated depths, verify the open-tile minimum and sealed borders, and check connectivity and progression. They also verify that the fallback can omit the down staircase when requested. [DungeonGeneratorTest] · [FloorValidator]

| Zone | Original fallback open tiles | Version 5 fallback open tiles |
| --- | ---: | ---: |
| Undercroft | 8.31% (149/1,792) | 16.80% (301/1,792) |
| Clockwork Stacks | 6.99% (161/2,304) | 15.93% (367/2,304) |
| Ember Vaults | 6.01% (173/2,880) | 16.32% (470/2,880) |

The 432-floor sweep compares the current and version 4 layouts for ordinary generation. A separate check compared legacy fallback terrain, rooms, and stairs against the prior implementation at all nine depths, with and without a down staircase. Versions 1–4 retain those original fallback layouts so saved action logs can still replay. [DungeonGeneratorTest] · [ReplayRunnerTest]

## Mutation testing and static analysis

The first successful GitHub Actions run provides the earliest PIT and SpotBugs measurements. PIT counts timeouts and memory errors as detections in its reported mutation score. The JavaFX smoke test runs in Surefire and is excluded from PIT. JaCoCo coverage is the enforced quality threshold. [First successful quality run] · [Final quality run]

| Metric | First CI run (`fc4e66d`) | November 30 local run | CI run at `afb2af7` | December 3 local run |
| --- | ---: | ---: | ---: | ---: |
| PIT reported mutation score | 9% (442/5,196) | 42% (2,265/5,363) | 42% (2,262/5,360) | 43% (2,289/5,383) |
| Mutations killed by tests | 434 | 2,235 | 2,232 | 2,259 |
| Mutations that survived | 673 | 1,147 | 1,147 | 1,147 |
| Mutations without coverage | 4,081 | 1,951 | 1,951 | 1,947 |
| Mutation timeouts | 8 | 25 | 30 | 24 |
| Mutation memory errors | 0 | 5 | 0 | 6 |
| SpotBugs findings | 48 | 16 | 16 | 16 |
| SpotBugs findings involving exposed mutable state | 18 | 12 | 12 | 12 |

The November 22 local review reported a 28% mutation score, with 1,493 mutations killed by tests. The December 3 tests killed 41 of 46 mutations in `DungeonGenerator`. Of the 16 remaining SpotBugs findings, 12 concern exposed mutable state and four flag constructors that can throw. [Local mutation report](target/pit-reports/index.html) · [Local SpotBugs report](target/spotbugsXml.xml)

## Remaining weaknesses

- **Engine coupling.** `GameSession` grew from 841 to 920 lines and still coordinates turns, combat, trading, progression, floor changes, and replay. Public APIs still expose live objects such as the player, inventory, and event bus. Changes to those objects can affect multiple systems. [GameSession] · [Player]
- **Older save recovery.** A legacy record that omitted a stunned turn still lacks the input needed to reconstruct it. Continue depends on replaying a complete log from the original seed. The regression suite covers selected legacy records and floor transitions. [Save and replay notes](README.md#seeds-saves-and-replays) · [ReplayRunnerTest]
- **Concurrent writes to one save profile.** `SaveStore` uses a fixed temporary filename for each save file. Two writers sharing one profile can contend for that file. A Windows probe with two writers and a temporary profile observed six write failures across 64 attempts. [SaveStore]
- **Desktop and audio playback coverage.** The core `ui` package reaches 45.23% branch coverage with JavaFX enabled. The smoke test exercises one desktop path. Title navigation and audio data have direct assertions. Visual rendering, audible playback, and a full campaign playthrough remain unverified. [Local JaCoCo report](target/site/jacoco/index.html)
- **Mutation gaps.** PIT still reports 1,115 mutations in `TileRenderer` without coverage and 65 surviving mutations in `GameSession`. These identify gaps in renderer execution and engine assertions. [Mutation report](target/pit-reports/index.html)

## Verification

- `.\mvnw.cmd -B clean test` established the matching headless measurements before and after the fallback fix. A second clean headless build with `-Pquality "-DskipPitest=true" "-Dspotbugs.skip=true"` passed the raised JaCoCo gates.
- The December 3 full desktop quality build passed with `.\mvnw.cmd -B clean verify -Pquality "-Dhalls7800.javafxSmoke=true" "-Dthreads=4"`. It ran outside the sandbox so JavaFX could access Windows preferences and PIT could initialize. [JUnit reports](target/surefire-reports/)
- The hosted build for `afb2af7` passed on Ubuntu with Temurin 17, published the quality reports, and completed the SARIF upload. The fallback fix was verified locally on Windows. [Final quality run]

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
[UseItemCommandTest]: src/test/java/edu/towson/cosc442/halls7800/engine/UseItemCommandTest.java
[RangedCombatTest]: src/test/java/edu/towson/cosc442/halls7800/engine/RangedCombatTest.java
[FloorInteractionsTest]: src/test/java/edu/towson/cosc442/halls7800/engine/FloorInteractionsTest.java
[MonsterBehaviorTest]: src/test/java/edu/towson/cosc442/halls7800/entity/MonsterBehaviorTest.java
[CompanionAiTest]: src/test/java/edu/towson/cosc442/halls7800/entity/CompanionAiTest.java
[ConversationsTest]: src/test/java/edu/towson/cosc442/halls7800/quest/ConversationsTest.java
[RunCompletionTest]: src/test/java/edu/towson/cosc442/halls7800/engine/RunCompletionTest.java
[SaveStoreTest]: src/test/java/edu/towson/cosc442/halls7800/persist/SaveStoreTest.java
[ReplayToolTest]: src/test/java/edu/towson/cosc442/halls7800/app/ReplayToolTest.java
[TitleScreenTest]: src/test/java/edu/towson/cosc442/halls7800/ui/TitleScreenTest.java
[SynthesizedAudioTest]: src/test/java/edu/towson/cosc442/halls7800/ui/audio/SynthesizedAudioTest.java
[GameSession]: src/main/java/edu/towson/cosc442/halls7800/engine/GameSession.java
[Player]: src/main/java/edu/towson/cosc442/halls7800/entity/Player.java
[SaveStore]: src/main/java/edu/towson/cosc442/halls7800/persist/SaveStore.java
[FloorValidator]: src/main/java/edu/towson/cosc442/halls7800/gen/FloorValidator.java
[First successful quality run]: https://github.com/roboJF/cosc442-fiero-finalproject/actions/runs/44175301477
[Final quality run]: https://github.com/roboJF/cosc442-fiero-finalproject/actions/runs/46776632632
