package simulateur;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class MutexLamportTest {

    // Plusieurs threads incrementent un compteur NON atomique protege par le mutex :
    // si le mutex marche, aucune incrementation n'est perdue.
    @Test
    void aucuneIncrementationPerdue() throws Exception {
        int n = 8, tours = 200;
        MutexLamport mutex = new MutexLamport();
        int[] compteur = {0};

        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final int id = i;
            Thread t = new Thread(() -> {
                LamportClock clock = new LamportClock();
                try {
                    for (int k = 0; k < tours; k++) {
                        mutex.lock(id, clock);
                        compteur[0]++;
                        mutex.unlock(clock);
                    }
                } catch (InterruptedException e) { }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) t.join();

        assertEquals(n * tours, compteur[0]);
    }

    // Jamais plus d'un thread en section critique en meme temps.
    @Test
    void jamaisDeuxDansLaSectionCritique() throws Exception {
        int n = 6, tours = 100;
        MutexLamport mutex = new MutexLamport();
        AtomicInteger dedans = new AtomicInteger(0);
        AtomicInteger maxDedans = new AtomicInteger(0);

        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final int id = i;
            Thread t = new Thread(() -> {
                LamportClock clock = new LamportClock();
                try {
                    for (int k = 0; k < tours; k++) {
                        mutex.lock(id, clock);
                        int v = dedans.incrementAndGet();
                        maxDedans.accumulateAndGet(v, Math::max);
                        Thread.yield();
                        dedans.decrementAndGet();
                        mutex.unlock(clock);
                    }
                } catch (InterruptedException e) { }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) t.join();

        assertEquals(1, maxDedans.get());
    }
}
