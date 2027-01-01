# Requirements and their tests

Every numbered requirement of the SRS and how it is checked: 78 in total, 74 automatic, 2 partly automatic and 2 by hand.
`RequirementsTableTest` checks that every requirement is here once and that every test named here exists.

## Game setup

| ID | Requirement | Checked | Test |
|---|---|---|---|
| P-SET-1 | Start a new game from Home | automatic | `NewGameTest.playOnHomeOpensTheSetupAndStartStartsTheGame` |
| P-SET-2 | 2 to 4 players and a level | automatic | `GameConfigTest.needsTwoToFourPlayers`<br>`GameConfigTest.everyLevelCanBeChosen` |
| P-SET-3 | A valid name and a free color for everyone | automatic | `GameConfigTest.namesTheSeatWithABadName`<br>`PlayerNameTest.anythingButLettersIsRefused`<br>`LimitTest.lettersStopAtSixteen`<br>`GameConfigTest.eachColorOnlyOnce`<br>`SetupPicturesTest.aColorTakenByAPlayerIsCrossedOutForTheOthers` |
| P-SET-4 | A wrong value is marked and the game does not start | automatic | `NewGameTest.aWrongNameIsMarkedAndTheGameDoesNotStart`<br>`SetupPicturesTest.aFieldShowsAndDropsItsErrorBorder`<br>`GameConfigTest.namesTheSeatWithABadName` |
| P-SET-5 | Turns go clockwise. Changed: the highest roll starts, not the first color | automatic | `StartRollTest.theWinnerPlaysFirstAndTheOthersFollowClockwise`<br>`GameControllerTest.theHighestRollHasTheFirstTurn` |

## Board

| ID | Requirement | Checked | Test |
|---|---|---|---|
| P-BRD-1 | Easy board | automatic | `BoardFactoryTest.easyIsTheClassicBoard` |
| P-BRD-2 | Medium board | automatic | `BoardFactoryTest.mediumAddsOneRingAround`<br>`BoardFactoryTest.specialSquaresMatchTheLevel` |
| P-BRD-3 | Hard board | automatic | `BoardFactoryTest.hardAddsASecondRingAroundMedium`<br>`BoardFactoryTest.hardStartSquaresAreOnTheOuterCorners` |
| P-BRD-4 | Start and arrow squares are fixed | automatic | `BoardFactoryTest.hardStartSquaresAreOnTheOuterCorners`<br>`BoardFactoryTest.specialSquaresMatchTheLevel` |
| P-BRD-5 | Special squares at random, only on the track | automatic | `BoardFactoryTest.specialSquaresMoveBetweenGames`<br>`BoardFactoryTest.specialSquaresAreOnlyOnTheTrack` |
| P-BRD-6 | Special squares have a symbol, not only a color | partly | `DamascusArtTest.everyKindOfSquareHasItsPicture`<br>the symbols by hand |
| P-BRD-7 | The route of every color | automatic | `BoardFactoryTest.everyColorHasARouteOfTheSameLength`<br>`BoardFactoryTest.mediumRouteGoesRoundBothRings`<br>`BoardFactoryTest.hardRouteGoesRoundAllThreeRings` |

## Turns and dice

| ID | Requirement | Checked | Test |
|---|---|---|---|
| P-DIC-1 | Whose turn it is, by name and color | automatic | `GameHelpTest.theTurnCardShowsTheNameAndTheColor` |
| P-DIC-2 | Dice roll only when the player asks | automatic | `GameControllerTest.rollingAndPickingAPieceMovesIt`<br>`GameControllerTest.theDiceOfTheGameWaitUntilTheStartIsDecided` |
| P-DIC-3 | Step, Boost and UltraBoost dice are fair | automatic | `DiceStrategyTest.eachLevelGetsItsOwnDice`<br>`DiceStrategyTest.boostDiceShowEveryFaceAboutEquallyOften`<br>`DiceStrategyTest.ultraBoostDiceShowEveryFaceAboutEquallyOften` |
| P-DIC-4 | Step x (N - 1) | automatic | `DiceRollTest.boostMovesStepTimesFaceMinusOne`<br>`DiceRollTest.ultraBoostMultipliesUpToFive` |
| P-DIC-5 | A six gives another roll | automatic | `DiceRollTest.sixCountsWhateverTheBoostShows`<br>`ThreeSixesTest.twoSixesGiveAThirdRoll` |
| P-DIC-6 | A third six is cancelled | automatic | `ThreeSixesTest.thirdSixIsCancelledAndTheTurnPasses` |
| P-DIC-7 | No legal move: the reason is shown and the turn passes | automatic | `TurnRulesTest.withAllPiecesInTheCastleTheReasonIsASix`<br>`TurnRulesTest.goingPastTheFinishIsTheReason`<br>`GameEventsTest.aRollWithoutAMoveIsToldBeforeTheNextTurn` |
| P-DIC-8 | The player picks a glowing piece and sees where it goes | automatic | `GameControllerTest.rollingAndPickingAPieceMovesIt`<br>`GameHelpTest.aPieceThatCanMoveGlowsAndShowsWhereItGoes` |

