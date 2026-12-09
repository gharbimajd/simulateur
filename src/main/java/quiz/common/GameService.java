package quiz.common;

import java.rmi.Remote;
import java.rmi.RemoteException;

/** Interface distante : ce que le client peut appeler sur le serveur. */
public interface GameService extends Remote {

    Reponse<String> creer(String pseudo, int nbQuestions, int ts)
            throws RemoteException;

    Reponse<Integer> rejoindre(String code, String pseudo, int ts)
            throws RemoteException;

    Reponse<Boolean> demarrer(String code, int id, int ts)
            throws RemoteException;

    Reponse<Boolean> repondre(String code, int id, int numQuestion,
                              int choix, int ts) throws RemoteException;

    Reponse<EtatPartie> etat(String code, int id, int ts)
            throws RemoteException;
}