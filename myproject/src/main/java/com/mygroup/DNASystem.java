package com.mygroup;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Handles DNA delivery quest mechanics:
 * - DNA countdown timer (3 moves to deliver from Olin to Julian)
 * - Spoilage: a spoiled sample costs points and a fresh one is sent back to
 *   Olin's PCRMachine, so the quest can be retried
 * - Quest completion rewards
 */
public class DNASystem {
    private static final String DNA = "Batman-DNA";

    private final GameState state;

    public DNASystem(GameState state) {
        this.state = state;
    }

    /**
     * Start DNA countdown if needed when leaving Olin with DNA
     * DNA must be delivered to Julian within 3 moves or it spoils
     */
    public void startCountdownIfNeeded(Location previousLocation) {
        if (state.isDnaTaskActive() && !state.isDnaCountdownRunning() &&
            previousLocation.getName().equalsIgnoreCase("Olin")) {
            state.startDNATask(3);
        }
    }

    /**
     * Tick down the DNA timer and check for spoilage
     * Returns warning message if DNA is spoiling soon
     */
    public String tickCountdown() {
        if (!state.isDnaCountdownRunning()) {
            return "";
        }
        state.decrementDNAMoves();
        if (state.getDnaMovesLeft() <= 0) {
            spoilSample();
            return "\nThe DNA was exposed too long and spoiled (-10 points). Don't sweat it, the Olin lab tech "
                    + "just ran a fresh batch through the PCRMachine. Grab it and rush it to Julian within 3 moves this time!";
        }
        if (state.getDnaMovesLeft() == 1) {
            return "\nHurry! The DNA will spoil after one more move.";
        }
        return "\nDNA sample integrity: " + state.getDnaMovesLeft() + " moves left.";
    }

    // The spoiled sample may be in the backpack, dropped somewhere, or put in a
    // container, so every copy is cleared before a fresh one goes back in the PCRMachine.
    private void spoilSample() {
        removeFrom(state.getInventory());
        ContainerItem pcrMachine = null;
        for (Location loc : allLocations()) {
            for (Item item : new ArrayList<>(loc.getItems())) {
                if (Item.normalizeName(item.getName()).equals(Item.normalizeName(DNA))) {
                    loc.removeItem(item.getName());
                } else if (item instanceof ContainerItem container) {
                    removeFrom(container);
                    if (Item.normalizeName(container.getName()).equals("pcrmachine")) {
                        pcrMachine = container;
                    }
                }
            }
        }
        if (pcrMachine != null) {
            pcrMachine.addItem(new Item(DNA, "Molecule", "Little test tubes containing DNA of BatMan."));
        }
        state.resetDNATask();
        state.subtractPoints(10);
    }

    private static void removeFrom(ContainerItem container) {
        for (Item item : new ArrayList<>(container.getItems())) {
            if (Item.normalizeName(item.getName()).equals(Item.normalizeName(DNA))) {
                container.removeItem(item.getName());
            } else if (item instanceof ContainerItem nested) {
                removeFrom(nested);
            }
        }
    }

    // Every location reachable from the player, plus the Stadium (no exits lead to it).
    private List<Location> allLocations() {
        Set<Location> seen = new LinkedHashSet<>();
        Deque<Location> queue = new ArrayDeque<>();
        queue.add(state.getCurrLocation());
        if (state.getStadiumLocation() != null) queue.add(state.getStadiumLocation());
        while (!queue.isEmpty()) {
            Location loc = queue.poll();
            if (loc != null && seen.add(loc)) {
                queue.addAll(loc.getConnections().values());
            }
        }
        return new ArrayList<>(seen);
    }
}
