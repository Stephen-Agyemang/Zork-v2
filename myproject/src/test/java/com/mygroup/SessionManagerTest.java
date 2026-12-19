package com.mygroup;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import junit.framework.TestCase;

/** Session lifecycle: creation, the 400-session cap, removal, and idle eviction. */
public class SessionManagerTest extends TestCase {

    private static final int MAX_SESSIONS = 400;

    private SessionManager manager;

    @Override
    protected void setUp() throws Exception {
        manager = new SessionManager();
        setIdleTtl(manager, 3_600_000L); // the production default; Spring isn't injecting @Value here
    }

    /** idleTtlMs is normally injected from session.idle-ttl-ms by Spring. */
    private static void setIdleTtl(SessionManager target, long ttlMs) throws Exception {
        Field field = SessionManager.class.getDeclaredField("idleTtlMs");
        field.setAccessible(true);
        field.setLong(target, ttlMs);
    }

    private List<String> fillToCapacity() {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < MAX_SESSIONS; i++) {
            String id = manager.createSession("P" + i);
            assertNotNull("slot " + i + " should be available", id);
            ids.add(id);
        }
        return ids;
    }

    public void testCreateSessionBuildsAWorldAndStoresTheCallsign() {
        String id = manager.createSession("  tiger_dpu  ");

        assertNotNull(id);
        GameEngine engine = manager.getEngine(id);
        assertNotNull(engine);
        assertEquals("tiger_dpu", engine.getGameState().getPlayerName());
        assertEquals("East College", engine.getGameState().getCurrLocation().getName());
        assertEquals(1, manager.getActiveSessionCount());
    }

    public void testBlankOrMissingCallsignFallsBackToDefault() {
        assertEquals("OPERATOR_01", manager.getEngine(manager.createSession("   ")).getGameState().getPlayerName());
        assertEquals("OPERATOR_01", manager.getEngine(manager.createSession(null)).getGameState().getPlayerName());
    }

    public void testSessionsAreIsolatedFromEachOther() {
        GameEngine a = manager.getEngine(manager.createSession("A"));
        GameEngine b = manager.getEngine(manager.createSession("B"));

        a.processCommand("go south");

        assertEquals("Olin", a.getGameState().getCurrLocation().getName());
        assertEquals("East College", b.getGameState().getCurrLocation().getName());
    }

    public void testUnknownOrNullSessionIdReturnsNull() {
        assertNull(manager.getEngine("does-not-exist"));
        assertNull(manager.getEngine(null));
    }

    public void testCapRefusesTheSessionAfterTheFourHundredth() {
        fillToCapacity();

        assertNull("401st session must be refused", manager.createSession("overflow"));
        assertEquals(MAX_SESSIONS, manager.getActiveSessionCount());
    }

    public void testRemovingASessionFreesExactlyOneSlot() {
        List<String> ids = fillToCapacity();
        assertNull(manager.createSession("refused while full"));

        manager.removeSession(ids.get(0));

        assertNull("removed session is gone", manager.getEngine(ids.get(0)));
        assertNotNull("freed slot can be reused", manager.createSession("replacement"));
        assertNull("but only one slot was freed", manager.createSession("one-too-many"));
    }

    public void testDoubleOrUnknownRemoveDoesNotInflateCapacity() {
        List<String> ids = fillToCapacity();

        manager.removeSession(ids.get(0));
        manager.removeSession(ids.get(0)); // already removed
        manager.removeSession("never-existed");
        manager.removeSession(null);

        assertNotNull(manager.createSession("fills the one real gap"));
        assertNull("double/unknown removes must not have freed extra slots", manager.createSession("overshoot"));
        assertEquals(MAX_SESSIONS, manager.getActiveSessionCount());
    }

    public void testConcurrentBurstNeverOvershootsTheCap() throws Exception {
        int attempts = 600;
        ExecutorService pool = Executors.newFixedThreadPool(64);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        try {
            for (int i = 0; i < attempts; i++) {
                final int n = i;
                Callable<String> task = () -> {
                    start.await();
                    return manager.createSession("burst" + n);
                };
                results.add(pool.submit(task));
            }
            start.countDown(); // release every thread at once

            int created = 0;
            for (Future<String> f : results) {
                if (f.get(30, TimeUnit.SECONDS) != null) created++;
            }
            assertEquals(MAX_SESSIONS, created);
            assertEquals(MAX_SESSIONS, manager.getActiveSessionCount());
        } finally {
            pool.shutdownNow();
        }
    }

    public void testIdleSessionsAreEvictedAndTheirSlotsReclaimed() throws Exception {
        setIdleTtl(manager, 20);
        fillToCapacity();
        assertNull(manager.createSession("blocked while full"));

        Thread.sleep(60);
        manager.evictIdleSessions();

        assertEquals(0, manager.getActiveSessionCount());
        assertNotNull("evicted slots must be reusable", manager.createSession("after sweep"));
    }

    public void testActiveSessionsSurviveTheSweep() throws Exception {
        setIdleTtl(manager, 200);
        String idle = manager.createSession("idle");
        String active = manager.createSession("active");

        Thread.sleep(250);
        manager.getEngine(active); // any command or HUD poll refreshes the timestamp
        manager.evictIdleSessions();

        assertNull("untouched session past the TTL is swept", manager.getEngine(idle));
        assertNotNull("recently touched session is kept", manager.getEngine(active));
        assertEquals(1, manager.getActiveSessionCount());
    }

    public void testSweepLeavesFreshSessionsAlone() {
        String id = manager.createSession("fresh");
        manager.evictIdleSessions();
        assertNotNull(manager.getEngine(id));
    }
}
