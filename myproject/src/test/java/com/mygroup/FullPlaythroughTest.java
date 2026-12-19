package com.mygroup;

import junit.framework.TestCase;

/**
 * End-to-end playthrough: drives a single GameEngine through every core quest
 * plus the stadium bonus, exactly as a player would type it, and checks each
 * reward, the finale banner, and the end-of-run summary.
 *
 * If a world/route change breaks the critical path, this is the test that fails.
 */
public class FullPlaythroughTest extends TestCase {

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

    /** Types back the words the active typing challenge asked for. */
    private String beatTypingChallenge() {
        assertTrue("expected an active typing challenge", state.isTypingChallengeActive());
        return cmd(String.join(" ", state.getTypingWords()));
    }

    private void assertAt(String locationName) {
        assertEquals(locationName, state.getCurrLocation().getName());
    }

    public void testCompletePlaythroughEarnsEveryQuestAndTheMaxScore() {
        assertAt("East College");

        // --- Phone at CDI: Sasha's call spawns the GlazedGuitar at Lilly ---
        cmd("go south");                                   // Olin
        cmd("go south");                                   // CDI
        assertTrue(cmd("take phone").contains("Sasha"));
        assertTrue(state.isSashaCalled());
        assertTrue(state.getLillyLocation().hasItem("GlazedGuitar"));

        // --- Julian: MacBook + AncientArtifact ---
        cmd("go east");                                    // Julian
        cmd("take macbook");
        assertTrue(cmd("take ancientartifact from displaycase").contains("You took"));

        // --- Lilly: guitar, treadmill sprint, then the stadium bonus ---
        cmd("go east");                                    // Lilly
        cmd("take glazedguitar");
        assertTrue(cmd("use treadmill").startsWith("Treadmill sprint!"));
        String treadmill = beatTypingChallenge();
        assertTrue(treadmill.contains("+15 points"));
        assertTrue(state.isTreadmillUsed());
        assertTrue(state.isStadiumBonusOffered());

        assertTrue(cmd("continue").startsWith("Final sprint for the Monon Bell!"));
        String stadium = beatTypingChallenge();
        assertTrue(stadium.contains("The Tigers win!"));
        assertTrue(state.isStadiumTaskComplete());
        assertAt("Stadium");
        assertTrue(state.getInventory().hasItem("Football"));
        cmd("jump");                                       // back to Lilly
        assertAt("Lilly Building");

        // --- Hoover (first dining hall): warning, then entry; salmon + mic ---
        cmd("go north");                                   // GCPA
        assertTrue(cmd("go west").contains("DINING ALERT"));
        assertAt("GCPA");
        cmd("go west");                                    // Hoover
        assertAt("Hoover");
        cmd("take microphone");
        cmd("take endangeredsalmon");

        // --- Olin: salmon to the aquarium, then the timed DNA run to Julian ---
        cmd("go west");                                    // Olin
        assertTrue(cmd("put endangeredsalmon in aquarium").contains("+12 points"));
        cmd("take batman-dna from pcrmachine");
        assertTrue(state.isDnaCountdownRunning());
        assertTrue(cmd("go south").contains("2 moves left"));   // CDI
        assertTrue(cmd("go east").contains("Hurry!"));          // Julian
        assertTrue(cmd("drop batman-dna").contains("DNA delivery complete! +15 points."));

        // --- Dorms: Yin + Yang combine into the CompleteSheet ---
        cmd("go east");                                    // Lilly
        cmd("go north");                                   // GCPA
        cmd("go north");                                   // Union Building
        cmd("cross");                                      // Mason Hall
        cmd("go south");                                   // Reese Hall
        cmd("take yin");
        cmd("go east");                                    // Humbert Hall
        cmd("take yang");
        assertTrue(state.getInventory().hasItem("CompleteSheet"));
        assertFalse(state.getInventory().hasItem("Yin"));

        // --- Admin: return the MacBook ---
        cmd("go west");                                    // Reese
        cmd("go north");                                   // Mason
        cmd("jump");                                       // Administration Building
        assertTrue(cmd("put macbook in macbookcase").contains("+7 points"));

        // --- The Duck (second dining hall): penalty applies only after confirming ---
        assertTrue(cmd("go south").contains("SECOND dining location"));
        int pointsBeforePenalty = state.getPoints();
        assertTrue(cmd("go south").contains("+10 moves, -25 points"));
        assertEquals(pointsBeforePenalty - 25, state.getPoints());
        assertTrue(cmd("take treasurebox").contains("sealed TreasureBox"));

        // --- East College: artifact back on the HistoryWall ---
        cmd("go west");                                    // Roy Library
        cmd("go west");                                    // East College
        assertTrue(cmd("put ancientartifact in historywall").contains("+13 points"));

        // --- Olin: snakes into the SafeBox ---
        cmd("go south");                                   // Olin
        assertTrue(cmd("put treasurebox in safebox").contains("+10 points"));

        // --- GCPA: assemble the show; the last piece triggers the finale ---
        cmd("go east");                                    // Hoover (already visited, no warning)
        cmd("go east");                                    // GCPA
        cmd("put glazedguitar in guitarcase");
        cmd("put microphone in guitarcase");
        String finale = cmd("put completesheet in guitarcase");
        assertTrue(finale.contains("Music quest complete (+20 points)"));
        assertTrue(finale.contains("ADVENTURE COMPLETE"));
        assertTrue(state.allCoreQuestsDone());
        assertTrue(cmd("quests").contains("7 / 7 core missions complete"));

        // 15 + 25 + 12 + 15 + 7 - 25 + 13 + 10 + 20 quest/bonus points, +10 finale
        assertEquals(102, state.getPoints());
        assertTrue("route should stay under the 70-move efficiency threshold, was "
                + state.getMoveCount(), state.getMoveCount() < 70);

        // --- quit: efficiency (+10) and dangerous-route (+50) bonuses, top rank ---
        String summary = cmd("quit");
        assertTrue(summary.contains("EFFICIENCY BONUS"));
        assertTrue(summary.contains("DANGEROUS RISK BONUS"));
        assertTrue(summary.contains("SECRET ACHIEVEMENT UNLOCKED"));
        assertTrue(summary.contains("CAMPUS LEGEND"));
        assertTrue(summary.contains("Stadium Sprint (Bonus): ✓ Complete"));
        assertEquals(162, state.getPoints());
        assertTrue(state.isFinaleShown());
    }
}
