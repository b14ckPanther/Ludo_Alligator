# Changes to the SRS

The SRS we handed in (Assignment 2, version 1.0) stays as it was. This page lists what is different in the final game, and why.
Everything that is not listed here is still as written. The requirement IDs did not change, so
[the requirements table](requirements-tests.md) fits both.

## Changed

| SRS | It said | Now | Why |
|---|---|---|---|
| P-SET-5 | The first color in play starts | Everyone rolls and the highest number starts; a tie is rolled again. The turns still go clockwise | It is fairer than always starting with Red |
| 2.1.4 | No third-party library is needed at run time | The jar contains two: SQLite for the questions and JavaFX for the opening film. The user still installs only Java | The questions are in a real database, and Swing can't play a film |
| 2.1.6 | At most 512 MB of memory and 50 MB of disk | About 1 GB of memory in a Hard game with four players, and about 412 MB of disk. We recommend a computer with 8 GB. The game without its films, pictures and sound is about 17 MB, so it stays under the 50 MB we planned. The rest is media, so everything works offline | The 512 MB was an estimate from before the 3D boards, films and voices |
| 2.1.7 | Data is loaded at start-up | The questions are read again for every question | A change by the administrator counts from the next question (A-QM-7) |
| 2.1.8 | The data folder is next to the application | The same, but if that folder can't be written, it is `Ludo_Alligator/data` in the user's home folder | The game also starts from a protected folder |
| DB-4 | The questions are stored encrypted | They are in an SQLite database, one row for each question, with the text and the answers encrypted | One question can be changed without writing the whole bank again |
| POR-1 | The same JAR runs unchanged on Windows, macOS and Linux | The same, but on a Mac with an Intel processor the opening film is skipped | The jar has no JavaFX for these Macs; the game itself does not need it |

## Added

| Where in the SRS | What was added |
|---|---|
| P-SET-3 | A name can only have letters, with a space, a hyphen or an apostrophe between them. The names the game gives, like "Player 2", are the only ones with a number. Keys pressed at random are refused too. The field stops at 16 characters while typing |
| A-QM-4 | A topic can have at most 40 characters, a question 160 and an answer 80. Signs alone are not a question, and the same question can't be in the bank twice |
| A-QM-6 | Every level keeps at least 10 questions, not only one. Moving a question to another level follows the same rule as deleting it |
| P-SET-2, P-SET-3 | Every seat can be a person or a computer player, also all of them |
| 3.1.1, setup | Three boards to choose from. The rules are the same on all of them |
| 3.1.1, new screen | Options: sound, graphics, board and window, and an option for fewer animations |
| P-CTL-3 | How to play: a guide with chapters, from the Home screen. The board key in the game is still there |
| 3.1.1, game | A piece can also be chosen with the arrow keys and Enter |
| PER-2 | Automatic graphics: on a slow computer the game draws less, so it stays smooth |
| A-AUT-2 | A new password that is easy to guess, like `password1`, is refused |
| A-AUT-2 | A password can have at most 64 characters |
| A-AUT-3 | The 30 seconds also count when the game is closed and opened again |
| 2.6, saving a game | It was left for a future version. Now a running game is saved by itself, and Continue on the Home screen goes on from the same move |
| 2.6, Hebrew interface | It was left for a future version. Now the game is in English, Hebrew and Arabic |
| 3.1.1, setup | Extras for a normal game: powers, Blitz, teams of two, a turn timer and five characters for the computer players. All of them are off at first, and then the rules are the ones in the SRS |
| 3.1.1, new screen | The Hunt: a second game, where everybody plays against one alligator |
| 3.1.1, Options | Three text sizes and high contrast |

## Not changed

Online play, player profiles, more than one administrator and importing questions from files are still left for a
future version (2.6).
