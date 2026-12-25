package dao;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
import model.Participation;
import model.Contest;
import util.DatabaseManager;

public class ParticipationDAO {

    // LEFT JOIN : on voit aussi les contests terminés sans résultat saisi
    public List<Participation> trouverTermines(int utilisateurId)
            throws SQLException {
        return trouverTermines(utilisateurId, LocalDateTime.now(Contest.TUNIS));
    }

    public List<Participation> trouverTermines(int utilisateurId, LocalDateTime maintenant)
            throws SQLException {
        String sql = "SELECT c.*, pa.classement, pa.nb_resolus, "
                + "pa.nb_problemes, pa.remarque FROM contests c "
                + "LEFT JOIN participations pa ON pa.contest_id = c.id "
                + "AND pa.utilisateur_id = ? "
                + "WHERE (c.cree_par = ? OR c.type = 'EN_LIGNE') AND "
                + "DATE_ADD(c.date_debut, INTERVAL c.duree_min MINUTE) <= ? "
                + "ORDER BY c.date_debut DESC";
        List<Participation> liste = new ArrayList<>();
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setInt(1, utilisateurId);
            p.setInt(2, utilisateurId);
            p.setObject(3, maintenant);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    liste.add(new Participation(ContestDAO.lire(rs),
                            ProblemeDAO.entier(rs, "classement"),
                            ProblemeDAO.entier(rs, "nb_resolus"),
                            ProblemeDAO.entier(rs, "nb_problemes"),
                            rs.getString("remarque")));
                }
            }
        }
        return liste;
    }

    public void enregistrer(int utilisateurId, Participation r)
            throws SQLException {
        String sql = "INSERT INTO participations (utilisateur_id, contest_id, "
                + "classement, nb_resolus, nb_problemes, remarque) "
                + "VALUES (?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE "
                + "classement = VALUES(classement), "
                + "nb_resolus = VALUES(nb_resolus), "
                + "nb_problemes = VALUES(nb_problemes), "
                + "remarque = VALUES(remarque)";
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setInt(1, utilisateurId);
            p.setInt(2, r.getContest().getId());
            p.setInt(3, r.getClassement());
            p.setInt(4, r.getNbResolus());
            p.setInt(5, r.getNbProblemes());
            p.setString(6, r.getRemarque());
            p.executeUpdate();
        }
    }
}
