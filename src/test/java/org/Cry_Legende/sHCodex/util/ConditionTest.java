package org.Cry_Legende.sHCodex.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConditionTest {

    @Test
    void valeurSeuleOuEgalite() {
        assertTrue(Condition.met("1"));
        assertTrue(Condition.met("oui"));
        assertFalse(Condition.met("0"));
        assertFalse(Condition.met(""));
        assertFalse(Condition.met("%shquetes_quete_x_fois%"));
        assertTrue(Condition.met("Village == village"));
        assertFalse(Condition.met("fin == village"));
    }
}
