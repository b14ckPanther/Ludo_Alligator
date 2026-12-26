<div align="center">

<img src="docs/readme/title.svg" alt="Ludo – Group Alligator. Four men, one board, one night in old Damascus." width="100%" />

A desktop Ludo game for 2 to 4 players on one computer, in Java 17 and Swing. It takes place in old Damascus:
three tables, anime scenes with voices, a question bank from the course, surprises and computer players.

[Run it](#run-it) · [How to play](#how-to-play) · [Gallery](#gallery) · [How it's built](#how-its-built) · [Testing](#testing) · [Team](#team)

[![Jar check](https://github.com/b14ckPanther/Ludo_Alligator/actions/workflows/jar-check.yml/badge.svg)](https://github.com/b14ckPanther/Ludo_Alligator/actions/workflows/jar-check.yml)

![Java](https://img.shields.io/badge/Java-17-06171B?style=flat-square)
![Swing](https://img.shields.io/badge/UI-Swing-06171B?style=flat-square)
![JavaFX](https://img.shields.io/badge/JavaFX-21_(intro_video)-06171B?style=flat-square)
![JUnit](https://img.shields.io/badge/JUnit_5-478_tests-1DB36B?style=flat-square)
![Platforms](https://img.shields.io/badge/runs_on-Windows_·_macOS_·_Linux-FFC94A?style=flat-square)

Course project for *Software Engineering and Quality Assurance in Information Systems*, University of Haifa.

</div>

---

## The game

You start with four pieces in your castle. Roll a six to bring one out, go round the board and bring all four
home before anyone else. Land on an opponent and it goes back to its castle.

Every launch opens with a short trailer (hold **Space** to skip it), then the loading screen, then the main menu.
From there you pick the players, people or computers, and one of three boards:

| | Easy | Medium | Hard |
|---|---|---|---|
| Board | 52 squares, 1 ring | 116 squares, 2 rings | 188 squares, 3 rings |
| Safe squares | 4 | 8 | 12 |
| Dice | step die | step die + Boost die (1–3) | step die + UltraBoost die (1–6) |
| A move is | the step die | step × (Boost − 1) | step × (UltraBoost − 1) |
| Questions and surprises | none | 6 questions, 2 surprises | 9 questions, 3 surprises |

**Status:** the game is complete: all three levels, three tables, questions, surprises, Double Blocks,
computer players, sound, the intro trailer, game history and the admin area for the question bank.

## Gallery

<img src="docs/readme/ludo.gif" alt="The trailer, the main menu, who starts, the three tables and the podium" width="100%" />

<table>
<tr>
<td width="50%"><img src="docs/readme/home.webp" alt="The main menu: four men walk through the gate of an old Damascus quarter" width="100%"><br><b>Home.</b> Four men, one board, one night in the old city.</td>
<td width="50%"><img src="docs/readme/setup.webp" alt="The setup screen with four seat cards, three levels and three tables" width="100%"><br><b>New game.</b> A seat per player, then the level and the table.</td>
</tr>
<tr>
<td><img src="docs/readme/who-starts.webp" alt="Four cards with a die each; Sleeman rolled the highest number" width="100%"><br><b>Who starts.</b> Everyone rolls, the highest number begins.</td>
<td><img src="docs/readme/capture.webp" alt="A capture scene in a band over the board" width="100%"><br><b>Captures.</b> The attacker talks and their piece breaks the other one.</td>
</tr>
<tr>
<td><img src="docs/readme/courtyard.webp" alt="The Courtyard table at night with glass lanterns" width="100%"><br><b>Courtyard.</b> An old courtyard at night, with lanterns of colored glass.</td>
<td><img src="docs/readme/bab-al-hara.webp" alt="The Bab al-Hara table at sunset with the alligator behind it" width="100%"><br><b>Bab al-Hara.</b> Sunset at the gate of the quarter, and the alligator is awake.</td>
</tr>
<tr>
<td><img src="docs/readme/coffeehouse.webp" alt="The Coffeehouse table with brass pots and lamps" width="100%"><br><b>Coffeehouse.</b> Brass, smoke and lamps on a Hard board.</td>
<td><img src="docs/readme/question.webp" alt="A question card over a Medium board" width="100%"><br><b>Questions.</b> Land on a ? square and answer within 45 seconds.</td>
</tr>
<tr>
<td><img src="docs/readme/loading.webp" alt="The alligator with open jaws in the loading film" width="100%"><br><b>Loading.</b> A short film while the pictures, sounds and questions load.</td>
<td><img src="docs/readme/final-fight.webp" alt="The four men in front of the chained alligator" width="100%"><br><b>The final fight.</b> Four men save the quarter before the podium is shown.</td>
</tr>
<tr>
<td><img src="docs/readme/results.webp" alt="The podium with the winner in the light" width="100%"><br><b>Results.</b> The podium, the game time, and the game saved to the history.</td>
<td><img src="docs/readme/guide.webp" alt="How to play, chapter one" width="100%"><br><b>How to play.</b> Eight short chapters, each with a moving picture.</td>
</tr>
<tr>
<td><img src="docs/readme/history.webp" alt="The list of saved games with four tiles on top" width="100%"><br><b>Game history.</b> Every finished game, with the podium and the length.</td>
<td><img src="docs/readme/questions.webp" alt="The question bank with search and a level filter" width="100%"><br><b>Question bank.</b> The admin searches, adds, edits and deletes questions.</td>
</tr>
</table>

## Run it

You need **Java 17 or newer** (`java -version` to check). Download `Ludo_Alligator.jar` from the
[Releases page](https://github.com/b14ckPanther/Ludo_Alligator/releases/latest) and **double-click it**, or from a terminal:

```
java -jar Ludo_Alligator.jar
```

From the source code: `./run.sh` on macOS and Linux, `run.bat` on Windows. They build the jar in `dist/` if it is
missing; after pulling new code, build it again with `./build.sh` or `build.bat`.

| | Minimum | Recommended |
|---|---|---|
| Operating system | Windows 10, macOS 12 or a 64-bit Linux desktop | Windows 11, macOS 14 or newer |
| Java | Java 17 (JRE or JDK) | Java 21 |
| Processor | 2 cores, 1.6 GHz | 4 cores, 2.5 GHz |
| Memory | 4 GB RAM | 8 GB RAM |
| Screen | 1280 × 720 (the window is at least 1120 × 700) | 1920 × 1080 or a Retina screen |
| Disk | 150 MB free for the jar and the `data` folder (the jar is about 103 MB) | |
| Sound | optional; without a sound device the game stays silent | speakers or headphones |

Good to know:

- **Fullscreen** on every start. **Options → Display** or **F11** (Control-Command-F on macOS) switches to a
  window for that run; the next start is fullscreen again.
- **Slower computer?** The game notices by itself in the first seconds of the main menu and lets the big
  backgrounds stand still. For even less, choose **Options → Graphics → Low**.
- **The trailer** plays on Windows, Apple Silicon Macs and Linux with video codecs installed. Anywhere it can't
  play, or with `java -Dludo.intro=false -jar Ludo_Alligator.jar`, the game goes straight to the loading screen.
- **macOS** may say a downloaded jar is from an unidentified developer: right-click it, choose **Open** and
  confirm once.
- The game keeps its files in a **`data` folder next to the jar**; if it can't write there, it uses
  `Ludo_Alligator/data` in your home folder. If the game can't start, it says why in a message window and in
  `data/error.log`. See the [double-click test](docs/iteration2/jar-double-click.md).

## How to play

1. **Play** on the Home screen opens the setup. New players can read **How to play** first: a short
   tutorial in eight chapters, each with a moving picture (arrow keys or 1–8 turn the page).
2. Choose 2, 3 or 4 players, then a name (1–16 characters, all different) and a color for each, and the board.
   Each player can be a **Person** or the **Computer**. The computer rolls, moves, answers questions and
   picks a piece to push back on its own; you can pause it like any game. All of them can be computers, to
   watch a whole game (**All computers** sets every player at once), and **Computer speed** in the game
   makes their turns Normal, Fast or Turbo. With 2 or 3 players the free seats show **Add player**.
3. **Start game** (or Enter in a name field). Everyone rolls one die and the highest number starts; tied players roll again. Then turns go clockwise: Red, Green, Yellow, Blue.

| Action | Mouse | Keyboard |
|---|---|---|
| Choose a button in the menus | point and click | arrow keys or Tab, then Space or Enter |
| Skip the trailer | | hold Space for 0.7 s |
| Roll the die | **Roll the dice** button or click the die | Space or Enter |
| Move a piece | click a glowing piece | 1–4, or the arrow keys and Enter |
| Push back a piece of an opponent (surprise) | click a glowing piece | arrow keys and Enter |
| See where a piece will land | hover over a glowing piece | arrow keys |
| Show the board key | **Board key** button | K |
| See what a square does | hover over the square | |
| Answer a question | click an answer | 1–4 or A–D |
| Close the answer result | **Continue** | Space or Enter |
| Pause, then Resume or Quit | **Pause** button (top right) | Esc; then Esc to go on, or Q and Y to quit |
| Sound effects or music on/off | **Sound** / **Music** in the pause menu | arrow keys, then Space or Enter |
| Fullscreen or window | **Options → Display** on Home | F11 (Control-Command-F on macOS) |
| Lighter graphics for a slower computer | **Options → Graphics → Low** on Home | |
| Leave the game | **Exit** on Home, or close the window; **Leave Ludo?** asks first | Enter leaves, Esc stays |
| Volume of the effects and the music | **Options → Sound** on Home, or the bars in the pause menu | left and right on a bar |
| How fast computer players play | **Normal** / **Fast** / **Turbo** under the clock | S |

### Rules

**Every board**
- A piece leaves its castle only on a six. A six also gives another roll, but a third six in a row
  is cancelled and the turn passes.
- Pieces move exactly the number rolled and need the exact number to reach the finish.
- Ending a move on a single opponent piece sends it back to its castle, except on start (#),
  safe (star) and home squares.
- The first player with all four pieces home wins. The game ends when only one player is left.
- Two pieces of one color on a square are a **Double Block** (a thick ring in their color). Other
  pieces can't land on it or pass it. If no other move is possible, a blocked piece stops on the square
  before the block. A block on a start square keeps that color's pieces in the castle.

**The three tables**

The game takes place in old Damascus. You choose the table in the setup screen or in **Options → Board**; the
rules are the same on all three, and each one has a board for Easy, Medium and Hard.

| Table | Where |
|---|---|
| Courtyard | an old courtyard at night, with lanterns of colored glass |
| Bab al-Hara | sunset at the gate of the quarter, with the alligator behind the table |
| Coffeehouse | an old coffeehouse full of brass and lamps |

**Scenes and films**

- A capture plays a short anime scene in a band over the board: the attacker talks, their piece breaks the other
  one, and the other player can't believe it. A game shows it at most three times, each with another attacker.
  Every captured piece is thrown through the air into its castle.
- The player who starts, the next person's first turn, the first six of the game and the winner have a short scene with a voice.
- The alligator hunts after the first bad surprise of a game, and the four men fight it before the podium.
- A click or Space skips a scene or a film. With Quality Low or Animations Reduced they stay out, and so does
  the moving camera.

**Questions (Medium and Hard)**
- A move that ends on a question (?) square opens a question of the square's level: green easy,
  yellow medium, red hard. There are 45 seconds to answer; no answer in time counts as wrong.
- A right answer moves the piece forward 1, 2 or 3 squares (easy, medium, hard), a wrong one back
  by the same number. After the answer the card shows the right answer.
- The question move stops before an opponent block, never goes behind the start square and is
  skipped if it would pass the finish. It can capture, but it never opens another question.

**Surprises (Medium and Hard)**
- A move that ends on a surprise (gift) square opens one surprise: straight to the finish (10%), push an
  opponent piece back half a step-die roll (10%, click the glowing piece), back to the castle (10%),
  3 squares back (30%), lose your next turn (30%) or an extra UltraBoost roll (10%, its sixes don't
  count toward three sixes).
- Surprise moves follow the question-move rules: they stop before a block and can capture, but never
  open another question or surprise.

While the game is paused the clock and the question countdown stop. **Quit game** asks once more,
then goes back to the Home screen; a game that was quit is not saved to the history.

### Sound, results and options

The dice, captures, questions, right and wrong answers, a piece reaching home and the winner are recorded
sounds inside the jar, with music for oud and drums; the climbing steps, the question ticks and the clicks are made in
code. The **Effects** and **Music** bars (under **Options → Sound** on Home and in the pause menu) start at 50%
and keep their level for the next start. Sound and music can also be turned off in the pause menu, or for a
whole run with `java -Dsound=off -jar Ludo_Alligator.jar`.

When the game ends the Results screen shows every place and the game time. The game is saved to
`data/history.csv` next to the jar, in the course CSV format; after the course columns come the color of each
place and whether it was a computer player (`yes`/`no`), and older rows without them are still read.
**Game history** on the Home screen lists all saved games, newest first: four tiles on top show the games
played, the average length, the most wins and the fastest game, and each game shows its level, length and
podium, each place in its player's color and with a robot for computer players. All / Easy / Medium / Hard
shows one level.

**Options** on the Home screen has four tabs: **Sound** (the Effects and Music bars), **Graphics**
(Quality Auto, High or Low, Animations Full or Reduced), **Board** (Courtyard, Bab al-Hara or Coffeehouse) and **Display** (Fullscreen or Windowed). Auto is
on from the first start: it counts the frames of the main menu, and on a slow computer the rooms stand still while the
scenes, the films, sparks and confetti stay. It remembers this for the next start. High is never made lighter. Low
leaves out the moving room, the frosted glass, the scenes, sparks and confetti. Sound, Graphics and Board are kept for the next start;
the game always opens fullscreen.

## Admin area

**Admin** on the Home screen opens the admin sign-in. The first time, sign in with username
`admin` and password `admin`; the game then asks for a new password (at least 8 characters,
with a letter and a digit; each rule is ticked while you type). After 5 wrong tries, sign-in is locked
for 30 seconds; the dots under the fields show the tries left.

- The admin area shows a tile per level with its number of questions, the bank against its minimum of 30
  and the time left in the session; **Q** opens the questions.
- The session ends on **Sign out** or after 10 minutes without a key press or click; the sign-in screen then
  opens again. The question bank can only be read or changed during a session.
- **Questions** lists the whole bank with the number of questions per level. Search by text or topic, and use
  All / Easy / Medium / Hard to show one level.
- **Delete** on a row, then **Yes, delete** to confirm (or **Keep it** to cancel). The bank always keeps at
  least 30 questions and at least one of every level, so a delete that would break this is refused and the
  row says why.
- **New question** opens a form for the level, topic, question text, the four answers and the right answer;
  **Edit** on a row opens the same form filled in. A question with an empty field or two equal answers is not
  saved: what you typed stays, the field gets a red border and the line above the button says what is wrong.
  A saved question is written to the database at once, and the game uses it from the next question it draws.

| File in `data/` | What is in it |
|---|---|
| `history.csv` | finished games, in the course CSV format |
| `questions.db` | the question bank: an SQLite database with a `questions` table (40 questions at the start); the question text and answers are encrypted with AES-256-GCM |
| `admin.properties` | the admin username and a salted PBKDF2 hash of the password |

## How it's built

- **MVC, one package per layer.** `Model` holds the game state and the rules and has no Swing code, `View`
  holds the window and the screens, and `Controller` connects them. A game can be played to the end without
  a window, which is how the tests play hundreds of games. `ArchitectureTest` checks these rules on the
  source code, so a class that breaks them fails the build.
- **Design patterns (SDP 6.2).** In iteration 2 each of us owned one pattern, explained in the
  [design patterns document](docs/iteration2/iteration2_dp_Alligator.pdf): Factory (Aya), Strategy (Nour),
  Observer (Lama) and Proxy (Sleeman). In iteration 3 the Hard board only needed a new board size in the
  Factory and a new Strategy, surprises and computer turns reach the screens through the same Observer, and
  the sound player is a Singleton.

  | Pattern | Where |
  |---|---|
  | Observer | `GameListener`: the screens listen to `Game` |
  | Strategy | `DiceStrategy`: `StandardDiceStrategy`, `BoostDiceStrategy` and `UltraBoostDiceStrategy`, one way of rolling per level |
  | Factory | `BoardFactory`: builds the board for a level |
  | Builder | `GameConfig.Builder`: checks the setup before a game starts |
  | Command | `Move`: each move is an object the game carries out |
  | Repository | `QuestionRepository` / `SqliteQuestionRepository`: the question bank; `HistoryRepository` / `CsvHistoryRepository`: saved games |
  | Proxy | `SessionQuestionRepository`: checks the admin session before every question bank call |
  | Singleton | `Sfx`: one sound player for the whole game |

- **The trailer, kept apart.** `View.IntroVideo` is the only class that uses JavaFX: a `JFXPanel` over the
  game window plays `video/intro.mp4` at its own 720p, and `FilmScreen` makes it as big as the window in the last
  step, so it keeps 24 frames a second on slower computers too. `SkipHint` waits for a 0.7 s Space hold (key
  repeats on Linux count as one hold). If JavaFX can't start, the video is missing or the codec is not supported,
  the game skips it and writes the reason to stderr. JavaFX for Windows, Linux and Apple Silicon is in
  `lib/javafx` and packed into the one jar.
- **No lag after loading.** Fonts, pictures, sounds and questions start loading the moment the game is launched,
  while the trailer plays. The main menu is built and drawn under the loading screen, which then fades away
  over it. The trailer, the loading screen and the game share one window, so the screen goes fullscreen once.
- **Questions in a real database.** The bank is an SQLite database, `data/questions.db`, with one row per
  question (id, level, topic, question, four answers, right answer) and checks in the table itself, so a wrong
  level or a missing answer can't be saved. Every save is one transaction. On the first start an older
  `questions.dat` is moved in, so questions added by the admin are kept.
- **Data kept safe.** The question text, the answers and the right answer are encrypted cell by cell
  (AES-256-GCM, each cell tied to its row and column, so a changed or moved cell is refused); id, level and topic
  stay plain so SQL can count and sort them. The admin password is stored as a salted PBKDF2 hash.
- **Speed limits checked on every push.** The [Jar check](.github/workflows/jar-check.yml) workflow runs the
  committed jar on Windows, macOS and Linux and checks the limits from the SRS: Home within 5 s, History with
  10,000 games within 2 s and saving a game within 1 s.

The [class diagram](docs/closure/classDiagram_Alligator.pdf) shows every class of the final game, one page for each
part. The one from [iteration 3](docs/iteration3/classDiagram_Alligator.svg) shows what was new then.

### Project structure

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

### Building

- macOS / Linux: `./build.sh`
- Windows: `build.bat`
- With Maven: `mvn package` (the jar is written to `target/Ludo_Alligator.jar`, with JavaFX for the system that builds it)

## Testing

- **521 unit tests in 80 classes** with JUnit 5.11 in `src/test/java`: run `mvn test` (needs Maven and JDK 17+).
  The Jar check workflow also runs them on Windows, macOS and Linux.
- **[Requirements and their tests](docs/requirements-tests.md):** every requirement of the SRS and how it is checked; a test keeps the table up to date.
- **[Changes to the SRS](docs/srs-changes.md):** what is different in the final game, and why.
- **More quality checks,** run by the [Quality](.github/workflows/quality.yml) and
  [Security scan](.github/workflows/codeql.yml) workflows on every pull request:
  - test coverage with JaCoCo; the build fails if the Model goes under 92% of its lines or 88% of its branches (`mvn verify`)
  - static analysis with SpotBugs (`mvn compile spotbugs:check`); the findings we left out, and why, are in `ci/spotbugs-exclude.xml`
  - mutation tests of the game rules with PIT: at least 95% of the small changes to the rules have to be noticed by a test
    (`mvn test-compile org.pitest:pitest-maven:mutationCoverage`)
  - whole games played in the real window, watching for errors and growing memory (`ci/PlayThroughTest.java`)
  - the main menu on a computer without a graphics card: at least 45 frames a second with Auto (`ci/MenuSpeedTest.java`)
  - the whole game with the mouse only, and every click answered within 0.2 seconds (`ci/MouseTest.java`)
  - GitHub's CodeQL security scan
- **Acceptance tests:** [iteration 1](docs/iteration1/acceptance-test.md) (US-1 to US-6) and
  [iteration 2](docs/iteration2/acceptance-test.md) (US-7 to US-12); iteration 3 (US-13 to US-20)
  is in section 6.6 of the [iteration 3 report](docs/iteration3/iteration3_report_Alligator.pdf).
- **[Jar test on Windows and macOS](docs/iteration1/jar-test-windows-macos.md):** now run on every push by the
  [Jar check](.github/workflows/jar-check.yml) workflow on Windows, macOS and Linux.
- **[Tests document](docs/iteration3/iteration3_tests_Alligator.pdf):** white-box and black-box tests, and the
  results of each student's JUnit class.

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

</details>

## Documents

| Iteration | Documents |
|---|---|
| Closure | [class diagram](docs/closure/classDiagram_Alligator.pdf) |
| 3 | [system report](docs/iteration3/iteration3_report_Alligator.pdf) · [tests document](docs/iteration3/iteration3_tests_Alligator.pdf) · [class diagram](docs/iteration3/classDiagram_Alligator.png) · [scrum report](docs/iteration3/iteration3_scrumReport_Alligator.xlsx) |
| 2 | [system report](docs/iteration2/iteration2_report_Alligator.pdf) · [design patterns](docs/iteration2/iteration2_dp_Alligator.pdf) · [scrum report](docs/iteration2/iteration2_scrumReport_Alligator.xlsx) · [acceptance test](docs/iteration2/acceptance-test.md) · [double-click test](docs/iteration2/jar-double-click.md) · [class diagram](docs/iteration2/classDiagram_Alligator.png) |
| 1 | [system report](docs/iteration1/iteration1_report_Alligator.pdf) · [scrum report](docs/iteration1/iteration1_scrumReport_Alligator.xlsx) · [acceptance test](docs/iteration1/acceptance-test.md) · [Windows / macOS jar test](docs/iteration1/jar-test-windows-macos.md) · [class diagram](docs/iteration1/classDiagram_Alligator.png) |

## Team

| Name | GitHub |
|------|--------|
| Nour Alden Mousa | b14ckPanther |
| Lama Zbedat | lzbedat3 |
| Aya Khalaila | Ayakhalaila |
| Sleeman Eketeh | sleemangh2-code |

## AI assistance

This project was developed with the help of **Claude Code** (Anthropic), an AI coding agent.
We used it as a tool alongside our own work on design, code, tests and documentation; every
change was reviewed and approved by a team member through a pull request before it was merged.

---

<div align="center">
<sub>University of Haifa · Software Engineering and Quality Assurance in Information Systems · 2026</sub>
</div>
