package util;

import java.sql.SQLException;

// Transforme une erreur SQL en message clair pour l'utilisateur
public class Messages {

    private Messages() { }

    public static String sql(SQLException e, String siDoublon) {
        String etat = e.getSQLState() == null ? "" : e.getSQLState();
        if (e.getErrorCode() == 1062) {
            return siDoublon;                       // contrainte UNIQUE
        }
        if (etat.startsWith("08")) {
            return "MySQL ne répond pas. Démarrez-le dans XAMPP.";
        }
        if (etat.startsWith("23")) {
            return "Valeur refusée par la base de données.";
        }
        return "Erreur SQL : " + e.getMessage();
    }

    public static String sql(SQLException e) {
        return sql(e, "Cet élément existe déjà.");
    }
}
