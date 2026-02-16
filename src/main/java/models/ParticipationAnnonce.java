package models;

import java.time.LocalDateTime;

public class ParticipationAnnonce {

    private int id;
    private int annonceId;
    private int userId;
    private LocalDateTime dateDemande;
    private ParticipationStatut statut = ParticipationStatut.EN_ATTENTE;
    private ContactPrefer contactPrefer;
    private String contactValue;
    private String commentaire;
    private int nbPlaces = 1;
    private String reponsesJson;

    private String userNom;
    private String userPrenom;
    private String userEmail;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getAnnonceId() { return annonceId; }
    public void setAnnonceId(int annonceId) { this.annonceId = annonceId; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public LocalDateTime getDateDemande() { return dateDemande; }
    public void setDateDemande(LocalDateTime dateDemande) { this.dateDemande = dateDemande; }

    public ParticipationStatut getStatut() { return statut; }
    public void setStatut(ParticipationStatut statut) { if (statut != null) this.statut = statut; }

    public ContactPrefer getContactPrefer() { return contactPrefer; }
    public void setContactPrefer(ContactPrefer contactPrefer) { this.contactPrefer = contactPrefer; }

    public String getContactValue() { return contactValue; }
    public void setContactValue(String contactValue) { this.contactValue = contactValue; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }

    public int getNbPlaces() { return nbPlaces; }
    public void setNbPlaces(int nbPlaces) { this.nbPlaces = nbPlaces; }

    public String getReponsesJson() { return reponsesJson; }
    public void setReponsesJson(String reponsesJson) { this.reponsesJson = reponsesJson; }

    public String getUserNom() { return userNom; }
    public void setUserNom(String userNom) { this.userNom = userNom; }

    public String getUserPrenom() { return userPrenom; }
    public void setUserPrenom(String userPrenom) { this.userPrenom = userPrenom; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String userDisplay() {
        String p = userPrenom == null ? "" : userPrenom.trim();
        String n = userNom == null ? "" : userNom.trim();
        String full = (p + " " + n).trim();
        return full.isEmpty() ? (userEmail == null ? ("User #" + userId) : userEmail) : full;
    }
}