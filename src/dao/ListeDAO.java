package dao;

import java.sql.*;
import java.util.*;
import model.*;
import util.DatabaseManager;

// La liste personnelle de problèmes d'un utilisateur
public class ListeDAO {

    // Crée le problème s'il n'existe pas, puis l'ajoute à la liste
    public void ajouter(int utilisateurId, Probleme pb, String remarque)
            throws SQLException {
        ajouter(utilisateurId, pb, remarque, Statut.A_FAIRE);
    }

    public void ajouter(int utilisateurId, Probleme pb, String remarque, Statut statut)
            throws SQLException {
        try (Connection cnx = DatabaseManager.getConnection()) {
            cnx.setAutoCommit(false);
            try {
                Integer id = ProblemeDAO.trouverId(cnx, pb.getPlateforme(),
                        pb.getCode());
                if (id == null) id = ProblemeDAO.inserer(cnx, pb);
                else if (pb.getId() == 0) ProblemeDAO.completer(cnx, id, pb);
                try (PreparedStatement p = cnx.prepareStatement(
                        "INSERT INTO liste_problemes (utilisateur_id, "
                        + "probleme_id, remarque, statut) VALUES (?, ?, ?, ?)")) {
                    p.setInt(1, utilisateurId);
                    p.setInt(2, id);
                    p.setString(3, remarque);
                    p.setString(4, statut.name());
                    p.executeUpdate();
                }
                cnx.commit();
            } catch (SQLException e) {
                cnx.rollback();
                throw e;
            }
        }
    }

    // Recherche par titre ou par tag ; statut null = tous les statuts
    public List<ElementListe> rechercher(int utilisateurId, String texte,
            Statut statut) throws SQLException {
        String sql = "SELECT l.id AS liste_id, l.statut, l.remarque, p.*, "
                + "GROUP_CONCAT(t.nom SEPARATOR ',') AS tags "
                + "FROM liste_problemes l "
                + "JOIN problemes p ON p.id = l.probleme_id "
                + "LEFT JOIN probleme_tag pt ON pt.probleme_id = p.id "
                + "LEFT JOIN tags t ON t.id = pt.tag_id "
                + "WHERE l.utilisateur_id = ? "
                + (statut == null ? "" : "AND l.statut = ? ")
                + "GROUP BY l.id, p.id "
                + "HAVING p.titre LIKE ? OR tags LIKE ? "
                + "ORDER BY l.statut, l.id DESC";
        List<ElementListe> liste = new ArrayList<>();
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            int i = 1;
            p.setInt(i++, utilisateurId);
            if (statut != null) p.setString(i++, statut.name());
            p.setString(i++, "%" + texte + "%");
            p.setString(i, "%" + texte + "%");
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    liste.add(new ElementListe(rs.getInt("liste_id"),
                            ProblemeDAO.lire(rs),
                            Statut.valueOf(rs.getString("statut")),
                            rs.getString("remarque")));
                }
            }
        }
        return liste;
    }

    public boolean modifier(ElementListe e) throws SQLException {
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement("UPDATE "
                     + "liste_problemes SET statut = ?, remarque = ? "
                     + "WHERE id = ?")) {
            p.setString(1, e.getStatut().name());
            p.setString(2, e.getRemarque());
            p.setInt(3, e.getId());
            return p.executeUpdate() > 0;
        }
    }

    public boolean supprimer(int id) throws SQLException {
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(
                     "DELETE FROM liste_problemes WHERE id = ?")) {
            p.setInt(1, id);
            return p.executeUpdate() > 0;
        }
    }
}
