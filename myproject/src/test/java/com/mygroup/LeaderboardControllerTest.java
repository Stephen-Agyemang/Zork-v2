package com.mygroup;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import junit.framework.TestCase;
import org.springframework.http.ResponseEntity;

/**
 * Leaderboard rules: session-bound saves, the ended-run / mission gates, profanity
 * filtering, best-score-per-callsign upserts, and the global vs DePauw boards.
 *
 * Uses an in-memory ScoreRepository (a dynamic proxy over a list), so no database
 * or Spring context is needed.
 */
public class LeaderboardControllerTest extends TestCase {

    private final List<ScoreEntry> rows = new ArrayList<>();
    private boolean databaseDown;
    private SessionManager sessions;
    private LeaderboardController controller;

    @Override
    protected void setUp() {
        sessions = new SessionManager();
        controller = new LeaderboardController(fakeRepository(), sessions);
    }

    /** Implements only the repository methods the controller calls. */
    private ScoreRepository fakeRepository() {
        return (ScoreRepository) Proxy.newProxyInstance(
                ScoreRepository.class.getClassLoader(),
                new Class<?>[] {ScoreRepository.class},
                (proxy, method, args) -> {
                    if (databaseDown) throw new IllegalStateException("database unavailable");
                    switch (method.getName()) {
                        case "findAllByCallsignIgnoreCase":
                            return rows.stream()
                                    .filter(r -> r.getCallsign().equalsIgnoreCase((String) args[0]))
                                    .collect(Collectors.toList());
                        case "findAllByOrderByScoreDescMoveCountAsc":
                            return rows.stream()
                                    .sorted(Comparator.comparingInt(ScoreEntry::getScore).reversed()
                                            .thenComparingInt(ScoreEntry::getMoveCount))
                                    .collect(Collectors.toList());
                        case "deleteAll":
                            for (Object o : (Iterable<?>) args[0]) rows.remove(o);
                            return null;
                        case "save":
                            rows.add((ScoreEntry) args[0]);
                            return args[0];
                        case "toString":
                            return "FakeScoreRepository";
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    /** A session whose run has ended with the given score/moves and one completed mission. */
    private String finishedRun(String callsign, int points, int moves) {
        String id = sessions.createSession(callsign);
        GameState state = sessions.getEngine(id).getGameState();
        state.completeSalmonTask();
        state.addPoints(points);
        state.addMoveCount(moves);
        state.showFinale();
        return id;
    }

    private int status(ResponseEntity<?> response) {
        return response.getStatusCode().value();
    }

    public void testSaveRejectsUnknownSessions() {
        assertEquals(401, status(controller.save("no-such-session")));
        assertTrue(rows.isEmpty());
    }

    public void testSaveRejectsRunsThatHaveNotEnded() {
        String id = sessions.createSession("early_bird");
        sessions.getEngine(id).getGameState().completeSalmonTask();

        assertEquals(409, status(controller.save(id)));
        assertTrue(rows.isEmpty());
    }

    public void testRunsWithNoCompletedMissionAreNotRecorded() {
        String id = sessions.createSession("idle");
        GameState state = sessions.getEngine(id).getGameState();
        state.addMoveCount(3);
        state.showFinale();

        assertEquals(200, status(controller.save(id)));
        assertTrue(rows.isEmpty());
    }

    public void testScoreIsReadFromTheServerSideGameState() {
        assertEquals(200, status(controller.save(finishedRun("tiger", 42, 30))));

        assertEquals(1, rows.size());
        assertEquals("tiger", rows.get(0).getCallsign());
        assertEquals(42, rows.get(0).getScore());
        assertEquals(30, rows.get(0).getMoveCount());
    }

    public void testProfaneCallsignsAreSilentlyDropped() {
        assertEquals(200, status(controller.save(finishedRun("sh.i.t_head", 50, 20))));
        assertTrue(rows.isEmpty());
    }

    public void testNamesThatOnlyContainAShortWordAreStillSaved() {
        assertEquals(200, status(controller.save(finishedRun("Cassie_dpu", 50, 20))));
        assertEquals(1, rows.size());
        assertEquals("Cassie_dpu", rows.get(0).getCallsign());
    }

    public void testImpossibleScoresAreDropped() {
        controller.save(finishedRun("negative", -5, 20));
        controller.save(finishedRun("cheater", 301, 20));
        assertTrue(rows.isEmpty());
    }

    public void testABetterRunReplacesTheExistingEntry() {
        controller.save(finishedRun("tiger", 40, 50));
        controller.save(finishedRun("TIGER", 60, 55));

        assertEquals(1, rows.size());
        assertEquals(60, rows.get(0).getScore());
    }

    public void testSameScoreInFewerMovesCountsAsBetter() {
        controller.save(finishedRun("tiger", 60, 50));
        controller.save(finishedRun("tiger", 60, 40));

        assertEquals(1, rows.size());
        assertEquals(40, rows.get(0).getMoveCount());
    }

    public void testAWorseRunKeepsTheBestAndCollapsesOldDuplicates() {
        rows.add(new ScoreEntry("tiger", 80, 40)); // legacy duplicate rows
        rows.add(new ScoreEntry("Tiger", 70, 40));

        controller.save(finishedRun("tiger", 50, 30));

        assertEquals(1, rows.size());
        assertEquals(80, rows.get(0).getScore());
    }

    public void testTopReturnsOneEntryPerCallsignBestFirstCappedAtTen() {
        for (int i = 0; i < 12; i++) rows.add(new ScoreEntry("player" + i, 10 + i, 50));
        rows.add(new ScoreEntry("PLAYER11", 5, 50)); // weaker duplicate, different case

        List<ScoreEntry> top = controller.top().getBody();

        assertEquals(10, top.size());
        assertEquals("player11", top.get(0).getCallsign());
        assertEquals(21, top.get(0).getScore());
        long player11Rows = top.stream().filter(e -> e.getCallsign().equalsIgnoreCase("player11")).count();
        assertEquals(1, player11Rows);
    }

    public void testTopBreaksScoreTiesByFewestMoves() {
        rows.add(new ScoreEntry("slow", 100, 60));
        rows.add(new ScoreEntry("fast", 100, 45));

        List<ScoreEntry> top = controller.top().getBody();

        assertEquals("fast", top.get(0).getCallsign());
        assertEquals("slow", top.get(1).getCallsign());
    }

    public void testDepauwBoardOnlyIncludesDpuCallsigns() {
        rows.add(new ScoreEntry("tiger_dpu", 90, 40));
        rows.add(new ScoreEntry("bell.DPU", 80, 40));
        rows.add(new ScoreEntry("outsider", 150, 40));
        rows.add(new ScoreEntry("dpu_first", 120, 40)); // dpu must be a suffix

        List<ScoreEntry> dpu = controller.topDpu().getBody();

        assertEquals(2, dpu.size());
        assertEquals("tiger_dpu", dpu.get(0).getCallsign());
        assertEquals("bell.DPU", dpu.get(1).getCallsign());
    }

    public void testDatabaseOutageReturns503InsteadOfCrashing() {
        String id = finishedRun("tiger", 40, 30);
        databaseDown = true;

        assertEquals(503, status(controller.save(id)));
        assertEquals(503, status(controller.top()));
        assertEquals(503, status(controller.topDpu()));
        assertTrue(controller.top().getBody().isEmpty());
    }
}
