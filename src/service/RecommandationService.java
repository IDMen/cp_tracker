package service;

import dao.ProblemeDAO;
import dao.StatistiqueDAO;
import java.sql.SQLException;
import java.util.*;
import model.Probleme;
import model.Utilisateur;

// Propose des exercices selon le rating et les tags les moins travaillés
public class RecommandationService {

    private static final String[] TAGS = {"implementation", "math", "greedy",
        "strings", "brute force", "sortings", "binary search", "dp", "graphs"};
    private static final int NB_TAGS = 4;

    private final StatistiqueDAO statistiques = new StatistiqueDAO();
    private final ProblemeDAO problemes = new ProblemeDAO();

    public static int min(Utilisateur u) { return niveau(u) - 100; }
    public static int max(Utilisateur u) { return niveau(u) + 200; }

    // Sans rating, ou avec un rating très bas, on commence vers 900
    private static int niveau(Utilisateur u) {
        return u.getRatingActuel() == null ? 900
                : Math.max(900, u.getRatingActuel());
    }

    // Le tag à travailler est le premier tag de chaque problème retourné
    public List<Probleme> recommander(Utilisateur u) throws SQLException {
        Map<String, Integer> resolus = statistiques.resolusParTag(u.getId());
        List<String> tags = new ArrayList<>(Arrays.asList(TAGS));
        tags.sort(Comparator.comparingInt(t -> resolus.getOrDefault(t, 0)));

        Map<Integer, Probleme> choisis = new LinkedHashMap<>(); // sans doublon
        int utilises = 0;
        for (String tag : tags) {
            List<Probleme> trouves = new ArrayList<>(problemes.trouverParTag(
                    u.getId(), tag, min(u), max(u), true, 3));
            trouves.addAll(problemes.trouverParTag(
                    u.getId(), tag, 0, 0, false, 2));
            for (Probleme p : trouves) choisis.putIfAbsent(p.getId(), p);
            if (!trouves.isEmpty() && ++utilises == NB_TAGS) break;
        }
        return new ArrayList<>(choisis.values());
    }
}
