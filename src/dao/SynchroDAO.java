package dao;

import java.sql.*;
import java.util.Map;
import model.*;
import util.DatabaseManager;

// Enregistre les données Codeforces d'un utilisateur : tout ou rien
public class SynchroDAO {

    public void enregistrer(int utilisateurId, DonneesCodeforces d)
            throws SQLException {
        try (Connection cnx = DatabaseManager.getConnection()) {
            cnx.setAutoCommit(false);                 // début de la transaction
            try {
                effacerSiHandleChange(cnx, utilisateurId, d.getHandle());
                majUtilisateur(cnx, utilisateurId, d);
                enregistrerHistorique(cnx, utilisateurId, d);
                enregistrerSoumissions(cnx, utilisateurId, d);
                cnx.commit();                         // tout est validé
            } catch (SQLException e) {
                cnx.rollback();                       // tout est annulé
                throw e;
            }
        }
    }

    // Les données d'un ancien handle ne doivent pas se mélanger au nouveau
    private void effacerSiHandleChange(Connection cnx, int id, String handle)
            throws SQLException {
        String ancien = null;
        try (PreparedStatement p = cnx.prepareStatement(
                "SELECT handle_cf FROM utilisateurs WHERE id = ?")) {
            p.setInt(1, id);
            try (ResultSet rs = p.executeQuery()) {
                if (rs.next()) ancien = rs.getString(1);
            }
        }
        if (handle.equalsIgnoreCase(ancien)) return;
        for (String table : new String[]{"soumissions", "historique_rating"}) {
            try (PreparedStatement p = cnx.prepareStatement(
                    "DELETE FROM " + table + " WHERE utilisateur_id = ?")) {
                p.setInt(1, id);
                p.executeUpdate();
            }
        }
    }

    private void majUtilisateur(Connection cnx, int id, DonneesCodeforces d)
            throws SQLException {
        try (PreparedStatement p = cnx.prepareStatement("UPDATE utilisateurs "
                + "SET handle_cf = ?, rating_actuel = ?, rating_max = ?, "
                + "rang = ? WHERE id = ?")) {
            p.setString(1, d.getHandle());
            p.setObject(2, d.getRating(), Types.INTEGER);
            p.setObject(3, d.getRatingMax(), Types.INTEGER);
            p.setString(4, d.getRang());
            p.setInt(5, id);
            p.executeUpdate();
        }
    }

    private void enregistrerHistorique(Connection cnx, int id,
            DonneesCodeforces d) throws SQLException {
        String sql = "INSERT INTO historique_rating (utilisateur_id, "
                + "contest_cf_id, nom_contest, classement, ancien_rating, "
                + "nouveau_rating, date_maj) VALUES (?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE classement = VALUES(classement), "
                + "ancien_rating = VALUES(ancien_rating), "
                + "nouveau_rating = VALUES(nouveau_rating)";
        try (PreparedStatement p = cnx.prepareStatement(sql)) {
            for (ChangementRating c : d.getHistorique()) {
                p.setInt(1, id);
                p.setInt(2, c.getContestId());
                p.setString(3, c.getNomContest());
                p.setInt(4, c.getClassement());
                p.setInt(5, c.getAncien());
                p.setInt(6, c.getNouveau());
                p.setTimestamp(7, Timestamp.valueOf(c.getDate()));
                p.executeUpdate();
            }
        }
    }

    private void enregistrerSoumissions(Connection cnx, int id,
            DonneesCodeforces d) throws SQLException {
        Map<String, Integer> connus = ProblemeDAO.codesCodeforces(cnx);
        String sql = "INSERT INTO soumissions (utilisateur_id, probleme_id, "
                + "id_codeforces, verdict, langage, date_soumission) "
                + "VALUES (?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE verdict = VALUES(verdict)";
        try (PreparedStatement p = cnx.prepareStatement(sql)) {
            for (Soumission s : d.getSoumissions()) {
                Integer pb = connus.get(s.getProbleme().getCode());
                if (pb == null) {
                    pb = ProblemeDAO.inserer(cnx, s.getProbleme());
                    connus.put(s.getProbleme().getCode(), pb);
                }
                p.setInt(1, id);
                p.setInt(2, pb);
                p.setLong(3, s.getIdCodeforces());
                p.setString(4, s.getVerdict());
                p.setString(5, s.getLangage());
                p.setTimestamp(6, Timestamp.valueOf(s.getDate()));
                p.executeUpdate();
            }
        }
    }
}
