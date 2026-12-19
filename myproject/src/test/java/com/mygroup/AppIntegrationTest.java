package com.mygroup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Boots the whole application (Spring context, JPA, embedded Tomcat, Jackson) and
 * drives it over real HTTP. The other tests construct controllers directly, so they
 * cannot catch wiring, entity-mapping, or JSON-serialization failures; this one can.
 *
 * Forces a private in-memory H2 database so a SPRING_DATASOURCE_URL set in the
 * developer's environment is never touched.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:zork-it;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
            "spring.datasource.username=sa",
            "spring.datasource.password="
        })
class AppIntegrationTest {

    @Autowired
    private TestRestTemplate http;

    private final ObjectMapper json = new ObjectMapper();

    private String startGame(String callsign) {
        ResponseEntity<Map> response = http.postForEntity("/game/start", Map.of("callsign", callsign), Map.class);
        assertEquals(200, response.getStatusCode().value());
        String id = (String) response.getBody().get("sessionId");
        assertNotNull(id);
        return id;
    }

    private HttpHeaders session(String id) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Session-ID", id);
        return headers;
    }

    private String command(String id, String input) {
        HttpHeaders headers = session(id);
        headers.setContentType(MediaType.TEXT_PLAIN);
        ResponseEntity<String> response = http.postForEntity("/game/command", new HttpEntity<>(input, headers), String.class);
        assertEquals(200, response.getStatusCode().value(), "command '" + input + "' failed: " + response.getBody());
        return response.getBody();
    }

    private JsonNode state(String id) throws Exception {
        ResponseEntity<String> response = http.exchange(
                "/game/state", HttpMethod.GET, new HttpEntity<>(session(id)), String.class);
        assertEquals(200, response.getStatusCode().value());
        return json.readTree(response.getBody());
    }

    @Test
    void servesTheFrontend() {
        ResponseEntity<String> response = http.getForEntity("/", String.class);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().contains("<div id=\"root\">"), "index.html from the Vite build should be served");
    }

    @Test
    void stateSerializesToJsonAndTracksCommands() throws Exception {
        String id = startGame("IT_State");

        JsonNode before = state(id);
        assertEquals("IT_State", before.get("playerName").asText());
        assertEquals("East College", before.get("currLocation").get("name").asText());

        command(id, "go south");

        JsonNode after = state(id);
        assertEquals("Olin", after.get("currLocation").get("name").asText().split(" ")[0]);
        assertTrue(after.get("moveCount").asInt() > before.get("moveCount").asInt());
    }

    @Test
    void unknownSessionsAreRejected() {
        HttpHeaders headers = session("no-such-session");
        headers.setContentType(MediaType.TEXT_PLAIN);
        assertEquals(404, http.postForEntity("/game/command", new HttpEntity<>("look", headers), String.class)
                .getStatusCode().value());
        assertEquals(404, http.exchange("/game/state", HttpMethod.GET, new HttpEntity<>(session("no-such-session")), String.class)
                .getStatusCode().value());
        assertEquals(401, http.postForEntity("/leaderboard/save", new HttpEntity<>(session("no-such-session")), String.class)
                .getStatusCode().value());
    }

    @Test
    void finishedRunIsSavedToTheDatabaseAndListedOnBothBoards() throws Exception {
        String id = startGame("it_runner_dpu");

        // East College -> Olin -> CDI -> Julian -> Lilly, then win the treadmill sprint.
        command(id, "go south");
        command(id, "go south");
        command(id, "go east");
        command(id, "go east");
        command(id, "use treadmill");
        JsonNode words = state(id).get("typingWords");
        StringBuilder typed = new StringBuilder();
        words.forEach(w -> typed.append(typed.length() == 0 ? "" : " ").append(w.asText()));
        assertTrue(command(id, typed.toString()).contains("+15 points"));
        command(id, "reward");   // decline the stadium bonus offer, which intercepts every other command
        command(id, "quit");
        assertTrue(state(id).get("finaleShown").asBoolean(), "quit should end the run");

        ResponseEntity<String> save = http.postForEntity("/leaderboard/save", new HttpEntity<>(session(id)), String.class);
        assertEquals(200, save.getStatusCode().value());

        JsonNode top = json.readTree(http.getForEntity("/leaderboard/top", String.class).getBody());
        JsonNode dpu = json.readTree(http.getForEntity("/leaderboard/top-dpu", String.class).getBody());
        assertTrue(containsCallsign(top, "it_runner_dpu"), "saved score should be on the global board: " + top);
        assertTrue(containsCallsign(dpu, "it_runner_dpu"), "saved score should be on the DePauw board: " + dpu);
    }

    private static boolean containsCallsign(JsonNode board, String callsign) {
        for (JsonNode row : board) {
            if (callsign.equals(row.get("callsign").asText())) return true;
        }
        return false;
    }
}
