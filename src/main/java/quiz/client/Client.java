package quiz.client;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import quiz.common.EtatPartie;
import quiz.common.GameService;
import quiz.common.Reponse;
import quiz.sync.LamportClock;
import quiz.ui.ConsoleUI;

/** Côté joueur : menu, appels RMI, lecture des saisies. */
public class Client {
    private static final int PORT = 1099;
    private static final String NOM = "GameService";

    private final GameService service;
    private final ConsoleUI ui = new ConsoleUI();
    private final LamportClock horloge = new LamportClock();
    private String code;
    private int id;

    public Client(GameService service) {
        this.service = service;
    }

    public static void main(String[] args) {
        String hote = args.length > 0 ? args[0] : "localhost";
        try {
            Registry registre = LocateRegistry.getRegistry(hote, PORT);
            new Client((GameService) registre.lookup(NOM)).menu();
        } catch (Exception e) {
            System.out.println("Connexion impossible : " + e.getMessage());
        }
    }

    public void menu() {
        while (true) {
            int choix = ui.menu();
            try {
                if (choix == 1) creer();
                else if (choix == 2) rejoindre();
                else if (choix == 3) return;
            } catch (RemoteException e) {
                ui.message("Erreur : " + erreur(e));
            }
        }
    }

    private void creer() throws RemoteException {
        String pseudo = ui.lire("Pseudo : ");
        int nb = ui.lireEntier("Nombre de questions : ");
        Reponse<String> r = service.creer(pseudo, nb, ts());
        maj(r.temps());
        code = r.valeur();
        id = 0;
        jouer(true);
    }

    private void rejoindre() throws RemoteException {
        String c = ui.lire("Code de la partie : ");
        String pseudo = ui.lire("Pseudo : ");
        Reponse<Integer> r = service.rejoindre(c, pseudo, ts());
        maj(r.temps());
        code = c.trim();
        id = r.valeur();
        jouer(false);
    }

    /** Le thread principal lit le clavier ; l'autre thread affiche. */
    private void jouer(boolean hote) {
        ThreadRafraichissement affichage =
                new ThreadRafraichissement(this, ui, code, hote);
        affichage.start();
        while (affichage.isAlive()) {
            String saisie = ui.lire("");
            agir(saisie, affichage.dernierEtat(), hote);
        }
    }

    /** Interprète la saisie selon la phase de la partie. */
    private void agir(String saisie, EtatPartie e, boolean hote) {
        if (e == null) return;
        try {
            if (e.getPhase().equals("ATTENTE") && hote && saisie.equalsIgnoreCase("d")) {
                demarrer();
            } else if (e.getPhase().equals("QUESTION")) {
                repondre(saisie, e.getQuestion().getNumero());
            }
        } catch (RemoteException ex) {
            ui.message("Erreur : " + erreur(ex));
        }
    }

    private void demarrer() throws RemoteException {
        Reponse<Boolean> r = service.demarrer(code, id, ts());
        maj(r.temps());
        if (!r.valeur()) ui.message("Impossible de démarrer.");
    }

    private void repondre(String saisie, int numQuestion) throws RemoteException {
        int choix = saisie.matches("[1-4]") ? Integer.parseInt(saisie) : 0;
        if (choix == 0) {
            ui.message("Tapez 1, 2, 3 ou 4.");
            return;
        }
        Reponse<Boolean> r = service.repondre(code, id, numQuestion, choix, ts());
        maj(r.temps());
        ui.message(r.valeur() ? "Réponse enregistrée."
                : "Réponse refusée (en retard ou déjà répondue).");
    }

    /** Appelé par ThreadRafraichissement chaque seconde. */
    EtatPartie etat() throws RemoteException {
        Reponse<EtatPartie> r = service.etat(code, id, ts());
        maj(r.temps());
        return r.valeur();
    }

    // L'horloge est utilisée par deux threads : accès synchronisé.
    private synchronized int ts() {
        return horloge.tick();
    }

    private synchronized void maj(int temps) {
        horloge.update(temps);
    }

    /** Message d'erreur lisible (RMI enveloppe l'exception du serveur). */
    static String erreur(RemoteException e) {
        Throwable cause = e.getCause();
        return cause != null ? cause.getMessage() : e.getMessage();
    }
}