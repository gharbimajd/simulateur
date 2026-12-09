package quiz.server;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import quiz.common.GameService;
import quiz.common.Reponse;
import quiz.common.EtatPartie;
import quiz.game.MoteurPartie;
import quiz.game.Partie;
import quiz.question.BanqueQuestions;

/** Reçoit les appels RMI et les transmet à la bonne partie. */
public class GameServiceImpl extends UnicastRemoteObject implements GameService {
    private final BanqueQuestions banque;
    private final Map<String, Partie> parties = new ConcurrentHashMap<>();
    private final Random hasard = new Random();

    public GameServiceImpl(BanqueQuestions banque) throws RemoteException {
        super(1100);   
        this.banque = banque;
    }

    @Override
    public synchronized Reponse<String> creer(String pseudo, int nb, int ts)
            throws RemoteException {
        verifierPseudo(pseudo);
        if (nb < 1 || nb > banque.taille()) {
            throw new RemoteException("Nombre de questions : 1 à " + banque.taille());
        }
        String code;
        do {
            code = String.valueOf(1000 + hasard.nextInt(9000));
        } while (parties.containsKey(code));
        Partie p = new Partie(code, pseudo.trim(), banque.tirer(nb));
        parties.put(code, p);
        new MoteurPartie(p).start();
        return new Reponse<>(code, ts + 1);
    }

    @Override
    public Reponse<Integer> rejoindre(String code, String pseudo, int ts)
            throws RemoteException {
        verifierPseudo(pseudo);
        Partie p = trouver(code);
        try {
            int id = p.rejoindre(pseudo.trim(), ts);
            return new Reponse<>(id, p.temps(id));
        } catch (IllegalArgumentException e) {
            throw new RemoteException(e.getMessage());
        }
    }

    @Override
    public Reponse<Boolean> demarrer(String code, int id, int ts)
            throws RemoteException {
        Partie p = trouver(code);
        boolean ok = p.demarrer(id, ts);
        return new Reponse<>(ok, p.temps(id));
    }

    @Override
    public Reponse<Boolean> repondre(String code, int id, int num, int choix, int ts)
            throws RemoteException {
        Partie p = trouver(code);
        try {
            boolean ok = p.repondre(id, num, choix, ts);
            return new Reponse<>(ok, p.temps(id));
        } catch (IllegalArgumentException e) {
            throw new RemoteException(e.getMessage());
        }
    }

    @Override
    public Reponse<EtatPartie> etat(String code, int id, int ts)
            throws RemoteException {
        Partie p = trouver(code);
        try {
            EtatPartie e = p.etat(id, ts);
            return new Reponse<>(e, p.temps(id));
        } catch (IllegalArgumentException e) {
            throw new RemoteException(e.getMessage());
        }
    }

    private Partie trouver(String code) throws RemoteException {
        Partie p = code == null ? null : parties.get(code.trim());
        if (p == null) throw new RemoteException("Code inconnu");
        return p;
    }

    private void verifierPseudo(String pseudo) throws RemoteException {
        if (pseudo == null || pseudo.trim().isEmpty()) {
            throw new RemoteException("Pseudo vide");
        }
    }
}