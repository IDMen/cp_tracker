package dao;

import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import model.*;
import util.DatabaseManager;

// Requêtes de lecture avec COUNT, GROUP BY et jointures
public class StatistiqueDAO {

    public Map<String, Integer> resolusParTag(int id) throws SQLException {
        return compter("SELECT t.nom, COUNT(DISTINCT s.probleme_id) "
                + "FROM soumissions s "
                + "JOIN probleme_tag pt ON pt.probleme_id = s.probleme_id "
                + "JOIN tags t ON t.id = pt.tag_id "
                + "WHERE s.utilisateur_id = ? AND s.verdict = 'OK' "
                + "GROUP BY t.nom ORDER BY 2 DESC, t.nom", id);
    }

    public Map<String, Integer> resolusParDifficulte(int id)
            throws SQLException {
        return compter("SELECT p.difficulte, COUNT(DISTINCT p.id) "
                + "FROM soumissions s JOIN problemes p ON p.id = s.probleme_id "
                + "WHERE s.utilisateur_id = ? AND s.verdict = 'OK' "
                + "AND p.difficulte IS NOT NULL "
                + "GROUP BY p.difficulte ORDER BY p.difficulte", id);
    }

    public Map<String, Integer> verdicts(int id) throws SQLException {
        return compter("SELECT verdict, COUNT(*) FROM soumissions "
                + "WHERE utilisateur_id = ? GROUP BY verdict "
                + "ORDER BY 2 DESC", id);
    }

    // Clé : date au format 2026-12-24
    public Map<String, Integer> soumissionsParJour(int id)
            throws SQLException {
        return compter("SELECT DATE_FORMAT(date_soumission, '%Y-%m-%d'), "
                + "COUNT(*) FROM soumissions WHERE utilisateur_id = ? "
                + "GROUP BY 1 ORDER BY 1", id);
    }

    public int nbResolus(int id) throws SQLException {
        return compter("SELECT 'n', COUNT(DISTINCT probleme_id) "
                + "FROM soumissions WHERE utilisateur_id = ? "
                + "AND verdict = 'OK'", id).get("n");
    }

    private Map<String, Integer> compter(String sql, int id)
            throws SQLException {
        Map<String, Integer> resultat = new LinkedHashMap<>();
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setInt(1, id);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) resultat.put(rs.getString(1), rs.getInt(2));
            }
        }
        return resultat;
    }

    public List<ChangementRating> historiqueRating(int id)
            throws SQLException {
        List<ChangementRating> liste = new ArrayList<>();
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement("SELECT * FROM "
                     + "historique_rating WHERE utilisateur_id = ? "
                     + "ORDER BY date_maj")) {
            p.setInt(1, id);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    liste.add(new ChangementRating(rs.getInt("contest_cf_id"),
                            rs.getString("nom_contest"),
                            rs.getInt("classement"),
                            rs.getInt("ancien_rating"),
                            rs.getInt("nouveau_rating"),
                            rs.getTimestamp("date_maj").toLocalDateTime()));
                }
            }
        }
        return liste;
    }

    public List<Soumission> dernieresSoumissions(int id, int limite)
            throws SQLException {
        List<Soumission> liste = new ArrayList<>();
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement("SELECT s.*, "
                     + "p.plateforme, p.code_externe, p.titre, p.lien, "
                     + "p.difficulte FROM soumissions s "
                     + "JOIN problemes p ON p.id = s.probleme_id "
                     + "WHERE s.utilisateur_id = ? "
                     + "ORDER BY s.date_soumission DESC LIMIT ?")) {
            p.setInt(1, id);
            p.setInt(2, limite);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    Probleme pb = new Probleme(rs.getInt("probleme_id"),
                            rs.getString("plateforme"),
                            rs.getString("code_externe"),
                            rs.getString("titre"), rs.getString("lien"),
                            ProblemeDAO.entier(rs, "difficulte"));
                    liste.add(new Soumission(rs.getLong("id_codeforces"), pb,
                            rs.getString("verdict"), rs.getString("langage"),
                            rs.getTimestamp("date_soumission")
                                    .toLocalDateTime()));
                }
            }
        }
        return liste;
    }
}
