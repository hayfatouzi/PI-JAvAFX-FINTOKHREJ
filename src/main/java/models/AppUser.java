package models;

public class AppUser {

    private int id;
    private String nom;
    private String prenom;
    private String email;
    private String role; // visiteur | abonne | partenaire | admin

    public AppUser() {}

    public AppUser(int id, String nom, String prenom, String email, String role) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
        this.role = role;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public boolean isAdmin() {
        return role != null && role.equalsIgnoreCase("admin");
    }

    public String displayName() {
        String n = (nom == null) ? "" : nom.trim();
        String p = (prenom == null) ? "" : prenom.trim();
        String full = (p + " " + n).trim();
        return full.isEmpty() ? (email == null ? "" : email) : full;
    }
}