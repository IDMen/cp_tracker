package dao;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
import model.*;
import util.DatabaseManager;

public class ContestDAO {

    // Règle métier : refus si un autre contest présentiel est au même moment
    public boolean existeChevauchement(int utilisateurId, Contest c)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM contests WHERE cree_par = ? "
                + "AND type = 'PRESENTIEL' AND id <> ? AND date_debut < ? "
                + "AND DATE_ADD(date_debut, INTERVAL duree_min MINUTE) > ?";
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setInt(1, utilisateurId);
            p.setInt(2, c.getId());
            p.setObject(3, c.getFin());
            p.setObject(4, c.getDebut());
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    // id = 0 : nouveau contest ; sinon modification
    public boolean enregistrer(int utilisateurId, ContestPresentiel c)
            throws SQLException {
        String sql = c.getId() == 0
                ? "INSERT INTO contests (nom, date_debut, duree_min, lieu, "
                  + "organisateur, cree_par, type) "
                  + "VALUES (?, ?, ?, ?, ?, ?, 'PRESENTIEL')"
                : "UPDATE contests SET nom = ?, date_debut = ?, duree_min = ?, "
                  + "lieu = ?, organisateur = ? WHERE cree_par = ? AND id = ?";
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setString(1, c.getNom());
            p.setObject(2, c.getDebut());
            p.setInt(3, c.getDureeMin());
            p.setString(4, c.getLieuAffiche());
            p.setString(5, c.getOrganisateurAffiche());
            p.setInt(6, utilisateurId);
            if (c.getId() != 0) p.setInt(7, c.getId());
            return p.executeUpdate() > 0;
        }
    }

    public boolean supprimer(int utilisateurId, int id) throws SQLException {
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(
                     "DELETE FROM contests WHERE id = ? AND cree_par = ?")) {
            p.setInt(1, id);
            p.setInt(2, utilisateurId);
            return p.executeUpdate() > 0;
        }
    }

    // Contests reçus de l'API : insérer, ou mettre à jour si déjà connus
    public void importer(List<ContestEnLigne> contests) throws SQLException {
        if (contests.isEmpty()) return;
        String sql = "INSERT INTO contests (plateforme, id_externe, lien, nom, "
                + "date_debut, duree_min, lieu, organisateur, id_codeforces, type) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'EN_LIGNE') "
                + "ON DUPLICATE KEY UPDATE nom = VALUES(nom), "
                + "date_debut = VALUES(date_debut), duree_min = VALUES(duree_min), "
                + "plateforme = VALUES(plateforme), id_externe = VALUES(id_externe), "
                + "lien = VALUES(lien), lieu = VALUES(lieu), organisateur = VALUES(organisateur)";
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            cnx.setAutoCommit(false);
            try {
                for (ContestEnLigne c : contests) {
                    p.setString(1, c.getPlateforme());
                    p.setString(2, c.getIdExterne());
                    p.setString(3, c.getLien());
                    p.setString(4, c.getNom());
                    p.setObject(5, c.getDebut());
                    p.setInt(6, c.getDureeMin());
                    p.setString(7, c.getLieuAffiche());
                    p.setString(8, c.getOrganisateurAffiche());
                    if ("Codeforces".equals(c.getPlateforme())) p.setInt(9, Integer.parseInt(c.getIdExterne()));
                    else p.setNull(9, Types.INTEGER);
                    p.addBatch();
                }
                p.executeBatch();
                cnx.commit();
            } catch (SQLException e) {
                cnx.rollback();
                throw e;
            }
        }
    }

    public List<Contest> trouverAVenir(int utilisateurId) throws SQLException {
        return trouverAVenir(utilisateurId, LocalDateTime.now(Contest.TUNIS));
    }

    public List<Contest> trouverAVenir(int utilisateurId, LocalDateTime maintenant) throws SQLException {
        String sql = "SELECT * FROM contests WHERE (cree_par = ? OR "
                + "type = 'EN_LIGNE') AND DATE_ADD(date_debut, INTERVAL "
                + "duree_min MINUTE) > ? ORDER BY date_debut, id";
        List<Contest> liste = new ArrayList<>();
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setInt(1, utilisateurId);
            p.setObject(2, maintenant);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) liste.add(lire(rs));
            }
        }
        return liste;
    }

    // Polymorphisme : la même méthode crée l'un ou l'autre type de contest
    static Contest lire(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String nom = rs.getString("nom");
        LocalDateTime debut = rs.getObject("date_debut", LocalDateTime.class);
        int duree = rs.getInt("duree_min");
        if ("EN_LIGNE".equals(rs.getString("type"))) {
            return new ContestEnLigne(id, nom, debut, duree,
                    rs.getString("plateforme"), rs.getString("id_externe"),
                    rs.getString("lien"), rs.getString("organisateur"));
        }
        return new ContestPresentiel(id, nom, debut, duree,
                rs.getString("lieu"), rs.getString("organisateur"));
    }
}
