package service;

import java.io.IOException;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import model.ContestEntrainement.Configuration;
import model.Duel;
import model.Duel.*;
import model.Utilisateur;
import util.DatabaseManager;

public class DuelTest {
    static final Utilisateur joueur = new Utilisateur(1, "qa1", "", "tourist", null, null, null);
    static final Utilisateur autre = new Utilisateur(2, "qa2", "", "Petr", null, null, null);
    static final Configuration config = new Configuration("Duel", 800, 1200, 2, 15, Set.of("math"), true);

    static class Api extends CodeforcesService {
        String a = "", b = "";
        boolean panne, incomplet;

        @Override protected Reponse telecharger(String methode) throws IOException {
            if (panne) throw new IOException("Hors ligne");
            String resultat;
            if (methode.startsWith("user.info")) {
                String h = methode.substring(methode.indexOf('=') + 1);
                resultat = h.equals("absent") ? "[]" : "[{\"handle\":\"" + h + "\"}]";
            } else if (methode.equals("problemset.problems")) {
                var liste = new StringJoiner(",");
                for (int i = 1; i <= 5; i++) liste.add("""
                        {"contestId":%d,"index":"A","name":"Exercice %d","rating":%d,"tags":["math"]}
                        """.formatted(i, i, 700 + i*100));
                resultat = "{\"problems\":[" + liste + "]}";
            } else {
                if (incomplet && !methode.contains("&from=1&")) throw new IOException("Page manquante");
                resultat = "[" + (!methode.contains("&from=1&") ? "" : methode.contains("tourist") ? a : b) + "]";
            }
            return new Reponse(200, "{\"status\":\"OK\",\"result\":" + resultat + "}");
        }
    }

    static String envoi(long id, int concours, long date, String handle, String verdict) {
        return """
            {"id":%d,"creationTimeSeconds":%d,"problem":{"contestId":%d,"index":"A"},
             "author":{"members":[{"handle":"%s"}]},"verdict":"%s"}
            """.formatted(id, date, concours, handle, verdict);
    }

