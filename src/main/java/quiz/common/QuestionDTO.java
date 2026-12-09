package quiz.common;

import java.io.Serializable;

/** Question envoyée aux clients : numéro, texte, choix, sans la solution. */
public class QuestionDTO implements Serializable {
    private final int numero;
    private final String texte;
    private final String[] choix;

    public QuestionDTO(int numero, String texte, String[] choix) {
        this.numero = numero;
        this.texte = texte;
        this.choix = choix;
    }

    public int getNumero() { return numero; }

    public String getTexte() { return texte; }

    public String[] getChoix() { return choix; }
}