package util;

import java.sql.*;

public class DatabaseManager {

    private static final String URL =
            "jdbc:mysql://localhost:3307/cp_tracker";
    private static final String USER = "root";
    private static final String PASSWORD = "";

    private DatabaseManager() { }

    // Une nouvelle connexion à chaque appel : le DAO la ferme
    // lui-même grâce au try-with-resources.
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
