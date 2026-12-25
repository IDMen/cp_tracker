package dao;

import java.sql.*;
import java.util.*;
import model.Probleme;
import util.DatabaseManager;

public class ProblemeDAO implements ICrudDAO<Probleme> {

    // ==================== CRUD ====================
    @Override
    public boolean ajouter(Probleme pb) throws SQLException {
        try (Connection cnx = DatabaseManager.getConnection()) {
            cnx.setAutoCommit(false);
            try {
                inserer(cnx, pb);
                cnx.commit();
                return true;
            } catch (SQLException e) {
                cnx.rollback();
                throw e;
            }
        }
    }

    @Override
    public boolean modifier(Probleme pb) throws SQLException {
        String sql = "UPDATE problemes SET titre = ?, lien = ?, "
                + "difficulte = ?, difficulte_texte = ? WHERE id = ?";
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setString(1, pb.getTitre());
            p.setString(2, pb.getLien());
            p.setObject(3, pb.getDifficulte(), Types.INTEGER);
            p.setString(4, pb.getDifficulteTexte());
            p.setInt(5, pb.getId());
            return p.executeUpdate() > 0;
        }
    }

    @Override
    public boolean supprimer(int id) throws SQLException {
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(
                     "DELETE FROM problemes WHERE id = ?")) {
            p.setInt(1, id);
            return p.executeUpdate() > 0;
        }
    }

    @Override
    public List<Probleme> trouverTous() throws SQLException {
        List<Probleme> liste = new ArrayList<>();
        String sql = "SELECT p.*, GROUP_CONCAT(t.nom SEPARATOR ',') AS tags "
                + "FROM problemes p "
                + "LEFT JOIN probleme_tag pt ON pt.probleme_id = p.id "
                + "LEFT JOIN tags t ON t.id = pt.tag_id "
                + "GROUP BY p.id ORDER BY p.titre";
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql);
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) liste.add(lire(rs));
        }
        return liste;
    }

    // ==================== RECOMMANDATION ====================
    // Problèmes d'un tag, au bon niveau, ni résolus ni déjà dans la liste
    public List<Probleme> trouverParTag(int utilisateurId, String tag,
            int min, int max, boolean codeforces, int limite)
            throws SQLException {
        String sql = "SELECT p.*, t.nom AS tags FROM problemes p "
                + "JOIN probleme_tag pt ON pt.probleme_id = p.id "
                + "JOIN tags t ON t.id = pt.tag_id WHERE t.nom = ? "
                + (codeforces
                    ? "AND p.plateforme = 'Codeforces' AND p.difficulte BETWEEN ? AND ? "
                    : "AND p.plateforme <> 'Codeforces' ")
                + "AND NOT EXISTS (SELECT 1 FROM soumissions s "
                + "  WHERE s.probleme_id = p.id AND s.utilisateur_id = ? "
                + "  AND s.verdict = 'OK') "
                + "AND NOT EXISTS (SELECT 1 FROM liste_problemes l "
                + "  WHERE l.probleme_id = p.id AND l.utilisateur_id = ?) "
                + "ORDER BY p.difficulte, p.id DESC LIMIT ?";
        List<Probleme> liste = new ArrayList<>();
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            int i = 1;
            p.setString(i++, tag);
            if (codeforces) {
                p.setInt(i++, min);
                p.setInt(i++, max);
            }
            p.setInt(i++, utilisateurId);
            p.setInt(i++, utilisateurId);
            p.setInt(i, limite);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) liste.add(lire(rs));
            }
        }
        return liste;
    }

    // Enregistre en une transaction les problèmes reçus de l'API
    public int importer(List<Probleme> problemes) throws SQLException {
        try (Connection cnx = DatabaseManager.getConnection()) {
            cnx.setAutoCommit(false);
            try {
                Map<String, Integer> connus = codesCodeforces(cnx);
                int nouveaux = 0;
                for (Probleme pb : problemes) {
                    if (!connus.containsKey(pb.getCode())) {
                        connus.put(pb.getCode(), inserer(cnx, pb));
                        nouveaux++;
                    }
                }
                cnx.commit();
                return nouveaux;
            } catch (SQLException e) {
                cnx.rollback();
                throw e;
            }
        }
    }

    // ==================== OUTILS PARTAGÉS PAR LES DAO ====================
    // Ils reçoivent la connexion : ils font partie de la transaction en cours
    static int inserer(Connection cnx, Probleme pb) throws SQLException {
        String sql = "INSERT INTO problemes (plateforme, code_externe, titre, "
                + "lien, difficulte, difficulte_texte) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement p = cnx.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            p.setString(1, pb.getPlateforme());
            p.setString(2, pb.getCode());
            p.setString(3, pb.getTitre());
            p.setString(4, pb.getLien());
            p.setObject(5, pb.getDifficulte(), Types.INTEGER);
            p.setString(6, pb.getDifficulteTexte());
            p.executeUpdate();
            try (ResultSet cles = p.getGeneratedKeys()) {
                cles.next();
                pb.setId(cles.getInt(1));
            }
        }
        ajouterTags(cnx, pb.getId(), pb);
        return pb.getId();
    }

    static void completer(Connection cnx, int id, Probleme pb) throws SQLException {
        String niveaux = pb.sansDifficulte()
                ? "difficulte = ?, difficulte_texte = ?"
                : "difficulte = COALESCE(?, difficulte), difficulte_texte = COALESCE(?, difficulte_texte)";
        String sql = "UPDATE problemes SET titre = ?, lien = ?, " + niveaux + " WHERE id = ?";
        try (PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setString(1, pb.getTitre());
            p.setString(2, pb.getLien());
            p.setObject(3, pb.getDifficulte(), Types.INTEGER);
            p.setString(4, pb.getDifficulteTexte());
            p.setInt(5, id);
            p.executeUpdate();
        }
        ajouterTags(cnx, id, pb);
    }

    private static void ajouterTags(Connection cnx, int id, Probleme pb) throws SQLException {
        for (String tag : new LinkedHashSet<>(pb.getTags())) {
            try (PreparedStatement p = cnx.prepareStatement(
                    "INSERT IGNORE INTO tags (nom) VALUES (?)")) {
                p.setString(1, tag);
                p.executeUpdate();
            }
            try (PreparedStatement p = cnx.prepareStatement(
                    "INSERT IGNORE INTO probleme_tag (probleme_id, tag_id) "
                    + "SELECT ?, id FROM tags WHERE nom = ?")) {
                p.setInt(1, id);
                p.setString(2, tag);
                p.executeUpdate();
            }
        }
    }

    static Integer trouverId(Connection cnx, String plateforme, String code)
            throws SQLException {
        try (PreparedStatement p = cnx.prepareStatement("SELECT id FROM "
                + "problemes WHERE plateforme = ? AND code_externe = ?")) {
            p.setString(1, plateforme);
            p.setString(2, code);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    static Map<String, Integer> codesCodeforces(Connection cnx)
            throws SQLException {
        Map<String, Integer> codes = new HashMap<>();
        try (PreparedStatement p = cnx.prepareStatement("SELECT code_externe, "
                + "id FROM problemes WHERE plateforme = 'Codeforces'");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) codes.put(rs.getString(1), rs.getInt(2));
        }
        return codes;
    }

    static Probleme lire(ResultSet rs) throws SQLException {
        Probleme pb = new Probleme(rs.getInt("id"),
                rs.getString("plateforme"), rs.getString("code_externe"),
                rs.getString("titre"), rs.getString("lien"),
                entier(rs, "difficulte"));
        pb.setDifficulteTexte(rs.getString("difficulte_texte"));
        String tags = rs.getString("tags");
        if (tags != null) pb.getTags().addAll(Arrays.asList(tags.split(",")));
        return pb;
    }

    // getInt() retourne 0 pour NULL : ici on garde null
    static Integer entier(ResultSet rs, String colonne) throws SQLException {
        int v = rs.getInt(colonne);
        return rs.wasNull() ? null : v;
    }
}
