package com.mygroup;

import junit.framework.TestCase;

/** Callsign filter: blocks profanity without catching ordinary names. */
public class ProfanityFilterTest extends TestCase {

    private static final String[] CLEAN = {
        "Cassie_dpu", "Bass", "Classic", "Glass.dpu", "Hancock", "Peacock", "Dickens",
        "Dickinson", "Ashton", "Fukuda", "Grasshopper", "Massachusetts", "Parse", "Tiger_dpu",
        "OPERATOR_01", "Sasha", "Shiitake",
    };

    private static final String[] BLOCKED = {
        "fuck", "f.u.c.k", "xXFuckXx", "sh*t", "BITCH_dpu", "asshole99", "dickhead",
        "ass", "ass_dpu", "Ass.dpu", "dick123", "BigDick", "cock", "my_prick", "piss.off",
    };

    public void testOrdinaryNamesAreAllowed() {
        for (String name : CLEAN) {
            assertFalse(name + " should be allowed", ProfanityFilter.containsProfanity(name));
        }
    }

    public void testProfanityIsBlocked() {
        for (String name : BLOCKED) {
            assertTrue(name + " should be blocked", ProfanityFilter.containsProfanity(name));
        }
    }

    public void testNullAndBlankAreClean() {
        assertFalse(ProfanityFilter.containsProfanity(null));
        assertFalse(ProfanityFilter.containsProfanity("   "));
    }
}
