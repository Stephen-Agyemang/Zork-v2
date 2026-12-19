package com.mygroup;

import junit.framework.TestCase;

/**
 * Failure paths and rule enforcement for individual quests and systems:
 * DNA spoilage, the snake penalty, food limits, typing challenges, and the
 * stadium offer. The happy path lives in FullPlaythroughTest.
 */
public class QuestRulesTest extends TestCase {

    private GameEngine engine;
    private GameState state;

    @Override
    protected void setUp() {
        engine = new GameEngine();
        engine.createWorld();
        state = engine.getGameState();
    }

    private String cmd(String input) {
        return engine.processCommand(input);
    }

    // ---------------------------------------------------------------- DNA

    public void testDnaSpoilsIfNotDeliveredWithinThreeMoves() {
        cmd("go south");                              // Olin
        cmd("take batman-dna from pcrmachine");
        cmd("go north");                              // East College: 2 left
        cmd("go south");                              // Olin: 1 left
        String third = cmd("go north");               // 0 left -> spoiled

        assertTrue(third.contains("spoiled (-10 points)"));
        assertTrue(third.contains("fresh batch through the PCRMachine"));
        assertEquals(-10, state.getPoints());
        assertFalse(state.getInventory().hasItem("Batman-DNA"));
        assertFalse("a spoiled sample must not count as delivered", state.isDnaTaskComplete());
        assertFalse(state.isDnaTaskActive());
        assertTrue(cmd("quests").contains("[ ] DNA Delivery"));
    }

    public void testAFreshSampleCanBeDeliveredAfterSpoiling() {
        cmd("go south");                              // Olin
        cmd("take batman-dna from pcrmachine");
        cmd("go north");
        cmd("go south");
        cmd("go north");                              // spoiled
        cmd("go south");                              // back at Olin

        assertEquals("The pcrmachine contains: Batman-DNA", cmd("open pcrmachine"));
        cmd("take batman-dna from pcrmachine");
        assertTrue(cmd("go south").contains("2 moves left")); // CDI: a fresh 3-move timer
        cmd("go east");                               // Julian
        assertTrue(cmd("drop batman-dna").contains("DNA delivery complete! +15 points."));
        assertEquals(5, state.getPoints());           // -10 spoil, +15 delivery
        assertTrue(state.isDnaTaskComplete());
    }

    public void testASampleLeftBehindIsClearedWhenItSpoils() {
        cmd("go south");                              // Olin
        cmd("take batman-dna from pcrmachine");
        cmd("go south");                              // CDI
        cmd("drop batman-dna");                       // left at CDI; the timer keeps running
        cmd("go north");                              // Olin
        cmd("go south");                              // CDI: spoiled

        assertFalse("the dropped copy is gone", state.getCurrLocation().hasItem("Batman-DNA"));
        Location olin = state.getCurrLocation().getConnection("north");
        ContainerItem pcr = (ContainerItem) olin.getItem("PCRMachine");
        assertEquals("exactly one fresh sample", 1, pcr.getContainerItemNames().size());
    }

    public void testDroppingDnaAnywhereButJulianDoesNotComplete() {
        cmd("go south");                              // Olin
        cmd("take batman-dna from pcrmachine");
        cmd("go south");                              // CDI

        assertEquals("You dropped batman-dna", cmd("drop batman-dna"));
        assertFalse(state.isDnaTaskComplete());
    }

    // ------------------------------------------------------------- snakes

    public void testPullingSnakesOutOfTheBoxCostsPointsAndIsRefused() {
        goToDuck();

        String result = cmd("take snakes from treasurebox");

        assertTrue(result.contains("Danger!"));
        assertEquals(-10, state.getPoints());
        assertFalse(state.getInventory().hasItem("Snakes"));
    }

    private void goToDuck() {
        cmd("go east");                               // Roy Library
        cmd("go east");                               // dining warning
        cmd("go east");                               // The Fluttering Duck
        assertEquals("The Fluttering Duck", state.getCurrLocation().getName());
    }

    // --------------------------------------------------------------- food

    public void testFirstDiningHallIsFreeAndOnlyWarnsOnce() {
        cmd("go east");                               // Roy Library
        assertTrue(cmd("go east").contains("DINING ALERT"));
        assertEquals("Roy Library", state.getCurrLocation().getName());

        String entry = cmd("go east");
        assertTrue(entry.contains("You are now at The Fluttering Duck"));
        assertEquals(0, state.getPoints());
        assertEquals(2, state.getMoveCount());
    }

    public void testDiningHallFoodCostsACoupon() {
        goToDuck();
        assertTrue(cmd("take classic burger").contains("1 FoodCoupon spent"));
        assertTrue(cmd("status").contains("Coupons left: 2"));
    }

    public void testNoCouponsMeansNoMeal() {
        goToDuck();
        while (state.getInventory().hasItem("FoodCoupon")) state.getInventory().removeItem("FoodCoupon");

        assertTrue(cmd("take classic burger").contains("you're out"));
        assertFalse(state.getInventory().hasItem("Classic Burger"));
    }

