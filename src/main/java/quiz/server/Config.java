package quiz.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lit config.env (lignes CLE=valeur, # pour les commentaires). */
public class Config {
    public final int port;
    public final String nom;
    public final String fichierQuestions;

    private Config(Map<String, String> v) {
        this.port = entier(v, "PORT", 80);
        this.nom = texte(v, "NOM", "infotronique");
        this.fichierQuestions = texte(v, "QUESTIONS", "questions.txt");
    }

    public static Config charger(String fichier) {
        Map<String, String> v = new HashMap<>();
        Path p = Paths.get(fichier);
        if (!Files.exists(p)) {
            System.out.println(fichier + " introuvable : valeurs par défaut.");
            return new Config(v);
        }
        try {
            List<String> lignes = Files.readAllLines(p, StandardCharsets.UTF_8);
            for (String l : lignes) {
                l = l.trim();
                if (l.isEmpty() || l.startsWith("#")) continue;
                int i = l.indexOf('=');
                if (i > 0) v.put(l.substring(0, i).trim(), l.substring(i + 1).trim());
            }
        } catch (IOException e) {
            System.out.println("Lecture de " + fichier + " impossible : " + e.getMessage());
        }
        return new Config(v);
    }

    private static String texte(Map<String, String> v, String cle, String defaut) {
        String s = v.get(cle);
        return (s == null || s.isEmpty()) ? defaut : s;
    }

    private static int entier(Map<String, String> v, String cle, int defaut) {
        String s = v.get(cle);
        if (s == null || s.isEmpty()) return defaut;
        try {
            int n = Integer.parseInt(s);
            if (n < 1 || n > 65535) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            System.out.println(cle + " invalide (" + s + ") : valeur par défaut " + defaut);
            return defaut;
        }
    }
}