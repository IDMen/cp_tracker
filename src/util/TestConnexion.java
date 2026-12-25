package util;

import java.sql.Connection;
import java.sql.SQLException;

public class TestConnexion {

    public static void main(String[] args) {
        try (Connection cnx = DatabaseManager.getConnection()) {
            System.out.println("Connexion réussie à : " + cnx.getCatalog());
        } catch (SQLException e) {
            System.out.println("Échec : " + e.getMessage());
        }
    }
}