    interface Test { void executer(String base, Statement s) throws Exception; }
    static void isoler(Test test) throws Exception {
        String base = "qa_liste_" + UUID.randomUUID().toString().replace("-", "");
        try (var cn = DatabaseManager.getConnection(); var admin = cn.createStatement()) {
            admin.execute("CREATE DATABASE " + base);
            try {
                cn.setCatalog(base);
                verifier(base.equals(cn.getCatalog()));
                try (var s = cn.createStatement()) {
                    for (String table : List.of("utilisateurs", "problemes", "probleme_tag", "tags",
                            "historique_rating", "soumissions", "contests", "participations", "liste_problemes"))
                        s.execute("CREATE TABLE " + table + " LIKE cp_tracker." + table);
                    for (String fichier : List.of("entrainement", "arene", "arene"))
                        for (String sql : Files.readString(Path.of("sql/" + fichier + ".sql")).split(";"))
                            if (!sql.isBlank()) s.execute(sql);
                    s.execute("INSERT INTO utilisateurs (nom_utilisateur,email,mot_de_passe_hash,sel,handle_cf)"
                            + " VALUES ('qa1','a@example.org','test','test','tourist'),"
                            + "('qa2','b@example.org','test','test','Petr')");
                    ImportBaseTest.isoler(base);
                    test.executer(base, s);
                }
            } finally {
                cn.setCatalog("cp_tracker");
                admin.execute("DROP DATABASE " + base);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 3) {
            ImportBaseTest.isoler(args[0]);
            var d = new DuelService().consulter(1, Integer.parseInt(args[1]));
            verifier(d.actif() && d.finPrevue() == Long.parseLong(args[2]) && d.problemes().size() == 2);
            verifier(d.restant(d.debut()+1) == 899 && d.restant(d.finPrevue()+10) == 0);
            return;
        }
        isoler(DuelTest::tester);
    }

    static void tester(String base, Statement s) throws Exception {
        Api api = new Api();
        var service = new DuelService(api);
        refuser(() -> service.verifier(joueur, "TOURIST"));
        refuser(() -> service.verifier(joueur, "absent"));
        refuser(() -> service.verifier(joueur, " "));
        refuser(() -> service.verifier(new Utilisateur(1,"","",null,null,null,null), "Petr"));
        verifier(service.verifier(joueur, "Petr").adversaire().rating() == null);
        for (var c : List.of(new Configuration("",1200,800,1,15,Set.of(),false),
                new Configuration("",800,900,11,15,Set.of(),false),
                new Configuration("",800,900,1,20,Set.of(),false),
                new Configuration("",800,800,2,15,Set.of(),false)))
            refuser(() -> service.enregistrer(joueur, null, "Petr", c));
        api.a = envoi(1, 1, 1, "tourist", "OK");
        api.b = envoi(2, 2, 2, "Petr", "OK");
        api.incomplet = true;
        refuser(() -> service.enregistrer(joueur, null, "Petr", config));
        verifier(service.liste(1).isEmpty());
        api.incomplet = false;
        int id = service.enregistrer(joueur, null, "Petr", config);
        Duel attente = service.consulter(1, id);
        verifier(attente.problemes().isEmpty() && attente.config().equals(config));
        service.enregistrer(joueur, attente, "autre", new Configuration("Duel", 800, 900, 1, 30, Set.of(), false));
        verifier(service.consulter(1, id).config().nombre() == 1);
        refuser(() -> service.demarrer(1, attente));
        service.enregistrer(joueur, service.consulter(1,id), "Petr", config);
        int second = service.enregistrer(joueur, null, "Petr", config);
        int different = service.enregistrer(autre, null, "tourist", config);
        refuser(() -> service.supprimer(2, id));
        refuser(() -> service.consulter(2, id));
        Duel d = service.demarrer(1, service.consulter(1,id));
        service.demarrer(2, service.consulter(2,different));
        refuser(() -> service.demarrer(1, service.consulter(1,second)));
        refuser(() -> service.supprimer(1, id));
        refuser(() -> service.enregistrer(joueur, d, "Petr", config));
        verifier(d.problemes().getFirst().concours() > 2 && d.problemes().getLast().concours() > 2);
        verifier(d.problemes().getFirst().difficulte() < d.problemes().getLast().difficulte());
        String java = ProcessHandle.current().info().command().orElseThrow();
        verifier(new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"),
                DuelTest.class.getName(), base, "" + id, "" + d.finPrevue()).inheritIO().start().waitFor() == 0);
        System.out.println("OK validation, migration, CRUD, exclusion, isolation, reprise JVM");
        int x = d.problemes().getFirst().concours(), y = d.problemes().getLast().concours();
        long t = d.debut() - 600;
        s.execute("UPDATE duels SET date_debut=" + t + ",date_fin_prevue=" + (t+900) + " WHERE id=" + id);
        String ok = envoi(3,x,t+302,"tourist","OK");
        api.a = String.join(",",ok,ok,envoi(4,x,t+10,"tourist","WRONG_ANSWER"),
                envoi(5,x,t+8,"tourist","COMPILATION_ERROR"), envoi(6,x,t+350,"tourist","WRONG_ANSWER"),
                envoi(7,y,t+20,"tourist","OK").replace("\"members\"", "\"teamId\":5,\"members\""),
                envoi(8,y,t+40,"other","OK"),envoi(9,y,t-1,"tourist","OK"),
                envoi(10,y,t+901,"tourist","OK"),envoi(11,y,t+50,"tourist","WRONG_ANSWER"),
                envoi(12,y,t+10,"tourist","OK").replace("\"A\"","\"B\""));
        api.b = envoi(14,x,t+420,"Petr","OK");
        Duel courant = service.synchroniser(1,id,false);
        verifier(courant.moi().equals(new Score(1,25)) && courant.autre().equals(new Score(1,7)));
        verifier(courant.problemes().getFirst().moi().tentatives() == 3);
        verifier(courant.problemes().getLast().moi().tentatives() == 1);
        service.synchroniser(1,id,false);
        verifier(compter(s,"duel_soumission") == 5);
        String tous = api.a;
        api.a = api.a.replace("\"id\":3,", "\"id\":30,");
        refuser(() -> service.synchroniser(1,id,false));
        api.a = tous;
        api.panne = true;
        refuser(() -> service.synchroniser(1,id,false));
        verifier(service.consulter(1,id).moi().equals(courant.moi()));
        s.execute("UPDATE duels SET date_fin_prevue=" + (t+500) + " WHERE id=" + id);
        refuser(() -> service.synchroniser(1,id,false));
        verifier(service.consulter(1,id).statut() == Statut.VERIFICATION);
        api.panne = false;
        api.a += "," + envoi(15,y,t+500,"tourist","TESTING");
        verifier(service.synchroniser(1,id,false).resultat() == null);
        api.a = api.a.replace("TESTING","OK");
        Duel fin = service.synchroniser(1,id,false);
        verifier(fin.resultat() == Resultat.VICTOIRE && fin.moi().equals(new Score(2,53)));
        verifier(DuelService.comparer(new Score(3,95), new Score(3,120)) == Resultat.VICTOIRE);
        verifier(DuelService.comparer(new Score(3,120), new Score(3,95)) == Resultat.DEFAITE);
        verifier(DuelService.comparer(new Score(2,40), new Score(2,40)) == Resultat.EGALITE);
        System.out.println("OK verdicts, penalites, doublons, panne, expiration et departage");
        api.a = api.b = "";
        service.demarrer(1,service.consulter(1,second));
        verifier(service.synchroniser(1,second,true).resultat() == Resultat.DEFAITE);
        int tmp = service.enregistrer(joueur,null,"Petr",config);
        service.supprimer(1,tmp);
        verifier(DuelService.statistiques(service.liste(1)).taux() == 50);
        int avant = compter(s,"problemes");
        service.supprimer(1,id);
        verifier(compter(s,"problemes") == avant && compter(s,"duel_soumission") == 0);
        verifier(DuelService.statistiques(service.liste(1)).equals(new DuelService.Stats(1,0,1)));
        verifier(service.consulter(2,different).actif());
        Duel complet = service.consulter(2,different);
        for (var p : complet.problemes()) {
            int n = p.concours();
            api.a += (api.a.isEmpty() ? "" : ",") + envoi(n,n,complet.debut(),"tourist","OK");
            api.b += (api.b.isEmpty() ? "" : ",") + envoi(100+n,n,complet.debut(),"Petr","OK");
        }
        verifier(service.synchroniser(2,different,false).resultat() == Resultat.EGALITE);
        System.out.println("OK abandon, statistiques, suppression et protection des donnees partagees");
    }

    static int compter(Statement s, String table) throws SQLException {
        try (var r = s.executeQuery("SELECT COUNT(*) FROM " + table)) { r.next(); return r.getInt(1); }
    }
    interface Action { void faire() throws Exception; }
    static void refuser(Action a) throws Exception {
        try { a.faire(); throw new AssertionError("Action non refusée"); }
        catch (IllegalStateException | IllegalArgumentException | IOException attendu) { }
    }
    static void verifier(boolean ok) { if (!ok) throw new AssertionError(); }
}
