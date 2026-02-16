package services;

import models.AppUser;
import utils.MyDatabase;
import utils.PasswordHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class UserService {

    private final Connection connection;

    public UserService() {
        connection = MyDatabase.getInstance().getConnection();
    }

    public AppUser login(String email, String password) {
        String sql = "SELECT id, nom, prenom, email, password_hash, role FROM `user` WHERE email = ? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;

                String storedHash = rs.getString("password_hash");
                if (!PasswordHasher.verify(password, storedHash)) return null;

                return new AppUser(
                        rs.getInt("id"),
                        rs.getString("nom"),
                        rs.getString("prenom"),
                        rs.getString("email"),
                        rs.getString("role")
                );
            }
        } catch (Exception e) {
            System.err.println("Erreur login user: " + e.getMessage());
            return null;
        }
    }
}