    public void testYouCannotCarryMoreThanThreeFoods() {
        goToDuck();
        cmd("take classic burger");                   // StarterSnack + burger = 2
        cmd("take mac and cheese");                   // 3

        state.getCurrLocation().addItem(new Item("Fries", "Food", "Extra fries"));
        assertTrue(cmd("take fries").contains("more than 3 foods"));
    }

    public void testEatingResetsHungerAndCostsAMove() {
        cmd("go south");
        String result = cmd("use starterSnack");

        assertTrue(result.contains("Hunger reset!"));
        assertEquals(0, state.getHungerMoveCounter());
        assertEquals(2, state.getMoveCount());
    }

    public void testRunningOutOfFoodSlowsYouDown() {
        state.getInventory().removeItem("StarterSnack");
        String fifth = "";
        for (int i = 0; i < 5; i++) fifth = cmd(i % 2 == 0 ? "go south" : "go north");

        assertTrue(fifth.contains("starving"));
        assertEquals("5 moves plus the 2-move starvation penalty", 7, state.getMoveCount());
    }

    // ----------------------------------------------------- typing challenges

    public void testFiveUnknownCommandsTriggerAPenaltyTypingChallenge() {
        for (int i = 0; i < 4; i++) assertTrue(cmd("dance").contains("not sure what you mean"));

        String fifth = cmd("dance");

        assertTrue(fifth.contains("Typing challenge!"));
        assertTrue(state.isTypingChallengeActive());
        assertEquals(5, state.getTypingWords().length);
    }

    public void testFailedTypingAttemptsEscalateAndSkipEndsTheChallenge() {
        for (int i = 0; i < 5; i++) cmd("dance");

        assertTrue(cmd("nope").startsWith("Come on, even freshmen"));
        assertTrue(cmd("nope").startsWith("Seriously?"));
        assertTrue(cmd("go north").contains("graduate before learning to type"));
        assertTrue("commands are blocked during the challenge", state.isTypingChallengeActive());

        assertTrue(cmd("skip").contains("skipping the typing drill"));
        assertFalse(state.isTypingChallengeActive());
    }

    public void testRecoveringAfterAFailedAttempt() {
        for (int i = 0; i < 5; i++) cmd("dance");
        cmd("wrong");

        String result = cmd(String.join(" ", state.getTypingWords()));

        assertTrue(result.startsWith("Nice recovery!"));
        assertFalse(state.isTypingChallengeActive());
    }

    public void testTypingChallengeWordsAreDistinct() {
        for (int i = 0; i < 5; i++) cmd("dance");
        String[] words = state.getTypingWords();
        assertEquals(words.length, new java.util.HashSet<>(java.util.Arrays.asList(words)).size());
    }

    // ------------------------------------------------------ treadmill/stadium

    private void goToLillyAndStartTreadmill() {
        cmd("go south");                              // Olin
        cmd("go south");                              // CDI
        cmd("jump");                                  // Lilly
        assertTrue(cmd("use treadmill").startsWith("Treadmill sprint!"));
    }

    public void testSteppingOffTheTreadmillForfeitsTheQuest() {
        goToLillyAndStartTreadmill();

        assertTrue(cmd("skip").contains("You step off the treadmill"));

        assertFalse(state.isTypingChallengeActive());
        assertFalse(state.isTreadmillUsed());
        assertEquals(0, state.getPoints());
    }

    public void testTreadmillCanOnlyBeUsedOnceAndIsBoltedDown() {
        goToLillyAndStartTreadmill();
        cmd(String.join(" ", state.getTypingWords()));
        cmd("reward");

        assertEquals("You've already used the treadmill.", cmd("use treadmill"));
        assertTrue(cmd("take treadmill").contains("bolted to the floor"));
    }

    public void testTakingTheRewardDeclinesTheStadiumBonus() {
        goToLillyAndStartTreadmill();
        cmd(String.join(" ", state.getTypingWords()));

        assertTrue(cmd("go north").contains("Type 'continue'"));   // offer blocks other commands
        assertTrue(cmd("reward").contains("You take your reward"));
        assertFalse(state.isStadiumBonusOffered());
        assertFalse(state.isStadiumTaskComplete());
        assertEquals(15, state.getPoints());
    }

    public void testTreadmillOnlyWorksAtLilly() {
        assertEquals("No treadmill here.", cmd("use treadmill"));
    }

    // ------------------------------------------------------------ music

    public void testGuitarCaseNeedsAllThreePiecesBeforeTheShowIsSaved() {
        Location gcpa = state.getLillyLocation().getConnection("north");
        state.setCurrLocation(gcpa);
        state.getInventory().addItem(new Item("GlazedGuitar", "Music", "guitar"));
        state.getInventory().addItem(new Item("Microphone", "Music", "mic"));
        state.getInventory().addItem(new Item("Yin", "Music", "half"));
        state.getInventory().addItem(new Item("Yang", "Music", "half"));

        assertFalse(cmd("put glazedguitar in guitarcase").contains("Music quest complete"));
        assertFalse(cmd("put microphone in guitarcase").contains("Music quest complete"));
        assertFalse(cmd("put yin in guitarcase").contains("Music quest complete"));
        // The two halves fuse inside the case into the CompleteSheet.
        assertTrue(cmd("put yang in guitarcase").contains("Music quest complete (+20 points)"));
        assertTrue(state.isMusicTaskComplete());
    }
}
