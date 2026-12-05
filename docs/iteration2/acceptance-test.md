# Iteration 2 – Acceptance test (T2.13)

Tester: Aya Khalaila (PO)
Date: 05/12/2026
Build: `main` after PR #37 (T2.1–T2.12 merged), jar compiled for Java 17
Machine: macOS 26.6.2, OpenJDK 21.0.12; the unit tests also run on Windows and macOS in the Jar check workflow

Each user story of iteration 2 (SDP 5.2.1, US-7 to US-12) was checked against its SRS requirements.
A story passes when every check below passes. The **How** column says how each check was made:

- **Jar**: on the running game
- **Unit**: a JUnit 5 test in `src/test/java/Model` (`mvn test`, 73 tests, all pass)
- **Screen**: a check of the screen code, with the screenshot below

## US-7 – Medium board with a Boost die (P-BRD-2, 5; P-DIC-3, 4)

| # | Step | Expected | How | Result |
|---|---|---|---|---|
| 7.1 | Setup: choose **Medium** | Medium can be picked; Hard shows "not available yet" (P-SET-2) | Jar, Unit `GameConfigTest` | Pass |
| 7.2 | Look at the board | 17x17: outer ring of 64 squares around the classic 52, start squares at the outer corners (P-BRD-2) | Jar, Unit `BoardFactoryTest` | Pass |
| 7.3 | Count the special squares | 8 safe, 8 arrows, 6 question squares (2 green, 2 yellow, 2 red), 2 surprise squares (P-BRD-2) | Unit `BoardFactoryTest` | Pass |
| 7.4 | Start two games | safe, question and surprise squares are in other places, only on track squares, never on start, arrow or home squares (P-BRD-5) | Unit `BoardFactoryTest` | Pass |
| 7.5 | Follow a piece | it goes a full lap of the outer ring, steps in at its arrow, a lap of the inner ring, then its home column (P-BRD-7) | Jar, Unit `BoardFactoryTest` | Pass |
| 7.6 | Roll | step die 1–6 and Boost die 1–3, faces about equally often (P-DIC-3) | Jar, Unit `DiceStrategyTest` | Pass |
| 7.7 | Roll 5 with Boost 1 / 2 / 3 | moves 0 / 5 / 10 squares: step × (Boost − 1) (P-DIC-4) | Unit `DiceRollTest` | Pass |
| 7.8 | Roll a 6 with Boost 1 | the 6 still lets a piece out and gives another roll (P-DIC-5) | Unit `DiceRollTest` | Pass |

## US-8 – Answer a question on a question square (P-QUE-1 to 7)

| # | Step | Expected | How | Result |
|---|---|---|---|---|
| 8.1 | End a move on a "?" square | a question of the square's level opens (green easy, yellow medium, red hard) (P-QUE-1) | Jar, Unit `QuestionDeckTest` | Pass |
| 8.2 | Land on easy squares 10 times | no question repeats before all 10 easy questions were asked, then the level starts over (P-QUE-2) | Unit `QuestionDeckTest` | Pass |
| 8.3 | Look at the card | level, player, topic, question, answers A–D and a 45-second countdown, red in the last 10 seconds (P-QUE-3) | Jar, Screen | Pass |
| 8.4 | Let the time run out | counts as a wrong answer (P-QUE-3) | Jar, Unit `GameSimulationTest` | Pass |
| 8.5 | Answer | right or wrong is shown with the correct answer marked green (P-QUE-4) | Jar, Screen | Pass |
| 8.6 | Answer right / wrong | piece moves forward / back 1, 2 or 3 squares for easy, medium, hard (P-QUE-5) | Jar | Pass |
| 8.7 | Question move towards an opponent block, behind the start or past the finish | stops before the block, never behind the start, cancelled past the finish (P-QUE-6) | Jar, Unit `GameSimulationTest` (every game still ends) | Pass |
| 8.8 | Question move ends on another "?" square | no second question (P-QUE-7) | Jar | Pass |
| 8.9 | Answer with the keyboard | 1–4 or A–D answer, Space or Enter closes the result | Jar, Screen | Pass |

## US-9 – Safe admin sign-in (A-AUT-1 to 5; SEC-2; DB-5)

| # | Step | Expected | How | Result |
|---|---|---|---|---|
| 9.1 | Home → **Admin** | sign-in screen; the question bank can't be reached without it (A-AUT-1) | Jar | Pass |
| 9.2 | Sign in with admin / admin | a new password must be set first: at least 8 characters with a letter and a digit (A-AUT-2) | Jar, Unit `AdminAuthTest` | Pass |
| 9.3 | Wrong username, then wrong password | the same message: "Wrong username or password", tries left (A-AUT-3) | Jar, Unit `AdminAuthTest` | Pass |
| 9.4 | 5 wrong tries | locked for 30 seconds, even the right password is refused (A-AUT-3) | Jar, Unit `AdminAuthTest` | Pass |
| 9.5 | Leave the admin area alone for 10 minutes | signed out, sign-in screen says why (A-AUT-4) | Unit `AdminSessionTest` (test clock) | Pass |
| 9.6 | Call the question bank without a session | every call refused, reading included (A-AUT-5, Proxy) | Unit `AdminSessionTest` | Pass |
| 9.7 | Open `data/admin.properties` | only a salted PBKDF2 hash (120,000 iterations), never the password (SEC-2, DB-5) | Jar, Unit `AdminAuthTest` | Pass |

