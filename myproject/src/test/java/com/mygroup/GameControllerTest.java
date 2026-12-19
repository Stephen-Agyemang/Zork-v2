package com.mygroup;

import java.util.HashMap;
import java.util.Map;
import junit.framework.TestCase;
import org.springframework.http.ResponseEntity;

/** /game/start, /game/command and /game/state: status codes, validation, and session binding. */
public class GameControllerTest extends TestCase {

    private SessionManager sessions;
    private GameController controller;

    @Override
    protected void setUp() {
        sessions = new SessionManager();
        controller = new GameController(sessions);
    }

    private static Map<String, String> body(String callsign) {
        Map<String, String> body = new HashMap<>();
        if (callsign != null) body.put("callsign", callsign);
        return body;
    }

    private String startSession(String callsign) {
        ResponseEntity<Map<String, String>> response = controller.startGame(body(callsign));
        assertEquals(200, response.getStatusCode().value());
        return response.getBody().get("sessionId");
    }

    public void testStartReturnsASessionIdBoundToTheCallsign() {
        ResponseEntity<Map<String, String>> response = controller.startGame(body("Tiger_dpu"));

        assertEquals(200, response.getStatusCode().value());
        String id = response.getBody().get("sessionId");
        assertNotNull(id);
        assertEquals("Tiger_dpu", sessions.getEngine(id).getGameState().getPlayerName());
    }

    public void testStartNormalizesMissingBlankAndOverlongCallsigns() {
        assertEquals("OPERATOR_01", sessions.getEngine(startSession(null)).getGameState().getPlayerName());
        assertEquals("OPERATOR_01", sessions.getEngine(startSession("   ")).getGameState().getPlayerName());

        String longName = "X".repeat(50);
        String stored = sessions.getEngine(startSession(longName)).getGameState().getPlayerName();
        assertEquals("callsigns are capped at 32 characters", 32, stored.length());
    }

    public void testStartReturns503WhenTheServerIsFull() {
        for (int i = 0; i < 400; i++) assertNotNull(sessions.createSession("P" + i));

        ResponseEntity<Map<String, String>> response = controller.startGame(body("late"));

        assertEquals(503, response.getStatusCode().value());
        assertTrue(response.getBody().get("message").contains("capacity"));
    }

    public void testCommandRunsAgainstThePlayersOwnWorld() {
        String id = startSession("p1");

        ResponseEntity<String> response = controller.processCommand(id, "go south");

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().startsWith("You are now at Olin."));
        assertEquals(1, sessions.getEngine(id).getGameState().getMoveCount());
    }

    public void testCommandWithUnknownSessionReturns404() {
        ResponseEntity<String> response = controller.processCommand("nope", "look");
        assertEquals(404, response.getStatusCode().value());
    }

    public void testOverlongOrNullCommandIsRejectedWith400() {
        String id = startSession("p1");

        assertEquals(400, controller.processCommand(id, "a".repeat(201)).getStatusCode().value());
        assertEquals(400, controller.processCommand(id, null).getStatusCode().value());
        assertEquals("a rejected command must not reach the engine",
                0, sessions.getEngine(id).getGameState().getMoveCount());
    }

    public void testStateReturnsTheLiveGameStateOr404() {
        String id = startSession("p1");
        controller.processCommand(id, "go south");

        ResponseEntity<GameState> response = controller.getGameState(id);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("Olin", response.getBody().getCurrLocation().getName());

        assertEquals(404, controller.getGameState("nope").getStatusCode().value());
    }
}