## Moves

| ID | Requirement | Checked | Test |
|---|---|---|---|
| P-MOV-1 | Out of the castle only on a six | automatic | `TurnRulesTest.withAllPiecesInTheCastleTheReasonIsASix`<br>`DoubleBlockTest.comesOutWhenTheStartIsFree` |
| P-MOV-2 | A move is exactly the value of the dice | automatic | `TurnRulesTest.onTheLastSquareBeforeItTheMultiplierStillCounts`<br>`GameEventsTest.aCaptureIsToldAfterTheMoveAndThenThePieceGoesHome` |
| P-MOV-3 | In the home column only the step die counts | automatic | `TurnRulesTest.inTheHomeColumnOnlyTheStepDieCounts` |
| P-MOV-4 | The finish needs an exact number | automatic | `TurnRulesTest.goingPastTheFinishIsTheReason` |
| P-MOV-5 | Captures | automatic | `GameEventsTest.aCaptureIsToldAfterTheMoveAndThenThePieceGoesHome`<br>`GameInvariantsTest.everyActionLeavesALegalGame` |
| P-MOV-6 | Double Block | automatic | `DoubleBlockTest.cantPassABlock`<br>`DoubleBlockTest.cantLandOnABlock` |
| P-MOV-7 | Stopping before a Double Block | automatic | `DoubleBlockTest.stopsBeforeTheBlockWhenNothingElseCanMove` |
| P-MOV-8 | No way out onto a blocked start square | automatic | `DoubleBlockTest.cantComeOutOntoABlockedStart`<br>`TurnRulesTest.aBlockOnTheStartSquareKeepsEveryoneInEvenWithASix` |

## Questions and surprises

| ID | Requirement | Checked | Test |
|---|---|---|---|
| P-QUE-1 | A question of the level of the square | automatic | `QuestionDeckTest.drawsOnlyTheAskedLevel`<br>`QuestionMoveTest.aRightAnswerMovesForwardByTheLevel` |
| P-QUE-2 | No repeats until the level is used up | automatic | `QuestionDeckTest.noRepeatUntilTheLevelIsUsedUp` |
| P-QUE-3 | 45 seconds; no answer counts as wrong | automatic | `QuestionDialogTest.theCountdownStartsAt45AndGoesDown`<br>`QuestionDialogTest.whenTheTimeIsUpItCountsAsNoAnswer`<br>`QuestionMoveTest.noAnswerInTimeCountsAsWrong` |
| P-QUE-4 | The right answer is shown | automatic | `QuestionDialogTest.afterAWrongAnswerTheRightOneIsShown` |
| P-QUE-5 | 1, 2 or 3 squares forward or back | automatic | `QuestionMoveTest.aRightAnswerMovesForwardByTheLevel`<br>`QuestionMoveTest.aWrongAnswerMovesBackByTheLevel` |
| P-QUE-6 | These moves stop before a block | automatic | `QuestionMoveTest.theMoveStopsBeforeAnOpponentsDoubleBlock`<br>`QuestionMoveTest.theMoveIsCancelledWhenTheBlockIsNext`<br>`QuestionMoveTest.theMoveNeverGoesBehindTheStartSquare` |
| P-QUE-7 | They may capture, but open nothing new | automatic | `QuestionMoveTest.theMoveCapturesALonePiece`<br>`QuestionMoveTest.theMoveNeverOpensAnotherQuestionOrSurprise` |
| P-SUR-1 | Six surprises with the odds of the brief | automatic | `SurpriseTest.oddsAreTheOnesFromTheBrief`<br>`SurpriseTest.pushAnOpponentBackHalfTheRoll`<br>`SurpriseTest.theSurpriseRollDoesNotCountTowardThreeSixes` |

## End, history and controls

