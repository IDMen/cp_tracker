package service;

import dao.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
import model.*;
import util.DatabaseManager;

public class ContestBaseTest {
    private static final ContestDAO contests = new ContestDAO();
    private static final ParticipationDAO resultats = new ParticipationDAO();
    private static final LocalDateTime debut = LocalDateTime.of(2031, 6, 1, 12, 0);

    public static void main(String[] args) throws Exception {
        if (args.length == 1) {
            ImportBaseTest.isoler(args[0]);
            verifierDonnees();
            return;
        }
        String base = "qa_liste_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection c = DatabaseManager.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE DATABASE " + base);
            try {
                for (String table : List.of("contests", "participations")) {
                    s.execute("CREATE TABLE " + base + "." + table + " LIKE cp_tracker." + table);
                }
                ImportBaseTest.isoler(base);
                tester();
                String java = ProcessHandle.current().info().command().orElseThrow();
                int code = new ProcessBuilder(java, "-Duser.timezone=Asia/Tokyo", "-cp",
                        System.getProperty("java.class.path"), ContestBaseTest.class.getName(), base)
                        .inheritIO().start().waitFor();
                if (code != 0) throw new AssertionError();
            } finally {
                s.execute("DROP DATABASE " + base);
            }
        }
    }

    private static void tester() throws Exception {
        var local = new ContestPresentiel(0, "École", debut.plusDays(1), 90, "Tunis", "Club");
        contests.enregistrer(1, local);
        var cf = new ContestEnLigne(0, "Initial", debut, 60, "Codeforces", "123",
                "https://codeforces.com/contest/123", "Codeforces");
        var chef = new ContestEnLigne(0, "Autre", debut.plusHours(2), 90, "CodeChef", "123",
                "https://www.codechef.com/TEST", "CodeChef");
        var at = new ContestEnLigne(0, "Test", debut.plusHours(3), 100, "AtCoder", "test-123",
                "https://atcoder.jp/contests/test-123", "AtCoder");
        contests.importer(List.of(chef, cf, at));
        List<Contest> avant = contests.trouverAVenir(1, debut.minusDays(1));
        verifier(avant.size() == 4 && avant.getFirst().getNom().equals("Initial"));
        verifier(contests.trouverAVenir(2, debut.minusDays(1)).size() == 3);
        verifier(resultats.trouverTermines(1, debut.plusMinutes(59)).isEmpty());
        verifier(resultats.trouverTermines(1, debut.plusHours(1)).size() == 1);
        resultats.enregistrer(1, new Participation(avant.getFirst(), 7, 2, 4, "Premier"));
        resultats.enregistrer(1, new Participation(avant.getFirst(), 5, 3, 4, "Fini"));
        resultats.enregistrer(1, new Participation(avant.getLast(), 8, 1, 3, "Local"));
        var modifie = new ContestEnLigne(0, "Modifié", debut.plusMinutes(15), 75, "Codeforces",
                "123", cf.getLien(), "Organisateur");
        for (int i = 0; i < 2; i++) contests.importer(List.of(modifie, chef, at));
        contests.importer(List.of());
        List<Contest> apres = contests.trouverAVenir(1, debut.minusDays(1));
        verifier(avant.stream().map(Contest::getId).toList().equals(apres.stream().map(Contest::getId).toList()));
        verifierDonnees();
        System.out.println("OK - actualisations, identifiants, présentiel et résultats conservés");
    }

    private static void verifierDonnees() throws SQLException {
        var liste = contests.trouverAVenir(1, debut);
        verifier(liste.size() == 4 && liste.getLast() instanceof ContestPresentiel);
        verifier(liste.get(2).getLieuAffiche().equals("AtCoder"));
        verifier(liste.getFirst().getDebut().equals(debut.plusMinutes(15)));
        verifier(liste.getFirst().getNom().equals("Modifié") && liste.getFirst().getDureeMin() == 75);
        verifier(liste.getFirst().getOrganisateurAffiche().equals("Organisateur"));
        verifier(contests.trouverAVenir(1, debut.plusMinutes(90)).size() == 3);
        var finis = resultats.trouverTermines(1, debut.plusDays(2));
        verifier(finis.size() == 4 && finis.getFirst().getRemarque().equals("Local"));
        verifier(finis.getLast().getClassement() == 5 && finis.getLast().getTauxReussite() == 75);
        verifier(resultats.trouverTermines(2, debut.plusDays(2)).getLast().getClassement() == null);
        System.out.println("OK - relecture, tri, fin de contest et résultats personnels");
    }

    private static void verifier(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
