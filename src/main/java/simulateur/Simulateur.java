package simulateur;

public class Simulateur {
    private static int ressource = 0;                       // ressource partagee
    private static volatile boolean occupee = false;        // pour detecter une violation

    static void sectionCritique(int id, int t) throws InterruptedException {
        if (occupee) System.out.println("!!! VIOLATION EXCLUSION MUTUELLE !!!");
        occupee = true;
        System.out.println(">>> P" + id + " [t=" + t + "] ENTRE, ressource = " + ressource);
        ressource++;
        Thread.sleep(200);
        System.out.println("<<< P" + id + " SORT, ressource = " + ressource);
        occupee = false;
    }

    public static void main(String[] args) throws InterruptedException {
        int n = (args.length > 0) ? Integer.parseInt(args[0]) : 4;   // nombre de processus

        MutexLamport mutex = new MutexLamport();                     // UN mutex pour tous
        Processus[] p = new Processus[n];
        for (int i = 0; i < n; i++) p[i] = new Processus(i, mutex);
        for (Processus x : p) x.start();
        for (Processus x : p) x.join();
        System.out.println("Fin de la simulation. ressource = " + ressource);
    }
}