| ID | Requirement | Checked | Test |
|---|---|---|---|
| P-END-1 | Four pieces home take the next place | automatic | `GameEventsTest.theLastPieceHomeEndsAGameOfTwo`<br>`GameSimulationTest.hundredGamesAllEndWithAFullRanking` |
| P-END-2 | The game ends when one player is left | automatic | `GameEventsTest.theLastPieceHomeEndsAGameOfTwo` |
| P-END-3 | Results with every place and the time | automatic | `GameControllerTest.theLastPieceHomeOpensTheResults`<br>`ResultsScreenTest.everyPlaceShowsItsPlayerAndTheTimeIsUnderIt` |
| P-END-4 | Finished games are saved, a quit game is not | automatic | `GameControllerTest.quitGoesHomeWithoutResults`<br>`CsvHistoryRepositoryTest.rowHasTheTemplateColumnsFirst`<br>`ci/PlayThroughTest` |
| P-END-5 | If saving fails, the results are still shown | automatic | `ResultsTest.aGameThatCannotBeSavedStillShowsItsResults`<br>also by hand in iteration 1, step 5.5 |
| P-HIS-1 | All games, newest first | automatic | `HistoryScreenTest.theNewestGameIsOnTop`<br>`HistoryScreenTest.everyGameHasAnAccessibleNameWithTheWinnerFirst`<br>`HistoryScreenTest.tilesAndListFollowTheFilter` |
| P-CTL-1 | The time, without pauses | automatic | `GamePauseTest.clockStopsWhilePaused`<br>`GameControllerTest.theClockOnTheScreenStopsDuringAPause` |
| P-CTL-2 | Pause, Resume and Quit | automatic | `GameControllerTest.computersPlayOnTheirOwnAndStopWhilePaused`<br>`GameControllerTest.quitGoesHomeWithoutResults` |
| P-CTL-3 | A key that explains the squares | automatic | `GameControllerTest.theKeyOfTheBoardOpensAndCloses`<br>`GameHelpTest.everySquareOfEveryLevelIsExplained` |

## Admin

| ID | Requirement | Checked | Test |
|---|---|---|---|
| A-AUT-1 | Sign-in before the admin area | automatic | `AdminControllerTest.aWrongPasswordStaysOnSignIn`<br>`AdminControllerTest.theRightPasswordOpensTheAdminAreaAndSignOutLeavesIt` |
| A-AUT-2 | The default password must be changed | automatic | `AdminControllerTest.theDefaultPasswordMustBeChangedFirst`<br>`AdminAuthTest.newPasswordRules`<br>`SafeSignInTest.passwordsEverybodyTriesFirstAreRefused` |
| A-AUT-3 | Locked for 30 seconds after 5 tries | automatic | `AdminAuthTest.lockedForThirtySecondsAfterFiveWrongTries`<br>`AdminAuthTest.messageNeverSaysWhichFieldWasWrong`<br>`SafeSignInTest.theLockGoesOnAfterANewStartAndEndsInTime` |
| A-AUT-4 | The session ends after 10 minutes | automatic | `AdminSessionTest.endsAfterTenMinutesWithoutActivity`<br>`AdminSessionTest.signOutEndsAtOnce` |
| A-AUT-5 | Nothing in the bank without a session | automatic | `AdminSessionTest.proxyRefusesEverythingWithoutASession` |
| A-QM-1 | All questions and the count per level | automatic | `QuestionListScreenTest.showsEveryQuestionAndTheCountOfEachLevel` |
| A-QM-2 | Search and filter | automatic | `QuestionSearchTest.findsTextOrTopicIgnoringCase`<br>`QuestionSearchTest.levelAndTextTogether` |
| A-QM-3 | Add and edit | automatic | `QuestionEditorScreenTest.editingShowsTheQuestionAndKeepsItsId`<br>`AdminControllerTest.aNewQuestionIsSavedAndTheListOpensAgain` |
| A-QM-4 | Only valid questions are saved | automatic | `QuestionEditorScreenTest.anEmptyFormIsNotSavedAndNamesTheFirstProblem`<br>`QuestionTest.namesTheEmptyAnswer`<br>`QuestionRulesTest.textsHaveALongestLength`<br>`QuestionRulesTest.theSameQuestionIsNotSavedTwice` |
| A-QM-5 | Delete asks again | automatic | `QuestionListScreenTest.deleteAsksAgainInsideTheRowBeforeAnythingIsDeleted` |
| A-QM-6 | Never under 30 questions, or under 10 in a level | automatic | `SqliteQuestionRepositoryTest.deleteRefusedAtThirtyQuestions`<br>`EncryptedQuestionRepositoryTest.everyLevelKeepsTenQuestions`<br>`QuestionRulesTest.movingAQuestionCantEmptyItsLevel` |
| A-QM-7 | A change counts from the next question | automatic | `QuestionDeckTest.readsTheBankAgainOnEveryDraw`<br>`SqliteQuestionRepositoryTest.newQuestionGetsTheNextIdAndIsSavedAtOnce` |

