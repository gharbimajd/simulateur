package simulateur;

import java.util.Random;

// Un processus = un thread. Meme code pour tous les processus.
public class Processus extends Thread {
    private final int id;
    private final MutexLamport mutex;                 // partage entre tous
    private final LamportClock clock = new LamportClock();

    public Processus(int id, MutexLamport mutex) {
        this.id = id;
        this.mutex = mutex;
    }

    public void run() {
        Random rnd = new Random();
        try {
            for (int k = 0; k < 3; k++) {
                Thread.sleep(100 + rnd.nextInt(400));
                System.out.println("P" + id + " [t=" + clock.tick() + "] calcul local");

                int t = mutex.lock(id, clock);          // prendre le mutex
                Simulateur.sectionCritique(id, t);      // section critique
                mutex.unlock(clock);                    // rendre le mutex
            }
        } catch (InterruptedException e) { }
    }
}
