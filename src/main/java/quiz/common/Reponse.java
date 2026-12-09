package quiz.common;

import java.io.Serializable;

/** Valeur retournée par le serveur, avec son temps de Lamport. */
public class Reponse<T> implements Serializable {
    private final T valeur;
    private final int temps;

    public Reponse(T valeur, int temps) {
        this.valeur = valeur;
        this.temps = temps;
    }

    public T valeur() { return valeur; }

    public int temps() { return temps; }
}