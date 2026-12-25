package dao;

import java.security.GeneralSecurityException;
import java.sql.*;
import model.Utilisateur;
import service.CodeforcesService.HandleVerifie;
import util.DatabaseManager;
import util.MotDePasse;

public class UtilisateurDAO {

    public boolean inscrire(HandleVerifie handle, String email, String motDePasse)
            throws SQLException, GeneralSecurityException {
        String sql = "INSERT INTO utilisateurs (nom_utilisateur, email, "
                + "mot_de_passe_hash, sel, handle_cf) VALUES (?, ?, ?, ?, ?)";
        String sel = MotDePasse.genererSel();
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setString(1, handle.valeur());
            p.setString(2, email);
            p.setString(3, MotDePasse.hacher(motDePasse, sel));
            p.setString(4, sel);
            p.setString(5, handle.valeur());
            return p.executeUpdate() > 0;
        }
    }

    // Retourne null si le nom ou le mot de passe est faux
    public Utilisateur connecter(String nom, String motDePasse)
            throws SQLException, GeneralSecurityException {
        String sql = "SELECT * FROM utilisateurs WHERE nom_utilisateur = ?";
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setString(1, nom);
            try (ResultSet rs = p.executeQuery()) {
                if (rs.next() && MotDePasse.verifier(motDePasse,
                        rs.getString("sel"), rs.getString("mot_de_passe_hash"))) {
                    return lire(rs);
                }
            }
        }
        return null;
    }

    public Utilisateur trouverParId(int id) throws SQLException {
        String sql = "SELECT * FROM utilisateurs WHERE id = ?";
        try (Connection cnx = DatabaseManager.getConnection();
             PreparedStatement p = cnx.prepareStatement(sql)) {
            p.setInt(1, id);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? lire(rs) : null;
            }
        }
    }

    private Utilisateur lire(ResultSet rs) throws SQLException {
        return new Utilisateur(rs.getInt("id"),
                rs.getString("nom_utilisateur"), rs.getString("email"),
                rs.getString("handle_cf"),
                ProblemeDAO.entier(rs, "rating_actuel"),
                ProblemeDAO.entier(rs, "rating_max"), rs.getString("rang"));
    }
}
