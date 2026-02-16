package tn.esprit.utils;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DbConnection {
    private static DbConnection instance;
    private Connection connection;

    private static final String URL =
            "jdbc:mysql://localhost:3306/appwin?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";
    private static final String PASSWORD = "";

    private DbConnection() {
        try {
            connection = DriverManager.getConnection(URL, USER, PASSWORD);
            System.out.println("✅ Connexion MySQL réussie !");
        } catch (SQLException e) {
            System.out.println("❌ Erreur connexion MySQL : " + e.getMessage());
        }
    }

    public static DbConnection getInstance() {
        if (instance == null) instance = new DbConnection();
        return instance;
    }

    public Connection getConnection() {
        return connection;
    }
}