# Iteration 2 – The jar opens with a double-click (T2.16)

Tester: Sleeman Eketeh (SM)
Date: 05/12/2026
Requirement: DC-3. The brief says a jar that doesn't open with a double-click fails the whole submission.

## What a double-click changes

Starting the jar with a double-click is not the same as `java -jar` in a terminal:

1. **There is no console.** On Windows the jar is started with `javaw`, on macOS by the Jar Launcher,
   so an error that stops the game is never seen.
2. **The working folder is not the jar's folder** (on macOS it is `/`).
3. **The jar can be in a folder the game can't write in**, for example a protected folder, a
   read-only USB stick or a zip opened without extracting it.

## What we changed

| Problem | Change |
|---|---|
| No console | `Main` catches any error at start-up, shows it in a message window and writes it to `data/error.log` (once per run, so a repeating error can't flood the screen) |
| Other working folder | The data folder was already found from where the jar is, not from the working folder (`DataFiles`, iteration 1) |
| Read-only folder | `DataFiles` checks that it can write next to the jar. If not, it uses `Ludo_Alligator/data` in the user's home folder, so the game still starts and saves |

## How it is tested

| Check | How | Windows | macOS |
|---|---|---|---|
| Real double-click | Copy the jar to a new folder, double-click it (macOS: `open Ludo_Alligator.jar`, which runs the Jar Launcher like Finder does) | – | Pass: window opens, `data/questions.dat` and `data/admin.properties` made next to the jar |
| Like a double-click in CI | Jar check workflow: started with no console from another folder (`javaw` on Windows, `java` from `/` on macOS), still running after 12 s, `data` made next to the jar | Pass | Pass |
| Read-only folder | Jar in a folder with no write permission, started from `/` | – | Pass: game starts, data made in `~/Ludo_Alligator/data` |
| Unit tests | `DataFilesTest`: write check, file instead of folder, fallback path, all files in one folder | Pass | Pass |

Tested on macOS 26.6.2 with OpenJDK 21.0.12. In CI the jar is tested with Temurin 17 on Windows Server and macOS.

## What the player needs

- Java 17 or newer, installed from java.com, Adoptium or a JDK package. After that, a double-click on
  `Ludo_Alligator.jar` opens the game.
- macOS: a jar downloaded from the internet may first show "cannot be opened because it is from an
  unidentified developer". Right-click the jar, choose **Open**, then **Open** again. This is needed only once.
- Windows: if a double-click opens the jar in a zip program, choose **Open with → Java(TM) Platform SE
  binary** once, or use `run.bat`.
