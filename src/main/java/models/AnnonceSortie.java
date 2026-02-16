package models;

import java.time.LocalDateTime;

public class AnnonceSortie {

    private int id;
    private int userId;
    private String titre;
    private String description;
    private String ville;
    private String lieuTexte;        // région/délégation (selon ton UI)
    private String pointRencontre;   // NOUVEAU
    private String typeActivite;
    private LocalDateTime dateSortie;
    private double budgetMax;
    private int nbPlaces;
    private String imageUrl;
    private StatutAnnonceSortie statut = StatutAnnonceSortie.OUVERTE;
    private String questionsJson;

    public AnnonceSortie() {}

    // ANCIEN constructeur (compat)
    public AnnonceSortie(int userId, String titre, String description, String ville, String lieuTexte,
                         String typeActivite, LocalDateTime dateSortie, double budgetMax, int nbPlaces,
                         String imageUrl, StatutAnnonceSortie statut, String questionsJson) {
        this.userId = userId;
        this.titre = titre;
        this.description = description;
        this.ville = ville;
        this.lieuTexte = lieuTexte;
        this.pointRencontre = ""; // par défaut
        this.typeActivite = typeActivite;
        this.dateSortie = dateSortie;
        this.budgetMax = budgetMax;
        this.nbPlaces = nbPlaces;
        this.imageUrl = imageUrl;
        if (statut != null) this.statut = statut;
        this.questionsJson = questionsJson;
    }

    // NOUVEAU constructeur (avec pointRencontre)
    public AnnonceSortie(int userId, String titre, String description, String ville, String lieuTexte,
                         String pointRencontre, String typeActivite, LocalDateTime dateSortie,
                         double budgetMax, int nbPlaces, String imageUrl, StatutAnnonceSortie statut,
                         String questionsJson) {
        this.userId = userId;
        this.titre = titre;
        this.description = description;
        this.ville = ville;
        this.lieuTexte = lieuTexte;
        this.pointRencontre = pointRencontre;
        this.typeActivite = typeActivite;
        this.dateSortie = dateSortie;
        this.budgetMax = budgetMax;
        this.nbPlaces = nbPlaces;
        this.imageUrl = imageUrl;
        if (statut != null) this.statut = statut;
        this.questionsJson = questionsJson;
    }

    // UPDATE/DELETE (avec id) — ancien (compat)
    public AnnonceSortie(int id, int userId, String titre, String description, String ville, String lieuTexte,
                         String typeActivite, LocalDateTime dateSortie, double budgetMax, int nbPlaces,
                         String imageUrl, StatutAnnonceSortie statut, String questionsJson) {
        this(userId, titre, description, ville, lieuTexte, typeActivite, dateSortie, budgetMax, nbPlaces, imageUrl, statut, questionsJson);
        this.id = id;
    }

    // UPDATE/DELETE (avec id) — nouveau
    public AnnonceSortie(int id, int userId, String titre, String description, String ville, String lieuTexte,
                         String pointRencontre, String typeActivite, LocalDateTime dateSortie,
                         double budgetMax, int nbPlaces, String imageUrl, StatutAnnonceSortie statut,
                         String questionsJson) {
        this(userId, titre, description, ville, lieuTexte, pointRencontre, typeActivite, dateSortie, budgetMax, nbPlaces, imageUrl, statut, questionsJson);
        this.id = id;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getVille() { return ville; }
    public void setVille(String ville) { this.ville = ville; }

    public String getLieuTexte() { return lieuTexte; }
    public void setLieuTexte(String lieuTexte) { this.lieuTexte = lieuTexte; }

    public String getPointRencontre() { return pointRencontre; }
    public void setPointRencontre(String pointRencontre) { this.pointRencontre = pointRencontre; }

    public String getTypeActivite() { return typeActivite; }
    public void setTypeActivite(String typeActivite) { this.typeActivite = typeActivite; }

    public LocalDateTime getDateSortie() { return dateSortie; }
    public void setDateSortie(LocalDateTime dateSortie) { this.dateSortie = dateSortie; }

    public double getBudgetMax() { return budgetMax; }
    public void setBudgetMax(double budgetMax) { this.budgetMax = budgetMax; }

    public int getNbPlaces() { return nbPlaces; }
    public void setNbPlaces(int nbPlaces) { this.nbPlaces = nbPlaces; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public StatutAnnonceSortie getStatut() { return statut; }
    public void setStatut(StatutAnnonceSortie statut) {
        if (statut != null) this.statut = statut;
    }

    public String getQuestionsJson() { return questionsJson; }
    public void setQuestionsJson(String questionsJson) { this.questionsJson = questionsJson; }

    @Override
    public String toString() {
        return "AnnonceSortie{" +
                "id=" + id +
                ", userId=" + userId +
                ", titre='" + titre + '\'' +
                ", ville='" + ville + '\'' +
                ", lieuTexte='" + lieuTexte + '\'' +
                ", pointRencontre='" + pointRencontre + '\'' +
                ", typeActivite='" + typeActivite + '\'' +
                ", dateSortie=" + dateSortie +
                ", budgetMax=" + budgetMax +
                ", nbPlaces=" + nbPlaces +
                ", statut=" + statut +
                '}';
    }
}