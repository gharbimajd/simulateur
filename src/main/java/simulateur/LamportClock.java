package simulateur;

// Horloge logique de Lamport
public class LamportClock {
    private int time = 0;

    // Evenement local ou envoi 
    public synchronized int tick() {
        return ++time;
    }

    //  pas encor d exception
    public synchronized int update(int received) {
        time = Math.max(time, received) + 1;
        return time;
    }

    public synchronized int get() {
        return time;
    }
}
