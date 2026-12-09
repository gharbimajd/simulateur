package quiz.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import quiz.common.EtatPartie;
import quiz.common.QuestionDTO;

/** Tous les affichages et saisies du quiz. */
public class ConsoleUI {
    private final Scanner clavier = new Scanner(System.in);

    // ---------- saisies ----------

    public String lire(String invite) {
        System.out.print(invite);
        return clavier.nextLine().trim();
    }

    /** Lit un entier. Retourne -1 si ce n'est pas un nombre. */
    public int lireEntier(String invite) {
        try {
            return Integer.parseInt(lire(invite));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // ---------- affichages ----------

    public int menu() {
        System.out.println();
        System.out.println("=== QUIZ INFOTRONIQUE ===");
        System.out.println("1) Créer une partie");
        System.out.println("2) Rejoindre une partie");
        System.out.println("3) Quitter");
        return lireEntier("Votre choix : ");
    }

    public void message(String texte) {
        System.out.println(texte);
    }

    public void salon(String code, EtatPartie e, boolean hote) {
        System.out.println();
        System.out.println("=== SALON === Code : " + code);
        for (String pseudo : e.getScores().keySet()) {
            System.out.println(" - " + pseudo);
        }
        if (hote) System.out.println("Tapez d puis Entrée pour démarrer.");
        else System.out.println("En attente de l'hôte...");
    }

    public void question(EtatPartie e) {
        QuestionDTO q = e.getQuestion();
        String[] c = q.getChoix();
        System.out.println();
        System.out.println("=== Question " + q.getNumero()
                + " === " + e.getTempsRestant() + " s");
        System.out.println(q.getTexte());
        System.out.println("1) " + c[0] + "  2) " + c[1]);
        System.out.println("3) " + c[2] + "  4) " + c[3]);
        System.out.println("Votre réponse : ");
    }

    public void correction(EtatPartie e) {
        System.out.println();
        System.out.println("Bonne réponse : " + e.getCorrection());
        afficherScores(e.getScores());
    }

    public void classement(EtatPartie e) {
        System.out.println();
        System.out.println("=== CLASSEMENT FINAL ===");
        afficherScores(e.getScores());
        System.out.println("Appuyez sur Entrée pour revenir au menu.");
    }

    /** Affiche les scores, du plus grand au plus petit. */
    private void afficherScores(Map<String, Integer> scores) {
        List<Map.Entry<String, Integer>> liste = new ArrayList<>(scores.entrySet());
        liste.sort((a, b) -> b.getValue() - a.getValue());
        int rang = 1;
        for (Map.Entry<String, Integer> s : liste) {
            System.out.println(rang++ + ". " + s.getKey() + " : " + s.getValue());
        }
    }
}