package services;

import models.AnnonceSortie;
import models.StatutAnnonceSortie;
import utils.MyDatabase;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AnnonceSortieService implements Iservice<AnnonceSortie> {

    private final Connection connection;

    public AnnonceSortieService() {
        connection = MyDatabase.getInstance().getConnection();
    }

    @Override
    public void ajouter(AnnonceSortie a) {
        String sql = "INSERT INTO annonce_sortie (user_id, titre, description, ville, lieu_texte, point_rencontre, type_activite, date_sortie, budget_max, nb_places, image_url, statut, questions_json) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, a.getUserId());
            ps.setString(2, a.getTitre());
            ps.setString(3, a.getDescription());
            ps.setString(4, a.getVille());
            ps.setString(5, a.getLieuTexte());
            ps.setString(6, a.getPointRencontre());
            ps.setString(7, a.getTypeActivite());
            ps.setTimestamp(8, Timestamp.valueOf(a.getDateSortie()));
            ps.setDouble(9, a.getBudgetMax());
            ps.setInt(10, a.getNbPlaces());
            ps.setString(11, a.getImageUrl());
            ps.setString(12, a.getStatut().name());
            ps.setString(13, a.getQuestionsJson());

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) a.setId(keys.getInt(1));
            }
        } catch (SQLException e) {
            System.err.println("Erreur INSERT annonce_sortie: " + e.getMessage());
        }
    }

    @Override
    public void supprimer(AnnonceSortie a) {
        String sql = "DELETE FROM annonce_sortie WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, a.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Erreur DELETE annonce_sortie: " + e.getMessage());
        }
    }

    @Override
    public void modifier(AnnonceSortie a) {
        String sql = "UPDATE annonce_sortie SET user_id=?, titre=?, description=?, ville=?, lieu_texte=?, point_rencontre=?, type_activite=?, date_sortie=?, budget_max=?, nb_places=?, image_url=?, statut=?, questions_json=? WHERE id=?";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, a.getUserId());
            ps.setString(2, a.getTitre());
            ps.setString(3, a.getDescription());
            ps.setString(4, a.getVille());
            ps.setString(5, a.getLieuTexte());
            ps.setString(6, a.getPointRencontre());
            ps.setString(7, a.getTypeActivite());
            ps.setTimestamp(8, Timestamp.valueOf(a.getDateSortie()));
            ps.setDouble(9, a.getBudgetMax());
            ps.setInt(10, a.getNbPlaces());
            ps.setString(11, a.getImageUrl());
            ps.setString(12, a.getStatut().name());
            ps.setString(13, a.getQuestionsJson());
            ps.setInt(14, a.getId());

            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Erreur UPDATE annonce_sortie: " + e.getMessage());
        }
    }

    @Override
    public List<AnnonceSortie> recuperer() {
        String sql = "SELECT * FROM annonce_sortie ORDER BY date_sortie ASC";
        List<AnnonceSortie> list = new ArrayList<>();

        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                AnnonceSortie a = new AnnonceSortie();
                a.setId(rs.getInt("id"));
                a.setUserId(rs.getInt("user_id"));
                a.setTitre(rs.getString("titre"));
                a.setDescription(rs.getString("description"));
                a.setVille(rs.getString("ville"));
                a.setLieuTexte(rs.getString("lieu_texte"));
                a.setPointRencontre(rs.getString("point_rencontre"));
                a.setTypeActivite(rs.getString("type_activite"));

                Timestamp ts = rs.getTimestamp("date_sortie");
                if (ts != null) a.setDateSortie(ts.toLocalDateTime());

                a.setBudgetMax(rs.getDouble("budget_max"));
                a.setNbPlaces(rs.getInt("nb_places"));
                a.setImageUrl(rs.getString("image_url"));

                String statutStr = rs.getString("statut");
                if (statutStr != null) a.setStatut(StatutAnnonceSortie.valueOf(statutStr));

                a.setQuestionsJson(rs.getString("questions_json"));

                list.add(a);
            }
        } catch (SQLException e) {
            System.err.println("Erreur SELECT annonce_sortie: " + e.getMessage());
        }

        return list;
    }
}