package quiz.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import quiz.common.EtatPartie;
import quiz.common.QuestionDTO;
import quiz.question.BanqueQuestions;

/**
 * Porte d'entrée HTTP : sert index.html et traduit les appels du navigateur
 * en appels au même GameServiceImpl que RMI. La logique du jeu n'est pas touchée.
 */
public class ServeurWeb {
    private interface Action { String run(Map<String, String> p) throws Exception; }

    // Seuls ces fichiers sont servis (liste fermée : pas d'accès aux autres fichiers du dossier).
    private static final Map<String, String> FICHIERS = Map.of(
            "/", "index.html",
            "/style.css", "style.css",
            "/script.js", "script.js");

    private final GameServiceImpl service;
    private final BanqueQuestions banque;
    private final Config config;

    public ServeurWeb(GameServiceImpl service, BanqueQuestions banque, Config config) {
        this.service = service;
        this.banque = banque;
        this.config = config;
    }

    public void demarrer() throws IOException {
        HttpServer s = HttpServer.create(new InetSocketAddress(config.port), 0);
        // Sans cette ligne, le serveur HTTP traiterait les requêtes une par une.
        s.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        }));
        s.createContext("/", this::page);
        s.createContext("/api/info", ex -> api(ex, "GET", p -> info()));
        s.createContext("/api/creer", ex -> api(ex, "POST", this::creer));
        s.createContext("/api/rejoindre", ex -> api(ex, "POST", this::rejoindre));
        s.createContext("/api/demarrer", ex -> api(ex, "POST", this::lancer));
        s.createContext("/api/repondre", ex -> api(ex, "POST", this::repondre));
        s.createContext("/api/etat", ex -> api(ex, "GET", this::etat));
        s.start();
        afficherAdresses();
    }

    // ---------- actions ----------

    private String info() {
        return "{\"nbMax\":" + banque.taille() + ",\"nom\":" + s(config.nom) + "}";
    }

    private String creer(Map<String, String> p) throws Exception {
        String code = service.creer(texte(p, "pseudo"), entier(p, "nb"), 0).valeur();
        return "{\"code\":" + s(code) + ",\"id\":0}";
    }

    private String rejoindre(Map<String, String> p) throws Exception {
        int id = service.rejoindre(texte(p, "code"), texte(p, "pseudo"), 0).valeur();
        return "{\"id\":" + id + "}";
    }

    private String lancer(Map<String, String> p) throws Exception {
        boolean ok = service.demarrer(texte(p, "code"), entier(p, "id"), 0).valeur();
        return "{\"ok\":" + ok + "}";
    }

    private String repondre(Map<String, String> p) throws Exception {
        boolean ok = service.repondre(texte(p, "code"), entier(p, "id"),
                entier(p, "num"), entier(p, "choix"), 0).valeur();
        return "{\"ok\":" + ok + "}";
    }

    private String etat(Map<String, String> p) throws Exception {
        EtatPartie e = service.etat(texte(p, "code"), entier(p, "id"), 0).valeur();
        StringBuilder b = new StringBuilder("{");
        b.append("\"phase\":").append(s(e.getPhase()));
        b.append(",\"tempsRestant\":").append(e.getTempsRestant());
        b.append(",\"correction\":").append(s(e.getCorrection()));
        QuestionDTO q = e.getQuestion();
        if (q == null) {
            b.append(",\"question\":null");
        } else {
            b.append(",\"question\":{\"numero\":").append(q.getNumero());
            b.append(",\"texte\":").append(s(q.getTexte())).append(",\"choix\":[");
            String[] c = q.getChoix();
            for (int i = 0; i < c.length; i++) {
                if (i > 0) b.append(',');
                b.append(s(c[i]));
            }
            b.append("]}");
        }
        b.append(",\"scores\":[");
        boolean premier = true;
        for (Map.Entry<String, Integer> en : e.getScores().entrySet()) {
            if (!premier) b.append(',');
            premier = false;
            b.append("{\"pseudo\":").append(s(en.getKey()))
             .append(",\"score\":").append(en.getValue()).append('}');
        }
        return b.append("]}").toString();
    }

    // ---------- HTTP ----------

    private void page(HttpExchange ex) throws IOException {
        String nom = FICHIERS.get(ex.getRequestURI().getPath());
        if (nom == null) {
            envoyer(ex, 404, "text/plain; charset=utf-8", "Page introuvable");
            return;
        }
        Path chemin = Paths.get(nom);
        if (!Files.exists(chemin)) {
            envoyer(ex, 404, "text/plain; charset=utf-8",
                    nom + " introuvable : lance le serveur depuis le dossier du projet.");
            return;
        }
        String type = nom.endsWith(".css") ? "text/css; charset=utf-8"
                : nom.endsWith(".js") ? "text/javascript; charset=utf-8"
                : "text/html; charset=utf-8";
        envoyer(ex, 200, type, new String(Files.readAllBytes(chemin), StandardCharsets.UTF_8));
    }

    private void api(HttpExchange ex, String methode, Action action) throws IOException {
        try {
            if (!ex.getRequestMethod().equals(methode)) {
                envoyer(ex, 405, "application/json; charset=utf-8", erreur("Méthode non permise"));
                return;
            }
            Map<String, String> p = params(ex);
            envoyer(ex, 200, "application/json; charset=utf-8", action.run(p));
        } catch (RemoteException | IllegalArgumentException e) {
            envoyer(ex, 400, "application/json; charset=utf-8", erreur(e.getMessage()));
        } catch (Exception e) {
            envoyer(ex, 500, "application/json; charset=utf-8", erreur("Erreur serveur"));
        }
    }

    private void envoyer(HttpExchange ex, int code, String type, String corps) throws IOException {
        byte[] data = corps.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, data.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(data);
        }
    }

    private Map<String, String> params(HttpExchange ex) throws IOException {
        Map<String, String> m = new HashMap<>();
        lire(ex.getRequestURI().getRawQuery(), m);
        byte[] corps = ex.getRequestBody().readNBytes(10_000);
        lire(new String(corps, StandardCharsets.UTF_8), m);
        return m;
    }

    private void lire(String texte, Map<String, String> m) {
        if (texte == null || texte.isEmpty()) return;
        for (String paire : texte.split("&")) {
            int i = paire.indexOf('=');
            if (i <= 0) continue;
            m.put(URLDecoder.decode(paire.substring(0, i), StandardCharsets.UTF_8),
                  URLDecoder.decode(paire.substring(i + 1), StandardCharsets.UTF_8));
        }
    }

    private String texte(Map<String, String> p, String cle) {
        String v = p.get(cle);
        if (v == null) throw new IllegalArgumentException("Paramètre manquant : " + cle);
        return v;
    }

    private int entier(Map<String, String> p, String cle) {
        try {
            return Integer.parseInt(texte(p, cle).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Nombre invalide : " + cle);
        }
    }

    private static String erreur(String message) {
        return "{\"erreur\":" + s(message == null ? "Erreur" : message) + "}";
    }

    /** Chaîne JSON échappée, guillemets compris. */
    private static String s(String t) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : t.toCharArray()) {
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        return b.append('"').toString();
    }

    // ---------- affichage des adresses au démarrage ----------

    private void afficherAdresses() {
        String suffixe = config.port == 80 ? "" : ":" + config.port;
        System.out.println("Quiz web prêt (" + banque.taille() + " questions).");
        System.out.println("Les joueurs (même Wi-Fi) ouvrent l'une de ces adresses :");
        System.out.println("   http://" + config.nom + suffixe
                + "   (si le PC s'appelle \"" + config.nom + "\")");
        for (String ip : adresses()) {
            System.out.println("   http://" + ip + suffixe);
        }
        try {
            String machine = InetAddress.getLocalHost().getHostName();
            if (!machine.equalsIgnoreCase(config.nom)) {
                System.out.println("Note : ce PC s'appelle \"" + machine + "\", pas \""
                        + config.nom + "\".");
            }
        } catch (IOException e) {
            // nom de machine inconnu : on n'affiche pas la note
        }
    }

    private static List<String> adresses() {
        List<String> res = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        res.add(a.getHostAddress());
                    }
                }
            }
        } catch (IOException e) {
            // pas d'interface lisible : liste vide
        }
        return res;
    }
}