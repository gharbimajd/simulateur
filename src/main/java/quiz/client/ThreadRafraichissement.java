package quiz.client;

import java.rmi.RemoteException;
import quiz.common.EtatPartie;
import quiz.ui.ConsoleUI;

/** Demande l'état chaque seconde et affiche seulement quand il change. */
public class ThreadRafraichissement extends Thread {
    private final Client client;
    private final ConsoleUI ui;
    private final String code;
    private final boolean hote;
    private volatile EtatPartie dernier;

    public ThreadRafraichissement(Client client, ConsoleUI ui, String code,
                                  boolean hote) {
        this.client = client;
        this.ui = ui;
        this.code = code;
        this.hote = hote;
        setDaemon(true);
    }

    public EtatPartie dernierEtat() {
        return dernier;
    }

    @Override
    public void run() {
        String ancienne = "";
        try {
            while (true) {
                EtatPartie e = client.etat();
                dernier = e;
                String signature = signature(e);
                if (!signature.equals(ancienne)) {
                    ancienne = signature;
                    afficher(e);
                }
                if (e.getPhase().equals("TERMINEE")) return;
                sleep(1000);
            }
        } catch (RemoteException e) {
            ui.message("Connexion perdue : " + Client.erreur(e)
                    + " (Entrée pour revenir au menu)");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Change quand la phase, la question ou (au salon) les joueurs changent. */
    private String signature(EtatPartie e) {
        int numero = e.getQuestion() == null ? 0 : e.getQuestion().getNumero();
        int joueurs = e.getPhase().equals("ATTENTE") ? e.getScores().size() : 0;
        return e.getPhase() + numero + "/" + joueurs;
    }

    private void afficher(EtatPartie e) {
        switch (e.getPhase()) {
            case "ATTENTE": ui.salon(code, e, hote); break;
            case "QUESTION": ui.question(e); break;
            case "CORRECTION": ui.correction(e); break;
            default: ui.classement(e);
        }
    }
}