## Quality and data

| ID | Requirement | Checked | Test |
|---|---|---|---|
| PER-1 | Home within 5 seconds | automatic | `ci/JarSmokeTest`, on three systems |
| PER-2 | Quick answers to a click, a move within 3 seconds | automatic | `ResponseTimeTest.aKeyIsAnsweredOnTheScreenWithinAFifthOfASecond`<br>`ResponseTimeTest.theLongestRollIsShownWithinThreeSeconds`<br>`ResponseTimeTest.theLongestRollIsInTimeOnASlowComputer`<br>`ResponseTimeTest.straightToTheFinishIsShownWithinThreeSeconds`<br>`ci/MouseTest`: the time of every click, at most 0.2 seconds |
| PER-3 | Saving within 1 second, history within 2 | automatic | `PerformanceTest.savingAGameTakesLessThanASecondWithTenThousandGames`<br>`HistoryScreenTest.tenThousandGamesOpenAndPaintWellUnderTwoSeconds`<br>`ci/JarSmokeTest` |
| PER-4 | 1,000 questions and 10,000 games | automatic | `PerformanceTest.aBankOfAThousandQuestionsIsReadAndSavedQuickly`<br>`PerformanceTest.tenThousandGamesAreReadWellUnderTwoSeconds` |
| REL-1 | Wrong actions change nothing; 100 games per level end | automatic | `GameSimulationTest.actionsInTheWrongPhaseChangeNothing`<br>`GameSimulationTest.hundredGamesAllEndWithAFullRanking` |
| REL-2 | A damaged history row is skipped | automatic | `CsvHistoryRepositoryTest.damagedRowIsSkippedAndTheOthersAreRead`<br>`DamagedFilesTest.aDamagedHistoryIsStillReadAndCanStillBeSavedTo` |
| REL-3 | A changed question bank is not used | automatic | `SqliteQuestionRepositoryTest.aCellChangedOutsideTheGameIsRefused`<br>`AdminControllerTest.aDamagedBankIsReportedAtSignIn` |
| REL-4 | Missing files are made again | automatic | `SqliteQuestionRepositoryTest.missingDatabaseStartsWithTheStartingQuestions`<br>`ci/JarSmokeTest` |
| SEC-1 | The bank is encrypted | automatic | `SqliteQuestionRepositoryTest.questionsAndAnswersCantBeReadInTheFile` |
| SEC-2 | Only a salted hash of the password | automatic | `AdminAuthTest.onlyASaltedHashIsStored` |
| SEC-3 | The game screens get one question, not the bank | automatic | `QuestionDeckTest.drawsOnlyTheAskedLevel`<br>`ArchitectureTest.theGameScreensDoNotKnowTheQuestionBank` |
| MNT-1 | Levels and odds are kept in one place | by hand | by reading the code: the numbers of a level are only in `Difficulty`, the odds only in `Surprise`, and the screens ask them |
| MNT-2 | The rules are tested with one command | automatic | `mvn test`, in every pull request |
| POR-1 | One JAR on Windows, macOS and Linux | automatic | the Jar check workflow |
| USE-1 | A new player ends the first turn within 2 minutes | by hand | 25/12/2026: three students new to our game, each without help, in 1:00, up to 1:10 and up to 1:20 minutes |
| USE-2 | Everything works with the mouse | partly | `ci/MouseTest`: every screen and a turn with the real pointer, no key pressed<br>`QuestionDialogTest.aClickOnAnAnswerChoosesIt`<br>the rest by hand in the acceptance test |
| DB-1 | The columns of the course file | automatic | `CsvHistoryRepositoryTest.headerIsTheCourseHeaderThenTheExtraColumns`<br>`CsvHistoryRepositoryTest.rowHasTheTemplateColumnsFirst` |
| DB-2 | Colors and computers in extra columns | automatic | `CsvHistoryRepositoryTest.colorsAndComputersAreReadBack`<br>`CsvHistoryRepositoryTest.oldRowsWithoutTheExtraColumnsAreStillRead` |
| DB-3 | Commas and quotes | automatic | `CsvHistoryRepositoryTest.nameWithACommaOrAQuoteIsQuoted`<br>`CsvHistoryRepositoryTest.quotedFieldsAreSplitRight` |
| DB-4 | The table of the questions | automatic | `SqliteQuestionRepositoryTest.itIsARealSqliteTableThatSqlCanCount` |
| DB-5 | The admin account | automatic | `AdminAuthTest.onlyASaltedHashIsStored`<br>`AdminAuthTest.defaultPasswordMustBeChangedFirst` |
