package quiz.game;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicInteger;
import quiz.common.EtatPartie;
import quiz.common.QuestionDTO;
import quiz.question.Question;
import quiz.sync.LamportClock;
import quiz.sync.MutexLamport;

/** État d'une partie et règles du jeu. Chaque méthode prend le mutex. */
public class Partie {
    public enum Phase { ATTENTE, QUESTION, CORRECTION, TERMINEE }

    public static final long DUREE_MS = 20000;
    private static final int[] BONUS = {50, 30, 10};

    public final String code;
    private final List<Question> questions;
    private final Map<Integer, Joueur> joueurs = new ConcurrentSkipListMap<>();
    private final AtomicInteger prochainId = new AtomicInteger(1);
    private final MutexLamport mutex = new MutexLamport();
    private final LamportClock horlogeMoteur = new LamportClock();

    private Phase phase = Phase.ATTENTE;
    private int numero = 0;                  // question courante (à partir de 1)
    private long fin = 0;                    // heure serveur de fin de question
    private final Set<Integer> dejaRepondu = new HashSet<>();
    private int nbJustes = 0;
    private String correction = "";

    public Partie(String code, String pseudoHote, List<Question> questions) {
        this.code = code;
        this.questions = questions;
        joueurs.put(0, new Joueur(0, pseudoHote));   // l'hôte a l'id 0
    }

    // ---------- appelées par les threads RMI ----------

    public int rejoindre(String pseudo, int ts) {
        Joueur j = new Joueur(prochainId.getAndIncrement(), pseudo);
        j.horloge.update(ts);
        verrouiller(j.id, j.horloge);
        try {
            verifierEntree(pseudo);
            joueurs.put(j.id, j);
            return j.id;
        } finally {
            mutex.unlock(j.horloge);
        }
    }

    private void verifierEntree(String pseudo) {
        if (phase != Phase.ATTENTE) {
            throw new IllegalArgumentException("La partie a déjà commencé");
        }
        for (Joueur autre : joueurs.values()) {
            if (autre.pseudo.equalsIgnoreCase(pseudo)) {
                throw new IllegalArgumentException("Pseudo déjà pris");
            }
        }
    }

    public boolean demarrer(int id, int ts) {
        Joueur j = joueurs.get(id);
        if (j == null || id != 0) return false;      // seul l'hôte démarre
        j.horloge.update(ts);
        verrouiller(j.id, j.horloge);
        try {
            if (phase != Phase.ATTENTE) return false;
            lancerQuestion(1);
            return true;
        } finally {
            mutex.unlock(j.horloge);
        }
    }

    public boolean repondre(int id, int numQuestion, int choix, int ts) {
        Joueur j = joueurs.get(id);
        if (j == null) throw new IllegalArgumentException("Joueur inconnu");
        j.horloge.update(ts);
        verrouiller(j.id, j.horloge);
        try {
            return enregistrer(j, numQuestion, choix);
        } finally {
            mutex.unlock(j.horloge);
        }
    }

    /** Vrai si la réponse est acceptée (à l'heure, première réponse). */
    private boolean enregistrer(Joueur j, int numQuestion, int choix) {
        if (phase != Phase.QUESTION || numQuestion != numero) return false;
        if (System.currentTimeMillis() > fin) return false;
        if (!dejaRepondu.add(j.id)) return false;    // déjà répondu
        if (questions.get(numero - 1).estJuste(choix)) {
            int bonus = nbJustes < BONUS.length ? BONUS[nbJustes] : 0;
            j.ajouterPoints(100 + bonus);
            nbJustes++;
        }
        return true;
    }

    /** Photo de la partie pour un joueur. */
    public EtatPartie etat(int id, int ts) {
        Joueur j = joueurs.get(id);
        if (j == null) throw new IllegalArgumentException("Joueur inconnu");
        j.horloge.update(ts);
        verrouiller(j.id, j.horloge);
        try {
            return construireEtat();
        } finally {
            mutex.unlock(j.horloge);
        }
    }

    /** Appelé avec le mutex déjà pris. */
    private EtatPartie construireEtat() {
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (Joueur p : joueurs.values()) {
            scores.put(p.pseudo, p.getScore());
        }
        QuestionDTO dto = null;
        if (phase == Phase.QUESTION || phase == Phase.CORRECTION) {
            Question q = questions.get(numero - 1);
            dto = new QuestionDTO(numero, q.getTexte(), q.getChoix());
        }
        int reste = 0;
        if (phase == Phase.QUESTION) {
            reste = (int) Math.max(0, (fin - System.currentTimeMillis() + 999) / 1000);
        }
        return new EtatPartie(phase.name(), scores, dto, reste, correction);
    }

    /** Temps de Lamport actuel d'un joueur, pour remplir Reponse. */
   public int temps(int id) {
        Joueur j = joueurs.get(id);
        return j == null ? 0 : j.horloge.get();
    }

    // ---------- appelées par MoteurPartie (id -1) ----------

    public boolean questionFinie() {
        verrouillerMoteur();
        try {
            return phase == Phase.QUESTION
                    && (System.currentTimeMillis() >= fin
                        || dejaRepondu.size() == joueurs.size());
        } finally {
            deverrouillerMoteur();
        }
    }

    public void corriger() {
        verrouillerMoteur();
        try {
            Question q = questions.get(numero - 1);
            correction = q.getChoix()[q.getBonChoix() - 1];
            phase = Phase.CORRECTION;
        } finally {
            deverrouillerMoteur();
        }
    }

    /** Passe à la question suivante, ou termine la partie. */
    public void suivante() {
        verrouillerMoteur();
        try {
            if (numero >= questions.size()) phase = Phase.TERMINEE;
            else lancerQuestion(numero + 1);
        } finally {
            deverrouillerMoteur();
        }
    }

    public boolean terminee() {
        verrouillerMoteur();
        try {
            return phase == Phase.TERMINEE;
        } finally {
            deverrouillerMoteur();
        }
    }

    // ---------- outils ----------

    /** Appelé avec le mutex déjà pris. */
    private void lancerQuestion(int n) {
        numero = n;
        phase = Phase.QUESTION;
        fin = System.currentTimeMillis() + DUREE_MS;
        dejaRepondu.clear();
        nbJustes = 0;
        correction = "";
    }

    /** Prend le mutex. Si le thread est interrompu, on arrête proprement. */
    private void verrouiller(int id, LamportClock h) {
        try {
            mutex.lock(id, h);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Thread interrompu");
        }
    }

    private void verrouillerMoteur() {
        verrouiller(-1, horlogeMoteur);
    }

    private void deverrouillerMoteur() {
        mutex.unlock(horlogeMoteur);
    }
}