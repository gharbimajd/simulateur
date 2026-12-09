package quiz.game;

/** Un thread par partie : attend la fin de chaque question, corrige, enchaîne. */
public class MoteurPartie extends Thread {
    private static final long PAUSE_CORRECTION_MS = 5000;
    private static final long PAS_MS = 200;

    private final Partie partie;

    public MoteurPartie(Partie partie) {
        this.partie = partie;
        setDaemon(true);   // ne bloque pas l'arrêt du serveur
    }

    @Override
    public void run() {
        try {
            while (!partie.terminee()) {
                if (partie.questionFinie()) {
                    partie.corriger();
                    sleep(PAUSE_CORRECTION_MS);
                    partie.suivante();
                } else {
                    sleep(PAS_MS);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}