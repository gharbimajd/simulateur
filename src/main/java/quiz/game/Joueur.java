package quiz.game;

import quiz.sync.LamportClock;

/** Un joueur côté serveur : id, pseudo, score et horloge de Lamport. */
public class Joueur {
    public final int id;
    public final String pseudo;
    public final LamportClock horloge = new LamportClock();
    private int score = 0;

    public Joueur(int id, String pseudo) {
        this.id = id;
        this.pseudo = pseudo;
    }

    public int getScore() { return score; }

    public void ajouterPoints(int points) {
        score += points;
    }
}