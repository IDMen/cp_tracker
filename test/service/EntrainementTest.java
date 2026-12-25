package service;

import dao.ContestEntrainementDAO;
import java.io.IOException;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import model.*;
import model.ContestEntrainement.Configuration;
import service.CodeforcesService.Envoi;
import util.DatabaseManager;

// Test réseau autonome. Toutes les écritures sont isolées dans une base temporaire.
public class EntrainementTest {
    private static final Utilisateur joueur = new Utilisateur(1, "qa1", "", "tourist", null, null, null);
    private static final EntrainementService service = new EntrainementService();
    private static final ContestEntrainementDAO dao = new ContestEntrainementDAO();

    public static void main(String[] args) throws Exception {
        if (args.length == 3) {
            ImportBaseTest.isoler(args[0]);
            var c = service.consulter(1, Integer.parseInt(args[1])).contest();
            verifier(c.actif() && c.finPrevue() == Long.parseLong(args[2]));
            verifier(c.restant(c.debut() + 42) == 858 && c.restant(c.finPrevue() + 1) == 0);
            System.out.println("OK reprise dans une autre JVM");
            return;
        }
        String base = "qa_liste_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection cn = DatabaseManager.getConnection(); Statement admin = cn.createStatement()) {
            admin.execute("CREATE DATABASE " + base);
            cn.setCatalog(base);
            try (Statement s = cn.createStatement()) {
                verifier(base.equals(cn.getCatalog()));
                for (String table : List.of("utilisateurs", "problemes", "probleme_tag", "tags",
                        "historique_rating", "soumissions", "contests", "participations"))
                    s.execute("CREATE TABLE " + table + " LIKE cp_tracker." + table);
                for (String sql : Files.readString(Path.of("sql/entrainement.sql")).split(";"))
                    if (!sql.isBlank()) s.execute(sql);
                s.execute("INSERT INTO utilisateurs (nom_utilisateur,email,mot_de_passe_hash,sel,handle_cf)"
                        + " VALUES ('qa1','a@example.org','test','test','tourist'),"
                        + "('qa2','b@example.org','test','test','Petr')");
                ImportBaseTest.isoler(base);
                tester(base, s);
            } finally {
                cn.setCatalog("cp_tracker");
                admin.execute("DROP DATABASE " + base);
            }
        }
    }

    private static void tester(String base, Statement s) throws Exception {
        var api = new CodeforcesService();
        var tags = api.tags();
        verifier(tags.containsAll(Set.of("dp", "math", "graphs", "trees")));
        List<Probleme> catalogue = api.problemes(800, 3500);
        System.out.println("Catalogue " + catalogue.size() + ", tags " + tags.size());
        List<Envoi> historique = api.envois("tourist", 0);
        verifier(historique.size() > 1000);
        System.out.println("Historique paginé " + historique.size());
        var config = new Configuration("Sélection", 1200, 1600, 5, 90, Set.of("dp", "graphs"), true);
        int id = service.enregistrer(joueur, null, config);
        var avant = service.consulter(1, id);
        verifier(avant.problemes().isEmpty() && avant.contest().config().equals(config));
        String codes = codes(s, id);
        var modif = new Configuration("Nouveau", 1200, 1600, 5, 15, config.tags(), true);
        service.enregistrer(joueur, avant.contest(), modif);
        verifier(codes.equals(codes(s, id)));
        var c = dao.trouver(1, id);
        var impossible = new Configuration("Rare", 3500, 3500, 15, 15, Set.of("chinese remainder theorem"), false);
        try {
            service.enregistrer(joueur, c, impossible);
            throw new AssertionError();
        } catch (IllegalArgumentException e) {
            verifier(EntrainementService.INSUFFISANT.equals(e.getMessage()));
        }
        verifier(c.equals(dao.trouver(1, id)) && codes.equals(codes(s, id)));
        var autre = new Configuration("Autre", 800, 1000, 3, 30, Set.of(), false);
        int second = service.enregistrer(joueur, null, autre);
        service.enregistrer(joueur, dao.trouver(1, second), modifSansExclusion());
        verifier(codes(s, second).split(",").length == 2);
        var detail = service.demarrer(joueur, c);
        var actif = detail.contest();
        verifier(actif.actif() && detail.problemes().size() == 5);
        Set<String> uniques = new HashSet<>();
        int niveau = 1100;
        for (var p : detail.problemes()) {
            verifier(p.difficulte() > niveau && p.difficulte() <= 1600);
            niveau = p.difficulte();
            verifier(uniques.add(p.lien()) && (p.tags().contains("dp") || p.tags().contains("graphs")));
            verifier(historique.stream().noneMatch(e -> "OK".equals(e.verdict())
                    && e.concours() == p.concours() && e.indice().equals(p.indice())));
        }
        System.out.println("OK génération, tags, niveaux, exclusion, unicité, consultation et modification");
        refuser(() -> service.demarrer(joueur, dao.trouver(1, second)));
        refuser(() -> service.enregistrer(joueur, actif, autre));
        refuser(() -> service.supprimer(1, id));
        refuser(() -> service.supprimer(2, second));
        refuser(() -> service.consulter(2, id));
        verifier(dao.problemes(2, id).isEmpty());
        int copie = dao.enregistrer(2, null, autre, EntrainementService.choisir(autre, catalogue, List.of()));
        dao.demarrer(2, dao.trouver(2, copie));
        verifier(dao.trouver(2, copie).actif());
        String java = ProcessHandle.current().info().command().orElseThrow();
        verifier(new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"),
                EntrainementTest.class.getName(), base, "" + id, "" + actif.finPrevue())
                .inheritIO().start().waitFor() == 0);
        ui.EntrainementSwingTest.verifier(joueur, avant, detail);
        var fin = service.synchroniser(1, id, true);
        verifier(fin.contest().statut() == StatutEntrainement.TERMINE);
        service.supprimer(1, id);
        verifier(codes(s, id) == null && dao.trouver(2, copie).actif());
        service.supprimer(1, second);
        System.out.println("OK suppression, fin manuelle, verrou actif et isolation");
        testerVerdicts(s, catalogue, historique);
    }

    private static Configuration modifSansExclusion() {
        return new Configuration("Modifié", 1700, 1900, 2, 15, Set.of(), false);
    }

    private static void testerVerdicts(Statement s, List<Probleme> catalogue, List<Envoi> historique)
            throws Exception {
        Map<String, Probleme> disponibles = new HashMap<>();
        for (var p : catalogue) disponibles.put(p.getCode(), p);
        for (Envoi ok : historique) {
            if (!"OK".equals(ok.verdict())) continue;
            Probleme p = disponibles.get(ok.concours() + ok.indice());
            if (p == null) continue;
            var erreur = historique.stream().filter(e -> e.concours() == ok.concours()
                    && e.indice().equals(ok.indice()) && "WRONG_ANSWER".equals(e.verdict())
                    && e.date() < ok.date() && e.date() > ok.date()-900).findFirst();
            if (erreur.isEmpty()) continue;
            long debut = erreur.get().date();
            for (long limite : List.of(ok.date()-1, ok.date())) {
                var config = new Configuration("Verdicts", 800, 3500, 1, 15, Set.of(), false);
                int id = dao.enregistrer(1, null, config, List.of(p));
                dao.demarrer(1, dao.trouver(1, id));
                s.execute("UPDATE contests_entrainement SET date_debut=" + debut
                        + ", date_fin_prevue=" + limite + " WHERE id=" + id);
                var horsLigne = new EntrainementService(new CodeforcesService() {
                    @Override protected Reponse telecharger(String methode) throws IOException {
                        throw new IOException("Hors ligne");
                    }
                });
                try {
                    horsLigne.synchroniser(1, id, false);
                    throw new AssertionError();
                } catch (IOException e) {
                    var c = dao.trouver(1, id);
                    verifier(c.statut() == StatutEntrainement.EXPIRE && c.aSynchroniser());
                }
                var d = service.synchroniser(1, id, false);
                var pb = d.problemes().getFirst();
                verifier(!EntrainementService.correspond(ok, pb, ok.date()+1, ok.date()+10));
                verifier(pb.tentatives() == historique.stream()
                        .filter(e -> EntrainementService.correspond(e, pb, debut, limite)).count());
                if (limite == ok.date()) {
                    verifier(d.contest().taux() == 100.0 && pb.statut().equals("Résolu")
                            && d.contest().statut() == StatutEntrainement.TERMINE);
                } else verifier(d.contest().statut() == StatutEntrainement.EXPIRE && pb.statut().equals("Tenté"));
            }
            System.out.println("OK panne, expiration, reprise, verdicts réels et bornes temporelles");
            return;
        }
        throw new AssertionError("Aucune paire de soumissions disponible");
    }

    private static String codes(Statement s, int id) throws SQLException {
        try (ResultSet r = s.executeQuery("SELECT GROUP_CONCAT(probleme_id ORDER BY lettre) "
                + "FROM contest_entrainement_probleme WHERE contest_entrainement_id=" + id)) {
            r.next();
            return r.getString(1);
        }
    }

    interface Action { void faire() throws Exception; }
    private static void refuser(Action a) throws Exception {
        try {
            a.faire();
            throw new AssertionError();
        } catch (IllegalStateException | IllegalArgumentException attendu) { }
    }

    private static void verifier(boolean condition) {
        if (!condition) throw new AssertionError();
    }
}
