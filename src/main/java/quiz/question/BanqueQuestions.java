package quiz.question;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Lit et vérifie questions.txt, puis tire des questions au hasard. */
public class BanqueQuestions {
    private final List<Question> questions = new ArrayList<>();

    /** Charge le fichier. Une erreur de format donne un message clair. */
    public void charger(String fichier) throws IOException {
        List<String> lignes = Files.readAllLines(
                Paths.get(fichier), java.nio.charset.StandardCharsets.UTF_8);
        for (int i = 0; i < lignes.size(); i++) {
            String ligne = lignes.get(i).trim();
            if (!ligne.isEmpty()) {
                questions.add(lireLigne(ligne, i + 1));
            }
        }
        if (questions.isEmpty()) {
            throw new IOException("Aucune question dans " + fichier);
        }
    }

    /** Transforme une ligne en Question, ou refuse avec le numéro de ligne. */
    private Question lireLigne(String ligne, int numero) throws IOException {
        String[] p = ligne.split(";");
        if (p.length != 6) {
            throw new IOException("Ligne " + numero + " : 6 champs attendus");
        }
        int bon;
        try {
            bon = Integer.parseInt(p[5].trim());
        } catch (NumberFormatException e) {
            throw new IOException("Ligne " + numero + " : numéro invalide");
        }
        if (bon < 1 || bon > 4) {
            throw new IOException("Ligne " + numero + " : le bon choix doit être 1 à 4");
        }
        String[] choix = {p[1].trim(), p[2].trim(), p[3].trim(), p[4].trim()};
        return new Question(p[0].trim(), choix, bon);
    }

    public int taille() {
        return questions.size();
    }

    /** Tire n questions différentes (au maximum toute la banque). */
    public List<Question> tirer(int n) {
        List<Question> copie = new ArrayList<>(questions);
        Collections.shuffle(copie);
        return new ArrayList<>(copie.subList(0, Math.min(n, copie.size())));
    }
}