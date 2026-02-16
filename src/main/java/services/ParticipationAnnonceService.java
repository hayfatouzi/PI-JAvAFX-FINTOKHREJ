package services;

import models.ContactPrefer;
import models.ParticipationAnnonce;
import models.ParticipationStatut;
import utils.MyDatabase;

import java.sql.*;
import java.util.*;

public class ParticipationAnnonceService {

    private final Connection connection;

    public ParticipationAnnonceService() {
        connection = MyDatabase.getInstance().getConnection();
    }

    /** Retourne la demande de participation du user pour une annonce (ou null). */
    public ParticipationAnnonce findByAnnonceAndUser(int annonceId, int userId) {
        String sql = "SELECT * FROM participation_annonce WHERE annonce_id=? AND user_id=? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, annonceId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return map(rs);
            }
        } catch (SQLException e) {
            System.err.println("Erreur findByAnnonceAndUser: " + e.getMessage());
            return null;
        }
    }

    /** Insert si pas existant (unique annonce_id,user_id) sinon update. */
    public ParticipationAnnonce upsert(ParticipationAnnonce p) {
        ParticipationAnnonce existing = findByAnnonceAndUser(p.getAnnonceId(), p.getUserId());
        if (existing == null) {
            return insert(p);
        }
        p.setId(existing.getId());
        return update(p);
    }

    public ParticipationAnnonce insert(ParticipationAnnonce p) {
        String sql = "INSERT INTO participation_annonce (annonce_id, user_id, statut, contact_prefer, contact_value, commentaire, reponses_json) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, p.getAnnonceId());
            ps.setInt(2, p.getUserId());
            ps.setString(3, p.getStatut().name());
            ps.setString(4, p.getContactPrefer().name());
            ps.setString(5, p.getContactValue());
            ps.setString(6, p.getCommentaire());
            ps.setString(7, p.getReponsesJson());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) p.setId(keys.getInt(1));
            }
            return p;
        } catch (SQLException e) {
            System.err.println("Erreur insert participation: " + e.getMessage());
            return null;
        }
    }

    public ParticipationAnnonce update(ParticipationAnnonce p) {
        String sql = "UPDATE participation_annonce SET statut=?, contact_prefer=?, contact_value=?, commentaire=?, reponses_json=? WHERE id=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, p.getStatut().name());
            ps.setString(2, p.getContactPrefer().name());
            ps.setString(3, p.getContactValue());
            ps.setString(4, p.getCommentaire());
            ps.setString(5, p.getReponsesJson());
            ps.setInt(6, p.getId());
            ps.executeUpdate();
            return p;
        } catch (SQLException e) {
            System.err.println("Erreur update participation: " + e.getMessage());
            return null;
        }
    }

    public void delete(int participationId) {
        String sql = "DELETE FROM participation_annonce WHERE id=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, participationId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Erreur delete participation: " + e.getMessage());
        }
    }

    public void setStatut(int participationId, ParticipationStatut statut) {
        String sql = "UPDATE participation_annonce SET statut=? WHERE id=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setInt(2, participationId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Erreur setStatut participation: " + e.getMessage());
        }
    }

    public int countConfirmedByAnnonce(int annonceId) {
        String sql = "SELECT COUNT(*) AS c FROM participation_annonce WHERE annonce_id=? AND statut='CONFIRMEE'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, annonceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return 0;
                return rs.getInt("c");
            }
        } catch (SQLException e) {
            System.err.println("Erreur countConfirmedByAnnonce: " + e.getMessage());
            return 0;
        }
    }

    /** IMPORTANT: participations "actives" qui verrouillent l’annonce (EN_ATTENTE ou CONFIRMEE). */
    public int countActiveByAnnonce(int annonceId) {
        String sql = "SELECT COUNT(*) AS c FROM participation_annonce " +
                "WHERE annonce_id=? AND statut IN ('EN_ATTENTE','CONFIRMEE')";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, annonceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return 0;
                return rs.getInt("c");
            }
        } catch (SQLException e) {
            System.err.println("Erreur countActiveByAnnonce: " + e.getMessage());
            return 0;
        }
    }

    /** Retourne un map annonce_id -> nb_confirmées */
    public Map<Integer, Integer> countConfirmedByAnnonces(List<Integer> annonceIds) {
        Map<Integer, Integer> out = new HashMap<>();
        if (annonceIds == null || annonceIds.isEmpty()) return out;

        StringBuilder in = new StringBuilder();
        for (int i = 0; i < annonceIds.size(); i++) {
            if (i > 0) in.append(",");
            in.append("?");
        }

        String sql = "SELECT annonce_id, COUNT(*) AS c " +
                "FROM participation_annonce " +
                "WHERE statut='CONFIRMEE' AND annonce_id IN (" + in + ") " +
                "GROUP BY annonce_id";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < annonceIds.size(); i++) {
                ps.setInt(i + 1, annonceIds.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.put(rs.getInt("annonce_id"), rs.getInt("c"));
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur countConfirmedByAnnonces: " + e.getMessage());
        }
        return out;
    }

    /** Toutes les demandes d'une annonce (avec info user pour affichage), triées par date. */
    public List<ParticipationAnnonce> findAllByAnnonce(int annonceId) {
        String sql = "SELECT p.*, u.nom, u.prenom, u.email AS user_email " +
                "FROM participation_annonce p " +
                "JOIN user u ON u.id = p.user_id " +
                "WHERE p.annonce_id=? " +
                "ORDER BY p.date_demande DESC";

        List<ParticipationAnnonce> list = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, annonceId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ParticipationAnnonce p = map(rs);
                    p.setUserNom(rs.getString("nom"));
                    p.setUserPrenom(rs.getString("prenom"));
                    p.setUserEmail(rs.getString("user_email"));
                    list.add(p);
                }
            }
        } catch (SQLException e) {
            System.err.println("Erreur findAllByAnnonce: " + e.getMessage());
        }
        return list;
    }

    private ParticipationAnnonce map(ResultSet rs) throws SQLException {
        ParticipationAnnonce p = new ParticipationAnnonce();
        p.setId(rs.getInt("id"));
        p.setAnnonceId(rs.getInt("annonce_id"));
        p.setUserId(rs.getInt("user_id"));

        Timestamp ts = rs.getTimestamp("date_demande");
        if (ts != null) p.setDateDemande(ts.toLocalDateTime());

        String st = rs.getString("statut");
        if (st != null) p.setStatut(ParticipationStatut.valueOf(st));

        String cp = rs.getString("contact_prefer");
        if (cp != null) p.setContactPrefer(ContactPrefer.valueOf(cp));

        p.setContactValue(rs.getString("contact_value"));
        p.setCommentaire(rs.getString("commentaire"));
        p.setNbPlaces(rs.getInt("nb_places"));
        p.setReponsesJson(rs.getString("reponses_json"));
        return p;
    }
}