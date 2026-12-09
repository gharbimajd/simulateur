package simulateur;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LamportClockTest {

    @Test
    void tickAugmenteDeUn() {
        LamportClock c = new LamportClock();
        assertEquals(1, c.tick());
        assertEquals(2, c.tick());
    }

    @Test
    void updatePrendLeMaxPlusUn() {
        LamportClock c = new LamportClock();
        c.tick();                              // t = 1
        assertEquals(11, c.update(10));        // max(1, 10) + 1
        assertEquals(12, c.update(3));         // max(11, 3) + 1
    }
}
