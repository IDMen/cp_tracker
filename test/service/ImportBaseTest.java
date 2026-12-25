package service;

import dao.*;
import java.sql.*;
import java.util.*;
import model.*;
import util.DatabaseManager;

// Exécuter séparément. Les deux JVM utilisent uniquement une base de test temporaire.
public class ImportBaseTest {
    public static void main(String[] args) throws Exception {
        if (args.length == 1) {
            isoler(args[0]);
            verifierListe();
            return;
        }
        String base = "qa_liste_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection c = DatabaseManager.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE DATABASE " + base);
            try {
                for (String table : List.of("utilisateurs", "problemes", "liste_problemes",
                        "probleme_tag", "tags", "historique_rating", "soumissions")) {
                    s.execute("CREATE TABLE " + base + "." + table + " LIKE cp_tracker." + table);
                }
                s.execute("INSERT INTO " + base + ".utilisateurs "
                        + "(nom_utilisateur,email,mot_de_passe_hash,sel) VALUES "
                        + "('qa1','a@example.org','test','test'),('qa2','b@example.org','test','test')");
                isoler(base);
                remplir();
                String java = ProcessHandle.current().info().command().orElseThrow();
                int code = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"),
                        ImportBaseTest.class.getName(), base).inheritIO().start().waitFor();
                if (code != 0) throw new AssertionError("Relecture");
            } finally {
                s.execute("DROP DATABASE " + base);
            }
        }
    }

    static void isoler(String base) throws SQLException {
        if (!base.matches("qa_liste_[a-f0-9]{32}")) throw new IllegalArgumentException();
        for (Driver d : DriverManager.drivers().toList()) DriverManager.deregisterDriver(d);
        DriverManager.registerDriver(new com.mysql.cj.jdbc.NonRegisteringDriver() {
            @Override
            public Connection connect(String url, Properties infos) throws SQLException {
                Connection c = super.connect(url, infos);
                c.setCatalog(base);
                if (!base.equals(c.getCatalog())) throw new SQLException("Base de test introuvable");
                return c;
            }
        });
    }

    private static void remplir() throws Exception {
        var service = new ImportProblemeService();
        var liste = new ListeDAO();
        String[] urls = {"https://codeforces.com/problemset/problem/4/A",
                "https://leetcode.com/problems/two-sum/", "https://cses.fi/problemset/task/1068/",
                "https://www.codechef.com/problems/FLOW001", "https://atcoder.jp/contests/abc100/tasks/abc100_a"};
        for (int i = 0; i < urls.length; i++) {
            liste.ajouter(1, service.importer(urls[i]), "note " + i, Statut.values()[i % 3]);
        }
        for (String url : List.of("https://codeforces.com/contest/4/problem/A/?a=b#test",
                urls[1] + "description/", urls[2], urls[3], urls[4])) {
            try {
                liste.ajouter(1, service.importer(url), "doublon");
                throw new AssertionError(url);
            } catch (SQLException e) {
                if (e.getErrorCode() != 1062) throw e;
            }
        }
        var utilisateurs = new UtilisateurDAO();
        var recommandations = new RecommandationService().recommander(utilisateurs.trouverParId(2));
        Probleme pb = recommandations.stream().filter(p -> p.getCode().equals("4A")).findFirst().orElseThrow();
        liste.ajouter(2, pb, "");
        if (liste.rechercher(2, "", Statut.A_FAIRE).size() != 1) throw new AssertionError();
        try (Connection c = DatabaseManager.getConnection(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT COUNT(*) FROM problemes")) {
            r.next();
            if (r.getInt(1) != 5) throw new AssertionError("Doublons");
        }
        System.out.println("OK - cinq imports, doublons, partage, recommandations");
        var cf = new CodeforcesService();
        if (cf.problemes(800, 900).isEmpty()) throw new AssertionError();
        var donnees = cf.charger("tourist");
        new SynchroDAO().enregistrer(2, donnees);
        if (new StatistiqueDAO().historiqueRating(2).size() != donnees.getHistorique().size()
                || new StatistiqueDAO().dernieresSoumissions(2, 1).isEmpty()) throw new AssertionError();
        System.out.println("OK - synchronisation Codeforces");
    }

    private static void verifierListe() throws SQLException {
        var dao = new ListeDAO();
        if (dao.rechercher(1, "", null).size() != 5
                || dao.rechercher(1, "math", Statut.A_FAIRE).size() != 1
                || dao.rechercher(1, "Weird", Statut.RESOLU).size() != 1
                || dao.rechercher(1, "Two Sum", Statut.RESOLU).size() != 0) throw new AssertionError();
        var element = dao.rechercher(1, "Hash Table", Statut.EN_COURS).getFirst();
        try (Connection c = DatabaseManager.getConnection(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT COUNT(*), COUNT(difficulte), COUNT(difficulte_texte) "
                     + "FROM problemes WHERE plateforme IN ('AtCoder','CSES')")) {
            r.next();
            if (r.getInt(1) != 2 || r.getInt(2) != 0 || r.getInt(3) != 0) throw new AssertionError();
        }
        if (!"Easy".equals(element.getProbleme().getDifficulteAffichee())
                || !"note 1".equals(element.getRemarque())) throw new AssertionError();
        System.out.println("OK - seconde JVM, statuts, recherche, tags, remarque, difficulté");
    }
}
