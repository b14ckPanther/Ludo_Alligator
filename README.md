# Ludo – Group Alligator

Course project for *Software Engineering and Quality Assurance in Information Systems*, University of Haifa.

[![Jar check](https://github.com/b14ckPanther/Ludo_Alligator/actions/workflows/jar-check.yml/badge.svg)](https://github.com/b14ckPanther/Ludo_Alligator/actions/workflows/jar-check.yml)

A desktop Ludo game for 2–4 players on one computer, written in Java 17 with Swing.

**Status:** iteration 3 done – the full game: Easy, Medium and Hard boards, question and surprise
squares, Double Blocks, computer players, sound, the admin area for the question bank, and the game
history.

## Team

| Name | GitHub |
|------|--------|
| Nour Alden Mousa | b14ckPanther |
| Lama Zbedat | lzbedat3 |
| Aya Khalaila | Ayakhalaila |
| Sleeman Eketeh | sleemangh2-code |

## Running the game

You need Java 17 or newer (`java -version` to check).

### Minimum requirements

| | Minimum | Recommended |
|---|---|---|
| Operating system | Windows 10, macOS 12 or a 64-bit Linux desktop | Windows 11, macOS 14 or newer |
| Java | Java 17 (JRE or JDK) | Java 21 |
| Processor | 2 cores, 1.6 GHz | 4 cores, 2.5 GHz |
| Memory | 2 GB RAM | 4 GB RAM |
| Screen | 1280 × 720 (the window is at least 1120 × 700) | 1920 × 1080 or a Retina screen |
| Disk | 50 MB free for the jar and the `data` folder | |
| Sound | optional; without a sound device the game stays silent | speakers or headphones |

On an older or slower computer, choose **Options → Graphics → Low** on the Home screen.

The game opens fullscreen the first time; **Options → Display** or **F11** (Control-Command-F on macOS)
switches between fullscreen and a window, and the choice is kept for the next start.

The ready-made jar is in `dist/`. **Double-click `Ludo_Alligator.jar`** to start the game, or from a terminal:

```
java -jar dist/Ludo_Alligator.jar
```

Or use the launch scripts, which build the jar first if it is missing:

- macOS / Linux: `./run.sh`
- Windows: `run.bat`

On macOS, a downloaded jar may first say it is from an unidentified developer: right-click it, choose
**Open** and confirm once. The game keeps its files in a `data` folder next to the jar; if it can't
write there, it uses `Ludo_Alligator/data` in your home folder. If the game can't start, it says why in a
message window and in `data/error.log`. See the [double-click test](docs/iteration2/jar-double-click.md).

## How to play

1. **Play** on the Home screen opens the setup. New players can read **How to play** first: a short
   tutorial in eight chapters, each with a moving picture (arrow keys or 1–8 turn the page).
2. Choose 2, 3 or 4 players, then a name (1–16 characters, all different) and a color for each.
   Choose Easy, Medium or Hard. Medium has an outer ring of 64 squares, a Boost die (1–3) next to the
   step die, and question (?) and surprise (gift) squares. Hard adds a second outer ring of 72 squares
   and rolls the UltraBoost die (1–6): the move is step × (UltraBoost − 1).
   Each player can be a **Person** or the **Computer**. The computer rolls, moves, answers questions and
   picks a piece to push back on its own; you can pause it like any game. All of them can be computers,
   to watch a whole game (**All computers** sets every player at once); the **Computer speed** choice in
   the game makes their turns Normal, Fast or Turbo.
   On Setup every player has a seat card; with 2 or 3 players the free seats show **Add player**.
3. **Start game** (or Enter in a name field). Turns go clockwise: Red, Green, Yellow, Blue.

| Action | Mouse | Keyboard |
|---|---|---|
| Roll the die | **Roll the dice** button or click the die | Space or Enter |
| Move a piece | click a glowing piece | 1–4 |
| See where a piece will land | hover over a glowing piece | |
| Show the board key | **Board key** button | |
| See what a square does | hover over the square | |
| Answer a question | click an answer | 1–4 or A–D |
| Close the answer result | **Continue** | Space or Enter |
| Pause, then Resume or Quit | **Pause** button (top right) | Esc |
| Sound effects or music on/off | **Sound** / **Music** in the pause menu | |
| Fullscreen or window | **Options → Display** on Home | F11 (Control-Command-F on macOS) |
| Lighter graphics for a slower computer | **Options → Graphics → Low** on Home | |
| Leave the game | **Exit** on Home, or close the window; **Leave Ludo?** asks first | Enter leaves, Esc stays |
| Volume of the effects and the music | **Options → Sound** on Home, or the bars in the pause menu | arrow keys on a bar |
| How fast computer players play | **Normal** / **Fast** / **Turbo** under the clock | |

Rules on the Easy board:
- A piece leaves its castle only on a six. A six also gives another roll, but a third six in a row
  is cancelled and the turn passes.
- Pieces move exactly the number rolled and need the exact number to reach the finish.
- Ending a move on a single opponent piece sends it back to its castle, except on start (#),
  safe (★) and home squares.
- The first player with all four pieces home wins. The game ends when only one player is left.
- Two pieces of one color on a square are a **Double Block** (a thick ring in their color). Other
  pieces can't land on it or pass it. If no other move is possible, a blocked piece stops on the square
  before the block. A block on a start square keeps that color's pieces in the castle.

Questions on the Medium board:
- A move that ends on a question (?) square opens a question of the square's level: green easy,
  yellow medium, red hard. There are 45 seconds to answer; no answer in time counts as wrong.
- A right answer moves the piece forward 1, 2 or 3 squares (easy, medium, hard), a wrong one back
  by the same number. After the answer the card shows the right answer.
- The question move stops before an opponent block, never goes behind the start square and is
  skipped if it would pass the finish. It can capture, but it never opens another question.

Surprises on Medium and Hard:
- A move that ends on a surprise (gift) square opens one surprise: straight to the finish (10%), push an
  opponent piece back half a step-die roll (10%, click the glowing piece), back to the castle (10%),
  3 squares back (30%), lose your next turn (30%) or an extra UltraBoost roll (10%, its sixes don't
  count toward three sixes).
- Surprise moves follow the question-move rules: they stop before a block and can capture, but never
  open another question or surprise.

While the game is paused the clock and the question countdown stop. **Quit game** asks once more,
then goes back to the Home screen; a game that was quit is not saved to the history.

The game has sound: the dice, captures, questions, right and wrong answers, a piece reaching home
and the winner are recorded sounds packed inside the jar, with a music theme; steps that climb in
pitch as a piece walks, the question ticks and clicks are made in code. The **Effects** and **Music**
volume bars (under **Options → Sound** on Home and in the pause menu) start at 50% and keep their level for the
next start. Sound and music can also be turned off in the pause menu, or for a whole run with
`java -Dsound=off -jar Ludo_Alligator.jar`. On a computer without sound the game simply stays silent.

When the game ends the Results screen shows every place and the game time. The game is saved to
`data/history.csv` next to the jar, in the course CSV format. After the course columns come the
color of each place and whether it was a computer player (`yes`/`no`); older rows without them are
still read. **Game history** on the Home screen lists all saved games, newest first: four tiles on top
show the games played, the average length, the most wins and the fastest game, and each game shows its
level, length and podium, each place in its player's color and with a robot for computer players.
All / Easy / Medium / Hard shows one level.

**Options** on the Home screen has three tabs: **Sound** (the Effects and Music bars), **Graphics**
(Quality High or Low, Animations Full or Reduced) and **Display** (Fullscreen or Windowed). Low leaves
out the moving room, the frosted glass, sparks and confetti, for a slower computer. Every choice is kept
for the next start.

## Admin area

**Admin** on the Home screen opens the admin sign-in. The first time, sign in with username
`admin` and password `admin`; the game then asks for a new password (at least 8 characters,
with a letter and a digit; each rule is ticked while you type). After 5 wrong tries, sign-in is locked
for 30 seconds; the dots under the fields show the tries left.
The admin area shows a tile per level with its number of questions, the bank against its minimum of 30
and the time left in the session; **Q** opens the questions.
The admin session ends on **Sign out** or after 10 minutes without a key press or click; the
sign-in screen then opens again. The question bank can only be read or changed during a session.

**Questions** in the admin area lists the whole question bank with the number of questions per
level. Type in the search box to find questions by their text or topic, and use All / Easy /
Medium / Hard to show one level.

To delete a question, press **Delete** on its row and then **Yes, delete** to confirm (or
**Keep it** to cancel). The bank always keeps at least 30 questions and at least one question
of every level, so a delete that would break this is refused and the row says why.

**New question** opens a form for the level, topic, question text, the four answers and the
right answer; **Edit** on a row opens the same form filled in. A question with an empty field
or two equal answers is not saved: what you typed stays, the field gets a red border and the
line above the button says what is wrong. A saved question is written to the bank file right
away, and the game uses it from the next question it draws.

The game keeps its files in the `data` folder next to the jar:

| File | What is in it |
|---|---|
| `history.csv` | finished games, in the course CSV format |
| `questions.dat` | the question bank, encrypted with AES-256-GCM (40 questions at the start) |
| `admin.properties` | the admin username and a salted PBKDF2 hash of the password |

## Building

- macOS / Linux: `./build.sh`
- Windows: `build.bat`
- With Maven: `mvn package` (the jar is written to `target/Ludo_Alligator.jar`)

## Project structure

The code follows MVC, with one package per layer:

```
src/main/java/
  Model/        game state and rules, no Swing code
  View/         the window and the screens
  Controller/   Main, and the link between screens and model
src/main/resources/fonts/   fonts used by the screens (OFL license)
src/test/java/               unit tests (JUnit 5)
ci/                         jar test used by the GitHub workflow
docs/iteration1/            iteration 1 report, acceptance test, Windows/macOS test, class diagram
docs/iteration2/            iteration 2 report, design patterns, acceptance test, double-click test,
                            class diagram, scrum report
docs/iteration3/            iteration 3 report, tests document (white-box, black-box, JUnit results),
                            class diagram, scrum report
dist/Ludo_Alligator.jar     the runnable jar
```

Design patterns (SDP 6.2). In iteration 2 each student owned one pattern, explained in the
[design patterns document](docs/iteration2/iteration2_dp_Alligator.pdf): Factory (Aya), Strategy (Nour),
Observer (Lama) and Proxy (Sleeman). In iteration 3 the Hard level only needed a new board size in the
Factory and a new Strategy, surprises and computer turns reach the screens through the same Observer,
and the sound player is a Singleton.

| Pattern | Where |
|---|---|
| Observer | `GameListener`: the screens listen to `Game` |
| Strategy | `DiceStrategy`: `StandardDiceStrategy`, `BoostDiceStrategy` and `UltraBoostDiceStrategy`, one way of rolling per level |
| Factory | `BoardFactory`: builds the board for a level |
| Builder | `GameConfig.Builder`: checks the setup before a game starts |
| Command | `Move`: each move is an object the game carries out |
| Repository | `HistoryRepository` / `CsvHistoryRepository`: saved games |
| Proxy | `SessionQuestionRepository`: checks the admin session before every question bank call |
| Singleton | `Sfx`: one sound player for the whole game |

The [class diagram](docs/iteration3/classDiagram_Alligator.svg) shows every class: white for
iterations 1 and 2, light green for the classes added in iteration 3.

Iteration 3 documents: [system report](docs/iteration3/iteration3_report_Alligator.pdf),
[tests document](docs/iteration3/iteration3_tests_Alligator.pdf),
[class diagram](docs/iteration3/classDiagram_Alligator.png) and
[scrum report](docs/iteration3/iteration3_scrumReport_Alligator.xlsx).

Iteration 2 documents: [system report](docs/iteration2/iteration2_report_Alligator.pdf),
[design patterns](docs/iteration2/iteration2_dp_Alligator.pdf) and
[scrum report](docs/iteration2/iteration2_scrumReport_Alligator.xlsx).

## Testing

- Acceptance tests: [iteration 1](docs/iteration1/acceptance-test.md) (US-1 to US-6) and
  [iteration 2](docs/iteration2/acceptance-test.md) (US-7 to US-12); iteration 3 (US-13 to US-20)
  is in section 6.6 of the [iteration 3 report](docs/iteration3/iteration3_report_Alligator.pdf)
- [Jar test on Windows and macOS](docs/iteration1/jar-test-windows-macos.md): the
  [Jar check](.github/workflows/jar-check.yml) workflow runs the jar on Windows, macOS and Linux on
  every push, and checks the speed limits of the SRS (Home within 5 s, History with 10,000 games
  within 2 s, saving a game within 1 s)
- [Tests document](docs/iteration3/iteration3_tests_Alligator.pdf): white-box and black-box tests,
  and the results of each student's JUnit class
- 296 unit tests in 41 classes with JUnit 5.11 in `src/test/java`: run `mvn test` (needs Maven and JDK 17+).
  The Jar check workflow also runs them on Windows, macOS and Linux. They cover:

  | Test class | What it checks |
  |---|---|
  | `BoardFactoryTest` | Easy, Medium and Hard boards: size, rings, special squares, routes |
  | `DiceRollTest`, `DiceStrategyTest` | step, Boost and UltraBoost dice, moves of step × (N − 1), dice per level |
  | `QuestionTest` | valid questions, and which field is wrong when not |
  | `QuestionDeckTest` | random question of the right level, no repeat until a level is used up |
  | `QuestionSearchTest` | search by text or topic and the level filter |
  | `EncryptedQuestionRepositoryTest` | encrypted file, add, edit, delete and the 30-question minimum |
  | `DefaultQuestionsTest` | the 40 questions: at least 13 per level, no repeats, every course topic |
  | `AdminSessionTest` | 10-minute session and the question bank proxy |
  | `GameConfigTest` | game setup rules; all players may be computers |
  | `AllComputersTest` | games with only computer players end on every level |
  | `GamePauseTest` | pause, resume and the stopped clock |
  | `GameSimulationTest` | 100 games per level all end with a full ranking; wrong-phase actions change nothing |
  | `AdminAuthTest` | default password change, password rules, same message for both fields, 30-second lock, salted hash |
  | `DataFilesTest` | data folder next to the jar, or in the home folder when that is read-only |
  | `DoubleBlockTest`, `ThreeSixesTest`, `SurpriseTest` | Double Blocks, a third six in a row, the six surprises |
  | `ComputerPlayerTest` | the computer's choice of move, its answers and push-back target |
  | `CsvHistoryRepositoryTest` | the history file: course columns, color and computer columns, quoting, damaged rows |
  | `PlayerTest` | a player's pieces, place, computer flag and a lost turn; moving and sending back a piece |
  | `SynthTest` | the sounds made in code |
  | `SfxSampleTest` | the recorded sound files, resampling and the volume limits |
  | `SequencerTest` | the game's animations play one after the other |
  | `GuideChapterTest`, `GuideSceneTest`, `HowToPlayScreenTest` | How to play: its texts match the rules, every picture can be drawn, its keys |
  | `PasswordCheckTest` | the password rules ticked while typing agree with the model |
  | `NightRoomTest` | the soft blur of the picture behind the admin screens |
  | `AdminHomeScreenTest`, `BankStatusTest` | the admin area: greeting, session time, buttons, the Q key; the level tiles and the bank against its minimum |
  | `QuestionListScreenTest`, `QuestionEditorScreenTest` | the question bank and the question form: counts, search, delete asks twice, the marked field, the save keys |
  | `TextWrapTest`, `MotionTest`, `SecretFieldTest` | text drawn by the screens, the field shake and gliding list, the password cursor after the last dot |
  | `HistoryScreenTest` | game history: numbers on top, filter, list, 10,000 games shown in under 2 s |
  | `SettingsTest`, `LeaveDialogTest` | options kept between runs and what Low changes; when **Leave Ludo?** is asked |
  | `FinishLayoutTest` | pieces in the finish stand side by side inside their triangle |
  | `PerformanceTest` | 10,000 games and 1,000 questions read and saved within the SRS limits |

## AI assistance

This project was developed with the help of **Claude Code** (Anthropic), an AI coding agent.
We used it as a tool alongside our own work on design, code, tests and documentation; every
change was reviewed and approved by a team member through a pull request before it was merged.
