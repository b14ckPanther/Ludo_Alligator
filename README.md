<img src="docs/readme/hero.webp" alt="Ludo, by group Alligator. The eye of the alligator over the gate opens, four men walk out into the night. Four men, one board, one night." width="100%" />

<div align="center">

**A Ludo game for 2 to 4 players on one computer, written in Java 17 and Swing.**<br>
Three levels, three tables, anime scenes with voices, a question bank from the course, and an alligator that wakes up.

[Play this page](#this-picture-is-a-game-you-can-play) · [Fight it here](#three-questions-against-the-alligator) · [Run it](#run-it) · [What your computer needs](#what-your-computer-needs) · [The Hunt](#the-hunt-everybody-against-one) · [The code, live](#watch-the-code-while-it-runs) · [How to play](#how-to-play) · [How it's built](#how-its-built) · [Tests](#tests-and-tests-for-the-tests) · [Team](#team)

<sub>Software Engineering and Quality Assurance in Information Systems, University of Haifa</sub>

</div>

This page is a Ludo board. The red piece needs a six to leave its castle, then 56 steps to get home, and every roll takes it to the
next chapter. It keeps the rules of the game: after two sixes in a row, the next roll is never a six.

<img src="docs/readme/path-1.svg" alt="The red piece rolls a six and leaves its castle" width="100%" />

## This picture is a game you can play

**The picture below is a saved game.** Not a picture of one: the whole game is hidden in its colors. The last bit of every color
carries a bit of the game, and no color changes by more than one step of 255, so nobody can see it.

<a href="docs/readme/play-me.png?raw=true"><img src="docs/readme/play-me.png" alt="The Easy board. Every player has three pieces home and one piece left. It is Aya's turn." width="100%" /></a>

**You are Aya, the red one.** Everybody has one piece left, and everybody needs one exact number:

| Aya (you) | Nour | Lama | Sleeman |
|:---:|:---:|:---:|:---:|
| **3** | 5 | 2 | 4 |

1. Click the picture and save it. Send it as a file: an app that squeezes pictures destroys the game inside.
2. [Start the game](#run-it) and drop the picture on the main menu, or press **Ctrl+O** (**Cmd+O** on a Mac).
3. Roll.

We let the code finish this game 20,000 times. Aya came in first in 34% of them. Go and be one of those.

You can make your own: pause any game and choose **Save as a picture**.

<img src="docs/readme/path-2.svg" alt="The red piece rolls a six" width="100%" />

## Three questions against the alligator

<img src="docs/readme/bite.webp" alt="The view out of the mouth of the alligator. The jaws close." width="100%" />

In the Hunt, all players stand together against the alligator. A right answer wounds it, a wrong one lets it bite. The closer you are, the harder the
question and the bigger the wound. Against one player its life is 6, and that's what
these three rounds are worth: 1 + 2 + 3. No program, no download. **Click your answer.**

### Round 1: it's far away. Easy, worth 1 hit

You fixed a bug. What stops it from coming back?

<details>
<summary><b>A.</b> A comment that says it's fixed</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>
<details>
<summary><b>B.</b> A test that fails without the fix</summary>

> **One hit.** It turns its head and starts to walk.

### Round 2: it lies on the next side. Medium, worth 2 hits

One `if`, no `else`. How many tests do you need, at least, to go both ways?

<details>
<summary><b>A.</b> 1</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>
<details>
<summary><b>B.</b> 2</summary>

> **Two hits.** One test goes into the `if`, the other one passes by. Now it's angry, and it comes to your side.

### Round 3: you stand on its side. Hard, worth 3 hits

Every line is covered and every test is green. What do you still not know?

<details>
<summary><b>A.</b> Which lines the tests ran</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>
<details>
<summary><b>B.</b> How many tests there are</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>
<details>
<summary><b>C.</b> If a test would notice a wrong line</summary>

> **Three hits. The alligator is down.**
>
> A line can run without anybody looking at its result. That's why we change our own rules on purpose, 1,665 times, and count how often a test complains: 1,592 times, 96%.

<img src="docs/readme/final-fight.webp" alt="The four men in front of the chained alligator" width="100%" />

You won. In the real Hunt it walks, dives, breaks the board and climbs out of the window.

</details>
<details>
<summary><b>D.</b> If the code compiles</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>

</details>
<details>
<summary><b>C.</b> 3</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>
<details>
<summary><b>D.</b> 4</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>

</details>
<details>
<summary><b>C.</b> A new branch</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>
<details>
<summary><b>D.</b> A longer password</summary>

> **Snap.** It bites. One of your pieces is gone. Close this answer and try another one.

</details>

<img src="docs/readme/path-3.svg" alt="The red piece rolls a five" width="100%" />

## Three tables, three levels

Four pieces in your castle. A six brings one out, then once round the board, and all four home before anybody else. Land on an
opponent, and it goes back to its castle.

<table>
<tr>
<td width="33%"><img src="docs/readme/courtyard.webp" alt="The Courtyard table at night" width="100%"><br><b>Courtyard</b><br>Night, and lanterns of colored glass</td>
<td width="33%"><img src="docs/readme/bab-al-hara.webp" alt="The Bab al-Hara table at sunset" width="100%"><br><b>Bab al-Hara</b><br>Sunset, and somebody behind the table</td>
<td width="33%"><img src="docs/readme/coffeehouse.webp" alt="The Coffeehouse table with brass and lamps" width="100%"><br><b>Coffeehouse</b><br>Brass, smoke and lamps</td>
</tr>
</table>

| | Easy | Medium | Hard |
|---|---|---|---|
| **Board** | 52 squares, 1 ring | 116 squares, 2 rings | 188 squares, 3 rings |
| **Safe squares** | 4 | 8 | 12 |
| **Dice** | step die | step die and Boost die (1–3) | step die and UltraBoost die (1–6) |
| **A move is** | the step die | step × (Boost − 1) | step × (UltraBoost − 1) |
| **Questions, surprises** | none | 6 and 2 | 9 and 3 |

<img src="docs/readme/ludo.gif" alt="The trailer, the main menu, who starts, the three tables and the podium" width="100%" />

### Run it

You need **Java 17 or newer**. Download `Ludo_Alligator.jar` from the
[Releases page](https://github.com/b14ckPanther/Ludo_Alligator/releases/latest) and double-click it, or:

```
java -jar Ludo_Alligator.jar
```

From the source code: `./run.sh` on macOS and Linux, `run.bat` on Windows.

### What your computer needs

| | Minimum | Better |
|---|---|---|
| Operating system | Windows 10, macOS 12 or a 64-bit Linux desktop | Windows 11, macOS 14 or newer |
| Java | 17 (JRE or JDK) | 21 |
| Processor | 2 cores, 1.6 GHz | 4 cores, 2.5 GHz |
| Memory | 8 GB RAM; the game itself takes about 1 to 1.3 GB | 16 GB RAM |
| Screen | 1280 × 720 | 1920 × 1080 or a Retina screen |
| Disk | 500 MB (the jar is about 405 MB, most of it films) | |

**A weaker computer? The game sets itself up.** Graphics is on **Auto** from the first start: the game measures how fast the main menu is
really drawn, and remembers the answer for the next time. You can change it in **Options → Graphics**:

| Graphics | What you see |
|---|---|
| **Auto** (from the start) | Everything. If the computer is too slow, only the big backgrounds stand still; the scenes, the films and the game stay the same |
| **High** | Always everything, without measuring |
| **Low** | The least work: no moving backgrounds, scenes, sparks or frosted glass, and short animations |

<details>
<summary><b>If something is odd</b></summary>

- **Fullscreen** on every start. **F11** (Control-Command-F on macOS) or **Options → Display** changes to a window.
- **The trailer** plays on Windows, Apple Silicon Macs and Linux with video codecs. Hold **Space** to skip it. Where it can't play, the game
  goes straight to the loading screen; `java -Dludo.intro=false -jar Ludo_Alligator.jar` does the same.
- **macOS** may say the jar is from an unidentified developer: right-click it, choose **Open** and confirm once.
- **No sound:** `java -Dsound=off -jar Ludo_Alligator.jar`.
- The game keeps its files in a `data` folder next to the jar, or in `Ludo_Alligator/data` in your home folder if it can't write there. If it can't
  start, it says why in a window and in `data/error.log`.

</details>

<img src="docs/readme/path-4.svg" alt="The red piece rolls a six" width="100%" />

## Every color has a guardian

<img src="docs/readme/guardians.webp" alt="Red, the phoenix: a captured piece loses only half of its way. Green, the dragon: nobody can capture the piece you choose. Yellow, the fox: roll again if you don't like the number. Blue, the shark: a piece in front of you loses half of its way." width="100%" />

Every color has its own man, its own voice and its own guardian. Turn on **Powers** in a new game, and your first six brings you the power of
your guardian. You can use it once. More ways to play, all of them switches on the same screen, all of them off until you want them:

<table>
<tr>
<td width="50%"><img src="docs/readme/teams.webp" alt="Two against two" width="100%"><br><b>Teams</b><br>Red and Yellow against Green and Blue. Whoever is done plays for the partner.</td>
<td width="50%"><img src="docs/readme/duel.webp" alt="The last duel" width="100%"><br><b>The last duel</b><br>With Blitz or Powers: two players with one piece left get the same hard question. The first right answer rolls again.</td>
</tr>
</table>

**Blitz** is a short game: two pieces each and ten seconds a turn. The **computer players** have five characters: normal, the attacker, the careful one,
the runner and the clever one.

<img src="docs/readme/path-5.svg" alt="The red piece rolls a six" width="100%" />

## The Hunt: everybody against one

<img src="docs/readme/hunt.webp" alt="The Hunt: four men in front of the alligator" width="100%" />

A whole second game. One to four players, two pieces each, one alligator that lies on one side of the board.

- **It gets worse.** Wounded, it brings water over the squares. Furious, it breaks them, puts out the lanterns and walks until it finds you.
- **You can betray a friend.** Just before the bite you may push somebody else's piece into it. Once.
- **You can turn back time.** After a bite the team can undo the whole turn. Once.
- **You can be the alligator.** Bite, walk or dive, and watch the bite from inside the mouth.
- **It remembers.** The wounds of your last hunt are still there in the next one.
- **It doesn't stay in the window.** No picture here. See for yourself.

<img src="docs/readme/clock.webp" alt="A big clock over the board: turn back time" width="100%" />

<img src="docs/readme/path-6.svg" alt="The red piece rolls a five" width="100%" />

## Watch the code while it runs

Press **X** in a normal game and the board turns to glass. You see which classes work at that moment and who calls whom. Nothing is prepared: every line is
read from the call stack of the running program. This is a real capture:

<img src="docs/readme/calls.svg" alt="Nine calls: GameController.pick, Game.play, Piece.moveTo, GameScreen.pieceMoved, BoardView.animateMove, GameScreen.captured, AutoSave.phaseChanged, CaptureCutIn.play, BoardView.animateCapture" width="100%" />

<img src="docs/readme/xray.webp" alt="The X-ray in the game" width="100%" />

Then we let the same rules play **a thousand games**. Every square is one whole game, in the color of its winner:

<img src="docs/readme/thousand.svg" alt="A thousand games: red won 275, green 261, yellow 257 and blue 207. None broke and none got stuck." width="100%" />

You can watch it in the game: **Ctrl+J** (**Cmd+J** on a Mac), then **T**. And a few things nobody expects from a Ludo game:

<table>
<tr>
<td width="33%"><img src="docs/readme/throw.webp" alt="A die in the air over the board" width="100%"><br><b>Throw the dice</b><br>Take them with the mouse and throw them on the board.</td>
<td width="33%"><img src="docs/readme/old-look.webp" alt="The board of today turns to dust" width="100%"><br><b>Go back in time</b><br>Press L, and the same game has the look of iteration 3.</td>
<td width="33%"><img src="docs/readme/storm.webp" alt="A thunderstorm over the board" width="100%"><br><b>Weather</b><br>Rain, thunder, snow or a sandstorm over the table.</td>
</tr>
</table>

<table>
<tr>
<td width="50%"><img src="docs/readme/manga.webp" alt="A page of manga drawn from a real game" width="100%"></td>
<td width="50%"><h3>Your game becomes a manga</h3>When the game is over, press <b>Manga page</b>.<br><br>The game remembers your first six, the capture that hurt the most, the hardest question you got right and who won. It draws them as a page that you can save.<br><br>Nothing on it is made up. This one is from a game of 28/12/2026, played in Hebrew. The page speaks the language of your game.</td>
</tr>
</table>

<img src="docs/readme/path-7.svg" alt="The red piece rolls a six" width="100%" />

## How to play

Press **H** anywhere in the game to see all the keys. **How to play** in the main menu explains the game in eight short chapters, and **Three-minute tour**
shows the best moments.

| Key | What it does |
|---|---|
| **Space** | roll, go on, skip a scene |
| **1–4** or the arrows and **Enter** | choose a piece |
| **A–D** or **1–4** | answer a question |
| **P** · **T** | the power of your guardian · turn back time in the Hunt |
| **X** · **L** | the X-ray · the look of iteration 3 |
| **K** · **S** | board key or game log · speed of the computer players |
| **Esc** | pause and go on |
| **H** | all the keys |
| **Ctrl+J** · **Ctrl+O** | show a moment · open a saved picture (**Cmd** on a Mac) |
| **F11** | fullscreen or window |

The whole game can be played with the mouse only, or without a mouse.

<details>
<summary><b>The rules of every board</b></summary>

- A piece leaves its castle only on a six. A six gives another roll, but a third six in a row is cancelled and the turn passes.
- Pieces move exactly the number rolled and need the exact number to reach the finish.
- Ending a move on a single opponent piece sends it back to its castle, except on start (#), safe (star) and home squares.
- Two pieces of one color on a square are a **Double Block**. Other pieces can't land on it or pass it. If no other move is possible, a blocked piece
  stops on the square before the block. A block on a start square keeps that color's pieces in the castle.
- Everyone rolls one die to see who starts; tied players roll again. Then turns go clockwise: Red, Green, Yellow, Blue.
- The first player with all four pieces home wins. The game ends when only one player is left.

</details>

<details>
<summary><b>Questions and surprises (Medium and Hard)</b></summary>

- A **question (?)** square asks a question of its level: green easy, yellow medium, red hard. You have 45 seconds; no answer counts as wrong.
- A right answer moves the piece forward 1, 2 or 3 squares (easy, medium, hard), a wrong one back by the same number.
- That move stops before an opponent block, never goes behind the start square and is skipped if it would pass the finish. It can capture, but it never opens
  another question.
- A **surprise (gift)** square opens one of six: straight to the finish (10%), push an opponent piece back half a step-die roll (10%), back to the castle (10%),
  3 squares back (30%), lose your next turn (30%), or an extra UltraBoost roll (10%, its sixes don't count toward three sixes).
- Surprise moves follow the rules of question moves, and never open another question or surprise.

</details>

<details>
<summary><b>Options, saving and history</b></summary>

- **Languages:** English, Hebrew and Arabic. In Hebrew and Arabic the whole screen turns round. The voices stay Japanese, with subtitles.
- **For everybody:** three text sizes, high contrast, and a shape on every piece (diamond, ring, triangle, square) for people who can't tell the colors apart.
- **Time:** an optional turn timer of 15, 30 or 60 seconds. When it runs out, the computer plays that one turn for you.
- **Scenes:** choose which films, scenes and camera moves you want. A click or Space skips every one of them.
- **Saving:** a running game is saved by itself. **Continue** in the main menu goes on from the same move.
- **History:** every finished game is saved to `data/history.csv` in the course CSV format, and **Game history** shows them with the podium and the length.

</details>

<details>
<summary><b>The admin area</b></summary>

**Admin** in the main menu opens the sign-in. The first time, sign in with username `admin` and password `admin`; the game then asks for a new password (at least
8 characters, with a letter and a digit). After 5 wrong tries the sign-in is locked for 30 seconds, and a session ends after 10 minutes without a key or click.

The admin searches, adds, edits and deletes questions. The bank always keeps at least 30 questions and at least one of every level, so a delete that would
break this is refused and the row says why.

| File in `data/` | What is in it |
|---|---|
| `history.csv` | finished games, in the course CSV format |
| `questions.db` | the question bank, an SQLite database with 40 questions at the start; texts and answers are encrypted with AES-256-GCM |
| `admin.properties` | the admin username and a salted PBKDF2 hash of the password |
| `saved-game.db` | the game that is waiting for **Continue** |
| `hunt-scars.properties` | what the alligator remembers |

</details>

<img src="docs/readme/path-8.svg" alt="The red piece rolls a six" width="100%" />

## How it's built

**MVC, one package per layer.** `Model` holds the rules and knows nothing about windows, `View` shows them, `Controller` connects the two. A game can be played to
the end without a window: that's how the thousand games run. `ArchitectureTest` reads the source code and fails the build if a class breaks these rules.

```mermaid
flowchart LR
    C["<b>Controller</b><br>a click becomes a move"] -->|calls| M["<b>Model</b><br>rules, dice, board, questions"]
    C -->|opens screens| V["<b>View</b><br>board, scenes, sound"]
    M -.->|"events (Observer)"| V
    M -.->|"events (Observer)"| C
    M --> D[("SQLite and CSV")]
```

| Pattern | Where |
|---|---|
| Observer | `GameListener`: the screens listen to `Game` |
| Strategy | `DiceStrategy`: one way of rolling per level; `MoveStrategy`: one way of thinking per kind of computer player |
| Factory | `BoardFactory`: builds the board for a level |
| Builder | `GameConfig.Builder`: checks the setup before a game starts |
| Command | `Move`: each move is an object the game carries out |
| Repository | `QuestionRepository` / `SqliteQuestionRepository`: the question bank; `HistoryRepository` / `CsvHistoryRepository`: saved games |
| Proxy | `SessionQuestionRepository`: checks the admin session before every question bank call |
| Singleton | `Sfx`: one sound player for the whole game |

In iteration 2 each of us owned one pattern: Factory (Aya), Strategy (Nour), Observer (Lama) and Proxy (Sleeman). The
[design patterns document](docs/iteration2/iteration2_dp_Alligator.pdf) explains them, and the [class diagram](docs/closure/classDiagram_Alligator.pdf) shows every class.

<details>
<summary><b>Four decisions we would make again</b></summary>

- **The trailer is kept apart.** `View.IntroVideo` is the only class that uses JavaFX. If it can't start, the game skips the trailer and goes on.
- **No waiting after loading.** Pictures, sounds and questions load while the trailer plays, and the main menu is drawn under the loading screen.
- **Questions live in a real database.** Every save is one transaction, and the table itself refuses a wrong level or a missing answer. Each encrypted cell is
  tied to its row and column, so a changed or moved cell is noticed.
- **Draw it once.** On a Mac every small light was a job of its own for the graphics card, thousands a second. Now they go together. In our measurements a Hard game with four
  computer players went from 72–96% of one processor core to 45–53%, with the same picture.

</details>

<details>
<summary><b>The folders, and how to build it</b></summary>

```
src/main/java/
  Model/        game state and rules, no Swing code
  View/         the window and the screens (IntroVideo is the only JavaFX class)
  Controller/   Main, and the link between screens and model
src/main/resources/
  fonts/        fonts used by the screens (OFL license)
  damascus/     the three tables, the pieces, the faces of the scenes and the films
  images/       the app icon
  sounds/       recorded sounds and the music theme
  video/        intro.mp4, the trailer
src/test/java/  unit tests (JUnit 5)
lib/javafx/     JavaFX 21 for Windows, Linux and Apple Silicon (intro only)
lib/sqlite/     SQLite JDBC driver for the question database (packed into the jar)
art/damascus/   the Blender scenes and scripts that make the Damascus pictures
assets/icons/   the app icon as .ico and .icns
ci/             jar test used by the GitHub workflow
docs/           the documents of each iteration, and the pictures in this README
dist/           the runnable jar, made by the build scripts (not in git)
```

- macOS and Linux: `./build.sh`
- Windows: `build.bat`
- With Maven: `mvn package` (the jar is written to `target/Ludo_Alligator.jar`, with JavaFX for the system that builds it)

</details>

<img src="docs/readme/path-9.svg" alt="The red piece rolls a five" width="100%" />

## Tests, and tests for the tests

| **1,050** | **96%** | **1,000** | **0** |
|:---:|:---:|:---:|:---:|
| unit tests in 166 classes | of 1,665 mistakes we put into the rules were noticed | whole games in one go, none broke | open SpotBugs findings |

- **`mvn test`** runs the unit tests, **`mvn verify`** also checks the coverage: at least 92% of the lines and 88% of the branches of the Model.
- **Mutation tests** with PIT change the rules on purpose and check that a test notices. The limit is 95%.
- **Whole games in the real window** look for errors and growing memory (`ci/PlayThroughTest.java`).
- **The whole game with the mouse only**, every click answered within 0.2 seconds (`ci/MouseTest.java`).
- **A computer without a graphics card** still gets at least 45 frames a second in the main menu (`ci/MenuSpeedTest.java`).
- **Thousands of damaged files** are fed to the game, and it never stops because of one (`DamagedFilesTest`).
- The workflows [Jar check](.github/workflows/jar-check.yml), [Quality](.github/workflows/quality.yml) and [Security scan](.github/workflows/codeql.yml) are set up for
  every pull request.

[Every requirement and its test](docs/requirements-tests.md) · [What changed since the SRS](docs/srs-changes.md) · [Tests document](docs/iteration3/iteration3_tests_Alligator.pdf)

<details>
<summary><b>What the unit tests check</b></summary>

| Test class | What it checks |
|---|---|
| `BoardFactoryTest` | Easy, Medium and Hard boards: size, rings, special squares, routes |
| `DiceRollTest`, `DiceStrategyTest` | step, Boost and UltraBoost dice, moves of step × (N − 1), dice per level |
| `QuestionTest` | valid questions, and which field is wrong when not |
| `QuestionDeckTest` | random question of the right level, no repeat until a level is used up |
| `QuestionSearchTest` | search by text or topic and the level filter |
| `SqliteQuestionRepositoryTest` | the SQLite table and its checks, encrypted cells, a changed cell refused, moving the old file in, add, edit, delete and the 30-question minimum |
| `EncryptedQuestionRepositoryTest` | the encrypted file of earlier versions, read once to move its questions into the database |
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
| `StartRollTest`, `StartRollCardTest` | who starts: the highest roll, only tied players roll again, a fair chance for everyone; the die lands on its number |
| `ProjectionTest`, `CameraTest`, `DamascusArtTest` | the tables: squares and mouse at an angle, the camera, a board of every size and every picture is there |
| `CaptureCutInTest` | the capture scene: faces, sounds and pictures for every pair, every breaking piece lies inside the scene, skipping goes on with the game once, at most three scenes in a game |
| `LineCutInTest`, `FilmSceneTest`, `MovieTest` | the short scenes and the films: every voice, picture and sound is there, skipping, a missing film |
| `SurpriseCardTest`, `SplashScreenTest` | a surprise a computer closes early; Space and the window keys in the loading film |
| `StillFrameTest` | a picture that stands still is drawn once and then copied, and drawn again when the size or the screen changes |
| `DamascusGateTest`, `ResultsScreenTest` | the four men at the gate, the podium in a small window, the light on the winner, every name and the game time |
| `SynthTest` | the sounds made in code |
| `SfxSampleTest` | the recorded sound files, resampling and the volume limits |
| `TurnRulesTest` | the home column, why no piece can move, and extra rolls |
| `QuestionMoveTest`, `GameEventsTest` | where a piece goes after an answer, and what the screens are told, in which order |
| `GameInvariantsTest` | 120 random games: after every action all the pieces, places and choices are still legal |
| `DamagedFilesTest` | thousands of randomly damaged history, question and account files: the game never stops because of one |
| `AdminControllerTest` | the way through the admin screens, also when the bank can't be read or written |
| `NewGameTest` | from Play on Home to a new game; a wrong name is marked and nothing starts |
| `GameHelpTest` | whose turn it is, the glow of a piece and the square it goes to, the explanation of every square |
| `QuestionDialogTest` | the 45 seconds, no answer in time, and the right answer after a wrong one |
| `SequencerTest` | the game's animations play one after the other |
| `GuideChapterTest`, `GuideSceneTest`, `HowToPlayScreenTest` | How to play: its texts match the rules, every picture can be drawn, its keys |
| `PasswordCheckTest` | the password rules ticked while typing agree with the model |
| `NightRoomTest` | the soft blur of the picture behind the admin screens |
| `AdminHomeScreenTest`, `BankStatusTest` | the admin area: greeting, session time, buttons, the Q key; the level tiles and the bank against its minimum |
| `QuestionListScreenTest`, `QuestionEditorScreenTest` | the question bank and the question form: counts, search, delete asks twice, the marked field, the save keys |
| `TextWrapTest`, `MotionTest`, `SecretFieldTest` | text drawn by the screens, the field shake and gliding list, the password cursor after the last dot |
| `HistoryScreenTest` | game history: newest game first, numbers on top, filter, list, 10,000 games shown in under 2 s |
| `AutoGraphicsTest` | when Auto counts a computer as slow, what stands still then, and that it is remembered |
| `SettingsTest`, `LeaveDialogTest` | options kept between runs and what Low changes; when **Leave Ludo?** is asked |
| `FinishLayoutTest` | pieces in the finish stand side by side inside their triangle |
| `PerformanceTest` | 10,000 games and 1,000 questions read and saved within the SRS limits |
| `ArchitectureTest` | the MVC rules: Model uses no View, Controller, Swing or AWT; View never calls the Controller; the game screens don't know the question bank; every class is in one of the three packages |
| `HuntTest`, `HuntTeamTest`, `HuntEventsTest`, `AlligatorPlayerTest` | the Hunt: wounds, bites, the stages of the board, a player as the alligator |
| `BetrayalTest`, `TurnBackTest`, `ScarStoreTest` | pushing a friend into the bite, undoing a turn, the scars that stay |
| `PowersTest`, `TeamsTest`, `BlitzTest`, `LastDuelTest`, `BotStyleTest` | the extras of a normal game, and that a game without them follows the normal rules |
| `SavedGameTest`, `AutoSaveTest`, `HiddenGameTest`, `GamePictureTest`, `PictureGameTest` | going on with a saved game, and the game inside a picture |
| `TraceTest`, `XrayTest`, `ThousandGamesTest`, `GameStoryTest`, `MangaScreenTest` | the X-ray, the thousand games and the manga page |
| `WordsTest`, `ContrastTest`, `OptionsFitTest`, `ArrowKeysTest` | three languages, contrast, text sizes, the game without a mouse |
| `RequirementsTableTest` | the table of requirements names tests that really exist |

</details>

<img src="docs/readme/path-10.svg" alt="The red piece rolls a six" width="100%" />

## Documents

| Iteration | Documents |
|---|---|
| Closure | [class diagram](docs/closure/classDiagram_Alligator.pdf) |
| 3 | [system report](docs/iteration3/iteration3_report_Alligator.pdf) · [tests document](docs/iteration3/iteration3_tests_Alligator.pdf) · [class diagram](docs/iteration3/classDiagram_Alligator.png) · [scrum report](docs/iteration3/iteration3_scrumReport_Alligator.xlsx) |
| 2 | [system report](docs/iteration2/iteration2_report_Alligator.pdf) · [design patterns](docs/iteration2/iteration2_dp_Alligator.pdf) · [scrum report](docs/iteration2/iteration2_scrumReport_Alligator.xlsx) · [acceptance test](docs/iteration2/acceptance-test.md) · [double-click test](docs/iteration2/jar-double-click.md) · [class diagram](docs/iteration2/classDiagram_Alligator.png) |
| 1 | [system report](docs/iteration1/iteration1_report_Alligator.pdf) · [scrum report](docs/iteration1/iteration1_scrumReport_Alligator.xlsx) · [acceptance test](docs/iteration1/acceptance-test.md) · [Windows / macOS jar test](docs/iteration1/jar-test-windows-macos.md) · [class diagram](docs/iteration1/classDiagram_Alligator.png) |

<details>
<summary><b>More pictures</b></summary>

<table>
<tr>
<td width="33%"><img src="docs/readme/home.webp" alt="The main menu" width="100%"><br>The main menu</td>
<td width="33%"><img src="docs/readme/setup.webp" alt="A new game" width="100%"><br>A new game</td>
<td width="33%"><img src="docs/readme/who-starts.webp" alt="Who starts" width="100%"><br>Who starts</td>
</tr>
<tr>
<td width="33%"><img src="docs/readme/capture.webp" alt="A capture" width="100%"><br>A capture</td>
<td width="33%"><img src="docs/readme/question.webp" alt="A question" width="100%"><br>A question</td>
<td width="33%"><img src="docs/readme/results.webp" alt="The podium" width="100%"><br>The podium</td>
</tr>
<tr>
<td width="33%"><img src="docs/readme/guide.webp" alt="How to play, in eight chapters" width="100%"><br>How to play, in eight chapters</td>
<td width="33%"><img src="docs/readme/history.webp" alt="Game history" width="100%"><br>Game history</td>
<td width="33%"><img src="docs/readme/questions.webp" alt="The question bank" width="100%"><br>The question bank</td>
</tr>
</table>

</details>

<img src="docs/readme/path-11.svg" alt="The red piece rolls a five and is home" width="100%" />

## Team

| | | |
|---|---|---|
| **Aya Khalaila** | Red | [Ayakhalaila](https://github.com/Ayakhalaila) |
| **Nour Alden Mousa** | Green | [b14ckPanther](https://github.com/b14ckPanther) |
| **Lama Zbedat** | Yellow | [lzbedat3](https://github.com/lzbedat3) |
| **Sleeman Eketeh** | Blue | [sleemangh2-code](https://github.com/sleemangh2-code) |

## AI assistance

This project was developed with the help of **Claude Code** (Anthropic), an AI coding agent. We used it as a tool alongside our own work on design, code, tests and
documentation; every change was reviewed and approved by a team member through a pull request before it was merged. The boards, pieces and guardians were made
with Blender, the films and voices with ElevenLabs.

<img src="docs/readme/end.webp" alt="The alligator sleeps in front of the gate, next to four lanterns: red, green, yellow and blue. You made it home. The quarter sleeps, the board is still on the table." width="100%" />