## US-10 – Add, edit, delete and search questions (A-QM-1 to 7; SEC-1, 3; DB-4)

| # | Step | Expected | How | Result |
|---|---|---|---|---|
| 10.1 | Admin → **Questions** | every question with level, topic, text and right answer; count per level on top (A-QM-1) | Jar, Screen | Pass |
| 10.2 | Type "scrum", pick **Hard** | only hard questions with "scrum" in the text or topic; "Showing X of Y" (A-QM-2) | Jar, Unit `QuestionSearchTest` | Pass |
| 10.3 | **New question**, fill every field | saved with the next id, shown in the list with "Question #31 added" (A-QM-3) | Jar, Unit `EncryptedQuestionRepositoryTest` | Pass |
| 10.4 | **Edit**, change the text and level | same id, changed in the list (A-QM-3) | Jar, Unit `EncryptedQuestionRepositoryTest` | Pass |
| 10.5 | Leave answer C empty, or make it equal to A | not saved, typed text kept, "Answer C ..." shown, field red (A-QM-4) | Jar, Unit `QuestionTest` | Pass |
| 10.6 | **Delete** | asks "Delete #N for good?"; **Keep it** deletes nothing, **Yes, delete** deletes (A-QM-5) | Jar, Screen | Pass |
| 10.7 | Delete with 30 questions, or the last of a level | refused, the row says why, nothing is asked (A-QM-6) | Jar, Unit `EncryptedQuestionRepositoryTest` | Pass |
| 10.8 | Edit a question, then draw | the next draw uses the new version, the old one never (A-QM-7) | Unit `QuestionDeckTest` | Pass |
| 10.9 | Open `data/questions.dat` in a text editor | no question text readable: AES-256-GCM (SEC-1, DB-4) | Jar, Unit `EncryptedQuestionRepositoryTest` | Pass |
| 10.10 | During a game | only the drawn question reaches the screen, never the bank (SEC-3) | code review of `QuestionDeck` | Pass |

## US-11 – See the time, pause or quit (P-CTL-1, 2)

| # | Step | Expected | How | Result |
|---|---|---|---|---|
| 11.1 | Play | the time on the board goes up every second (P-CTL-1) | Jar | Pass |
| 11.2 | Press Esc or the pause button | "Game paused", clock and question countdown stop, no roll accepted (P-CTL-2) | Jar, Unit `GamePauseTest` | Pass |
| 11.3 | **Resume** or Esc | game goes on, paused time not counted (P-CTL-1) | Jar, Unit `GamePauseTest` | Pass |
| 11.4 | **Quit game** | asks again; **Yes, quit** goes Home, **Keep playing** goes back | Jar, Screen | Pass |

## US-12 – Unit tests for every rule (MNT-2; REL-1)

| # | Step | Expected | How | Result |
|---|---|---|---|---|
| 12.1 | `mvn test` | one command runs all tests: 73 tests in 12 classes, all pass (MNT-2) | Unit | Pass |
| 12.2 | Push to GitHub | the Jar check workflow runs the tests on Windows and macOS | GitHub Actions | Pass |
| 12.3 | 100 automated games per level | all Easy and Medium games end with a full ranking (REL-1) | Unit `GameSimulationTest` | Pass |
| 12.4 | Roll twice, or answer when no question is open | refused, the game doesn't change (REL-1) | Unit `GameSimulationTest` | Pass |

## Screenshots

| Setup with Medium | Medium board | Question |
|---|---|---|
| ![](screenshots/01-setup-medium.jpg) | ![](screenshots/02-board-medium.jpg) | ![](screenshots/03-question.jpg) |

| Wrong answer | Pause | Admin sign-in |
|---|---|---|
| ![](screenshots/04-question-wrong.jpg) | ![](screenshots/05-pause.jpg) | ![](screenshots/06-admin-sign-in.jpg) |

| New password | Admin area | Question bank |
|---|---|---|
| ![](screenshots/07-new-password.jpg) | ![](screenshots/08-admin-home.jpg) | ![](screenshots/09-question-list.jpg) |

| Edit question | Delete confirmation | Invalid field |
|---|---|---|
| ![](screenshots/10-edit-question.jpg) | ![](screenshots/11-delete-confirm.jpg) | ![](screenshots/12-invalid-field.jpg) |

## Result

All six stories (US-7 to US-12) pass. Iteration 2 is accepted by the PO.

The jar opening with a double-click (T2.16, DC-3) is tested separately in
[jar-double-click.md](jar-double-click.md).
