package quiz.question;

import java.io.Serializable;

/** Une question : texte, 4 choix, numéro du bon choix (1 à 4). */
public class Question implements Serializable {
    private final String texte;
    private final String[] choix;
    private final int bonChoix;

    public Question(String texte, String[] choix, int bonChoix) {
        this.texte = texte;
        this.choix = choix;
        this.bonChoix = bonChoix;
    }

    public String getTexte() { return texte; }

    public String[] getChoix() { return choix; }

    public int getBonChoix() { return bonChoix; }

    /** Vrai si le choix donné est le bon. */
    public boolean estJuste(int c) {
        return c == bonChoix;
    }
}