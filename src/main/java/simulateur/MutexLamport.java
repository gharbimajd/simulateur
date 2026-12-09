package simulateur;

import java.util.PriorityQueue;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

// Mutex partage par tous les processus.
// Ordre d'acces : plus petite estampille de Lamport d'abord, puis plus petit id.
public class MutexLamport {
    private static class Requete {
        final int ts, id;
        Requete(int ts, int id) { this.ts = ts; this.id = id; }
    }

    private final ReentrantLock verrou = new ReentrantLock();
    private final Condition changement = verrou.newCondition();
    private final PriorityQueue<Requete> file = new PriorityQueue<>(
        (a, b) -> a.ts != b.ts ? Integer.compare(a.ts, b.ts) : Integer.compare(a.id, b.id));
    private boolean occupe = false;       // quelqu'un est en section critique
    private int dernierTempsLibere = 0;   // temps Lamport de la derniere sortie

    // Retourne le temps Lamport auquel le processus obtient le mutex
    public int lock(int id, LamportClock clock) throws InterruptedException {
        verrou.lock();
        try {
            Requete maRequete = new Requete(clock.tick(), id);   // evenement : demande
            file.add(maRequete);
            while (occupe || file.peek() != maRequete)           // pas mon tour -> j'attends
                changement.await();
            file.poll();                                         // je sors de la file
            occupe = true;
            return clock.update(dernierTempsLibere);             // "message" du dernier proprietaire
        } finally {
            verrou.unlock();
        }
    }

    public void unlock(LamportClock clock) {
        verrou.lock();
        try {
            dernierTempsLibere = clock.tick();                   // evenement : liberation
            occupe = false;
            changement.signalAll();                              // reveille les autres
        } finally {
            verrou.unlock();
        }
    }
}
