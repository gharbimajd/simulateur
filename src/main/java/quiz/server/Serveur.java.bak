package quiz.server;

import java.net.BindException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import quiz.question.BanqueQuestions;

/** Démarre le serveur : charge les questions, publie le service RMI et la page web. */
public class Serveur {
    public static final int PORT = 1099;
    public static final String NOM = "GameService";

    public static void main(String[] args) {
        Config config = Config.charger("config.env");
        try {
            BanqueQuestions banque = new BanqueQuestions();
            banque.charger(config.fichierQuestions);

            GameServiceImpl service = new GameServiceImpl(banque);
            Registry registre = LocateRegistry.createRegistry(PORT);
            registre.rebind(NOM, service);

            System.out.println("Serveur RMI prêt sur le port " + PORT
                    + " (" + banque.taille() + " questions)");

            new ServeurWeb(service, banque, config).demarrer();
        } catch (BindException e) {
            System.out.println("Port web " + config.port + " déjà utilisé ou interdit : "
                    + e.getMessage());
            System.out.println("Change PORT dans config.env, ou ferme le programme qui l'utilise.");
            System.exit(1);
        } catch (Exception e) {
            System.out.println("Erreur au démarrage : " + e.getMessage());
            System.exit(1);
        }
    }
}