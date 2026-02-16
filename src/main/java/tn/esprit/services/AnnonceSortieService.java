package tn.esprit.services;

import tn.esprit.models.AnnonceSortie;
import tn.esprit.utils.DbConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AnnonceSortieService {

    private final Connection cnx;

    public AnnonceSortieService() {
        cnx = DbConnection.getInstance().getConnection();
    }

    public void add(AnnonceSortie a) {
        String sql = "INSERT INTO annonce_sortie " +
                "(creator_id, titre, description, ville, lieu, type_activite, date_sortie, budget_max, nb_places, statut) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, a.getCreatorId());
            ps.setString(2, a.getTitre());
            ps.setString(3, a.getDescription());
            ps.setString(4, a.getVille());
            ps.setString(5, a.getLieu());
            ps.setString(6, a.getTypeActivite());
            ps.setTimestamp(7, Timestamp.valueOf(a.getDateSortie()));
            ps.setDouble(8, a.getBudgetMax());
            ps.setInt(9, a.getNbPlaces());
            ps.setString(10, a.getStatut());

            ps.executeUpdate();
            System.out.println("✅ Annonce ajoutée !");
        } catch (SQLException e) {
            System.out.println("❌ Erreur add annonce: " + e.getMessage());
        }
    }

    public List<AnnonceSortie> getAll() {
        List<AnnonceSortie> list = new ArrayList<>();
        String sql = "SELECT id, creator_id, titre, description, ville, lieu, type_activite, date_sortie, budget_max, nb_places, statut " +
                "FROM annonce_sortie ORDER BY date_sortie";

        try (Statement st = cnx.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                AnnonceSortie a = new AnnonceSortie(
                        rs.getInt("id"),
                        rs.getInt("creator_id"),
                        rs.getString("titre"),
                        rs.getString("description"),
                        rs.getString("ville"),
                        rs.getString("lieu"),
                        rs.getString("type_activite"),
                        rs.getTimestamp("date_sortie").toLocalDateTime(),
                        rs.getDouble("budget_max"),
                        rs.getInt("nb_places"),
                        rs.getString("statut")
                );
                list.add(a);
            }
        } catch (SQLException e) {
            System.out.println("❌ Erreur getAll annonces: " + e.getMessage());
        }
        return list;
    }

    public void update(AnnonceSortie a) {
        String sql = "UPDATE annonce_sortie SET titre=?, description=?, ville=?, lieu=?, type_activite=?, date_sortie=?, budget_max=?, nb_places=?, statut=? " +
                "WHERE id=?";

        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setString(1, a.getTitre());
            ps.setString(2, a.getDescription());
            ps.setString(3, a.getVille());
            ps.setString(4, a.getLieu());
            ps.setString(5, a.getTypeActivite());
            ps.setTimestamp(6, Timestamp.valueOf(a.getDateSortie()));
            ps.setDouble(7, a.getBudgetMax());
            ps.setInt(8, a.getNbPlaces());
            ps.setString(9, a.getStatut());
            ps.setInt(10, a.getId());

            int updated = ps.executeUpdate();
            if (updated > 0) System.out.println("✅ Annonce modifiée !");
            else System.out.println("⚠️ Aucune annonce trouvée avec cet id.");
        } catch (SQLException e) {
            System.out.println("❌ Erreur update annonce: " + e.getMessage());
        }
    }

    public void delete(int id) {
        String sql = "DELETE FROM annonce_sortie WHERE id=?";

        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, id);

            int deleted = ps.executeUpdate();
            if (deleted > 0) System.out.println("✅ Annonce supprimée !");
            else System.out.println("⚠️ Aucune annonce trouvée avec cet id.");
        } catch (SQLException e) {
            System.out.println("❌ Erreur delete annonce: " + e.getMessage());
        }
    }

    // Petit helper pour test rapide

        public void addAnnonceTest() {
            AnnonceSortie a = new AnnonceSortie(
                    2, // Hayfa (id=2 dans ta table users)
                    "Sortie test",
                    "Annonce ajoutée depuis IntelliJ",
                    "Tunis",
                    "Centre Ville",
                    "Café",
                    LocalDateTime.now().plusDays(2),
                    25,
                    4,
                    "OUVERTE"
            );
            add(a);
        }

}