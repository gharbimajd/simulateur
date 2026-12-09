package quiz.common;

import java.io.Serializable;
import java.util.Map;

/** Photo de la partie envoyée au client : phase, question, temps, scores. */
public class EtatPartie implements Serializable {
    private final String phase;                // ATTENTE, QUESTION, CORRECTION, TERMINEE
    private final Map<String, Integer> scores; // pseudo -> score (ordre d'arrivée)
    private final QuestionDTO question;        // null si pas de question en cours
    private final int tempsRestant;            // en secondes
    private final String correction;           // bonne réponse, "" sinon

    public EtatPartie(String phase, Map<String, Integer> scores,
                      QuestionDTO question, int tempsRestant, String correction) {
        this.phase = phase;
        this.scores = scores;
        this.question = question;
        this.tempsRestant = tempsRestant;
        this.correction = correction;
    }

    public String getPhase() { return phase; }

    public Map<String, Integer> getScores() { return scores; }

    public QuestionDTO getQuestion() { return question; }

    public int getTempsRestant() { return tempsRestant; }

    public String getCorrection() { return correction; }
}