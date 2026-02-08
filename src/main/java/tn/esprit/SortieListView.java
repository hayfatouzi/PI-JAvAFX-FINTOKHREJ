package tn.esprit;

import javafx.application.Application;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import tn.esprit.models.AnnonceSortie;
import tn.esprit.services.AnnonceSortieService;

import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import javafx.beans.binding.Bindings;


public class SortieListView extends Application {

    private final AnnonceSortieService service = new AnnonceSortieService();

    private final ObservableList<AnnonceSortie> master = FXCollections.observableArrayList();
    private FilteredList<AnnonceSortie> filtered;

    private TableView<AnnonceSortie> table;
    private TextField searchField;

    private Label kpiTotalValue;
    private Label kpiOpenValue;
    private Label kpiLastValue;

    // ✅ ton fichier existe ici: src/main/resources/images/logo.png
    private static final String LOGO_PATH = "/images/logo.png";

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    public void start(Stage stage) {
        filtered = new FilteredList<>(master, a -> true);

        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-bg");

        // ===== Sidebar scrollable =====
        VBox sidebarContent = buildSidebar();
        ScrollPane sidebarScroll = new ScrollPane(sidebarContent);
        sidebarScroll.setFitToHeight(true); // le contenu prend la hauteur visible
        sidebarContent.minHeightProperty().bind(sidebarScroll.heightProperty()); // pousse le footer en bas
        sidebarScroll.getStyleClass().add("sidebar-scroll");
        sidebarScroll.setFitToWidth(true);
        sidebarScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sidebarScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        root.setLeft(sidebarScroll);

        // ===== Topbar =====
        HBox topbar = buildTopbar();
        root.setTop(topbar);

        // ===== Center scrollable =====
        VBox content = new VBox(14);
        content.setPadding(new Insets(18));
        content.getStyleClass().add("content");

        HBox kpiRow = buildKpiRow();
        table = buildTable();
        HBox actions = buildActions();

        VBox tableCard = new VBox(12, actions, table);
        tableCard.getStyleClass().addAll("card", "table-card");
        tableCard.setPadding(new Insets(14));

        content.getChildren().addAll(kpiRow, tableCard);

        ScrollPane centerScroll = new ScrollPane(content);
        centerScroll.getStyleClass().add("center-scroll");
        centerScroll.setFitToWidth(true);
        centerScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        centerScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        root.setCenter(centerScroll);

        Scene scene = new Scene(root, 1200, 700);

        // ✅ IMPORTANT: encodage du CSS (sinon # casse l’URL)
        scene.getStylesheets().add(inlineCssUrl(cssRaw()));

        stage.setTitle("Fin Tokhroj • Dashboard");
        stage.setScene(scene);
        stage.show();

        reload();
    }

    // =========================
    // UI BUILDERS
    // =========================

    private VBox buildSidebar() {
        VBox side = new VBox(14);
        side.setPadding(new Insets(18));
        side.setPrefWidth(280);
        side.getStyleClass().add("sidebar");

        // ✅ supprimé: rectangle bleu inutile

        ImageView logo = loadLogo(54);

        Label appName = new Label("Fin Tokhroj");
        appName.getStyleClass().add("app-name");

        Label sub = new Label("Votre Guide Social");
        sub.getStyleClass().add("app-sub");

        VBox brandText = new VBox(2, appName, sub);
        brandText.setAlignment(Pos.CENTER_LEFT);

        HBox brand = new HBox(12, logo, brandText);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.getStyleClass().add("brand");

        Separator sep = new Separator();
        sep.getStyleClass().add("sep");

        Label section = new Label("MENU");
        section.getStyleClass().add("section-title");

        Button btnDashboard = navBtn("Dashboard");
        Button btnSorties = navBtn("Sorties");
        btnSorties.getStyleClass().add("nav-active");
        Button btnLieux = navBtn("Lieux");
        Button btnOffres = navBtn("Offres");
        Button btnEvents = navBtn("Événements");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Label footer = new Label("© Fin Tokhroj • JavaFX");
        footer.getStyleClass().add("muted");

        side.getChildren().addAll(
                brand,
                section,
                btnDashboard, btnSorties, btnLieux, btnOffres, btnEvents,
                spacer,
                footer
        );
        return side;
    }

    private HBox buildTopbar() {
        HBox top = new HBox(12);
        top.setPadding(new Insets(14, 18, 14, 18));
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("topbar");

        Label title = new Label("Gestion des Sorties");
        title.getStyleClass().add("title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        searchField = new TextField();
        searchField.setPromptText("Rechercher (titre / ville / lieu / type / statut)...");
        searchField.getStyleClass().add("search");
        searchField.textProperty().addListener((obs, o, q) -> applyFilter(q));

        Button btnRefresh = new Button("Refresh");
        btnRefresh.getStyleClass().add("btn-refresh");
        btnRefresh.setOnAction(e -> reload());

        Label userName = new Label("Hayfa Touzi");
        userName.getStyleClass().add("profile-name");

        Label role = new Label("ABONNE");
        role.getStyleClass().add("chip");

        VBox profileBox = new VBox(2, userName, role);
        profileBox.setAlignment(Pos.CENTER_RIGHT);

        top.getChildren().addAll(title, spacer, searchField, btnRefresh, profileBox);
        return top;
    }

    private HBox buildKpiRow() {
        HBox row = new HBox(14);

        VBox kpi1 = kpiCard("Total sorties", "—", "Nombre total d'annonces", "kpi-1");
        VBox kpi2 = kpiCard("Statut OUVERTES", "—", "Annonces actuellement ouvertes", "kpi-2");
        VBox kpi3 = kpiCard("Dernière sortie", "—", "Date la plus proche (future)", "kpi-3");

        HBox.setHgrow(kpi1, Priority.ALWAYS);
        HBox.setHgrow(kpi2, Priority.ALWAYS);
        HBox.setHgrow(kpi3, Priority.ALWAYS);

        row.getChildren().addAll(kpi1, kpi2, kpi3);
        return row;
    }

    private VBox kpiCard(String label, String value, String hint, String variantClass) {
        Label l = new Label(label);
        l.getStyleClass().add("kpi-label");

        Label v = new Label(value);
        v.getStyleClass().add("kpi-value");

        if (label.equalsIgnoreCase("Total sorties")) kpiTotalValue = v;
        if (label.equalsIgnoreCase("Statut OUVERTES")) kpiOpenValue = v;
        if (label.equalsIgnoreCase("Dernière sortie")) kpiLastValue = v;

        Label h = new Label(hint);
        h.getStyleClass().add("muted");

        VBox box = new VBox(8, l, v, h);
        box.getStyleClass().addAll("card", "kpi-card", variantClass);
        box.setPadding(new Insets(14));
        return box;
    }

    private HBox buildActions() {
        Button btnAdd = new Button("Ajouter");
        btnAdd.getStyleClass().add("btn-add");
        btnAdd.setOnAction(e -> openEditor(null));

        Button btnEdit = new Button("Modifier");
        btnEdit.getStyleClass().add("btn-edit");
        btnEdit.setOnAction(e -> {
            AnnonceSortie sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) { warn("Sélectionne une sortie dans le tableau."); return; }
            openEditor(sel);
        });

        Button btnDelete = new Button("Supprimer");
        btnDelete.getStyleClass().add("btn-delete");
        btnDelete.setOnAction(e -> {
            AnnonceSortie sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) { warn("Sélectionne une sortie dans le tableau."); return; }

            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Confirmation");
            confirm.setHeaderText("Supprimer l'annonce ID=" + sel.getId() + " ?");
            confirm.setContentText("Cette action est irréversible.");
            confirm.showAndWait().ifPresent(b -> {
                if (b == ButtonType.OK) {
                    service.delete(sel.getId());
                    reload();
                }
            });
        });

        Label tip = new Label();
        tip.getStyleClass().add("muted");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox box = new HBox(10, btnAdd, btnEdit, btnDelete, spacer, tip);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("actions");
        return box;
    }

    private TableView<AnnonceSortie> buildTable() {
        TableView<AnnonceSortie> tv = new TableView<>(filtered);
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tv.getStyleClass().add("table");

        TableColumn<AnnonceSortie, Integer> colId = new TableColumn<>("ID");
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colId.setMaxWidth(90);

        TableColumn<AnnonceSortie, String> colTitre = new TableColumn<>("Titre");
        colTitre.setCellValueFactory(new PropertyValueFactory<>("titre"));

        TableColumn<AnnonceSortie, String> colVille = new TableColumn<>("Ville");
        colVille.setCellValueFactory(new PropertyValueFactory<>("ville"));

        TableColumn<AnnonceSortie, String> colLieu = new TableColumn<>("Lieu");
        colLieu.setCellValueFactory(new PropertyValueFactory<>("lieu"));

        TableColumn<AnnonceSortie, String> colType = new TableColumn<>("Type");
        colType.setCellValueFactory(new PropertyValueFactory<>("typeActivite"));

        TableColumn<AnnonceSortie, String> colStatut = new TableColumn<>("Statut");
        colStatut.setStyle("-fx-alignment: CENTER;"); // centre la colonne

        colStatut.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);

                if (empty || statut == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }

                Label pill = new Label(statut);
                pill.getStyleClass().add("status-pill");

                String s = statut.toUpperCase();
                if (s.contains("OUVERTE")) pill.getStyleClass().add("status-open");
                else if (s.contains("CLOT")) pill.getStyleClass().add("status-closed");
                else pill.getStyleClass().add("status-cancel");

                pill.setAlignment(Pos.CENTER);
                pill.setMaxWidth(Double.MAX_VALUE);

                StackPane wrap = new StackPane(pill);
                wrap.setAlignment(Pos.CENTER);

                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                setAlignment(Pos.CENTER);
                setGraphic(wrap);
                setText(null);
            }
        });

        TableColumn<AnnonceSortie, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getDateSortie() == null ? "" : c.getValue().getDateSortie().format(DT_FMT)
        ));

        tv.getColumns().addAll(colId, colTitre, colVille, colLieu, colType, colStatut, colDate);

        tv.setRowFactory(tableView -> {
            TableRow<AnnonceSortie> row = new TableRow<>();
            row.setOnMouseClicked(e -> { if (e.getClickCount() == 2 && !row.isEmpty()) openEditor(row.getItem()); });
            return row;
        });
        tv.setFixedCellSize(36); // hauteur d'une ligne

        final int MAX_ROWS = 10; // limite visuelle (mets 9999 si tu veux tout afficher)

        var sizeBinding = Bindings.size(filtered);

        tv.prefHeightProperty().bind(
                Bindings.createDoubleBinding(() -> {
                    int rows = sizeBinding.get();
                    return (rows + 1.15) * tv.getFixedCellSize(); // + header
                }, sizeBinding)
        );

        tv.setMinHeight(Region.USE_PREF_SIZE);
        tv.setMaxHeight(Region.USE_PREF_SIZE);


        return tv;
    }

    private Button navBtn(String text) {
        Button b = new Button(text);
        b.setMaxWidth(Double.MAX_VALUE);
        b.getStyleClass().add("nav-btn");
        return b;
    }

    private ImageView loadLogo(double size) {
        try {
            URL url = getClass().getResource(LOGO_PATH);
            if (url == null) {
                ImageView iv = new ImageView();
                iv.setFitWidth(size);
                iv.setFitHeight(size);
                iv.getStyleClass().add("logo");
                return iv;
            }

            Image img = new Image(url.toExternalForm(), true);
            ImageView iv = new ImageView(img);
            iv.setFitWidth(size);
            iv.setFitHeight(size);
            iv.setPreserveRatio(true);
            iv.getStyleClass().add("logo");

            DropShadow ds = new DropShadow();
            ds.setRadius(18);
            ds.setSpread(0.12);
            iv.setEffect(ds);

            return iv;
        } catch (Exception e) {
            ImageView iv = new ImageView();
            iv.setFitWidth(size);
            iv.setFitHeight(size);
            return iv;
        }
    }

    // =========================
    // CRUD DIALOG (scrollable)
    // =========================

    private void openEditor(AnnonceSortie existing) {
        boolean edit = (existing != null);

        Stage dlg = new Stage();
        dlg.initModality(Modality.APPLICATION_MODAL);
        dlg.setTitle(edit ? "Modifier sortie" : "Ajouter sortie");

        VBox root = new VBox(12);
        root.setPadding(new Insets(16));
        root.getStyleClass().add("dialog");

        Label header = new Label(edit ? "Modifier une sortie" : "Créer une nouvelle sortie");
        header.getStyleClass().add("dialog-title");

        TextField tfCreator = new TextField(edit ? String.valueOf(existing.getCreatorId()) : "2");
        TextField tfTitre = new TextField(edit ? existing.getTitre() : "");
        TextField tfVille = new TextField(edit ? existing.getVille() : "");
        TextField tfLieu = new TextField(edit ? existing.getLieu() : "");
        TextField tfType = new TextField(edit ? existing.getTypeActivite() : "");
        TextArea taDesc = new TextArea(edit ? existing.getDescription() : "");
        taDesc.setPrefRowCount(3);

        DatePicker dp = new DatePicker(edit && existing.getDateSortie() != null
                ? existing.getDateSortie().toLocalDate()
                : LocalDate.now().plusDays(1));

        Spinner<Integer> spH = new Spinner<>(0, 23, edit && existing.getDateSortie() != null ? existing.getDateSortie().getHour() : 18);
        Spinner<Integer> spM = new Spinner<>(0, 59, edit && existing.getDateSortie() != null ? existing.getDateSortie().getMinute() : 0);
        spH.setEditable(true);
        spM.setEditable(true);

        TextField tfBudget = new TextField(edit ? String.valueOf(existing.getBudgetMax()) : "25");
        Spinner<Integer> spPlaces = new Spinner<>(1, 50, edit ? existing.getNbPlaces() : 4);
        spPlaces.setEditable(true);

        ComboBox<String> cbStatut = new ComboBox<>(FXCollections.observableArrayList("OUVERTE", "CLOTUREE", "ANNULEE"));
        cbStatut.setValue(edit ? existing.getStatut() : "OUVERTE");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);

        int r = 0;
        grid.add(field("Creator ID (FK users.id)", tfCreator), 0, r++, 2, 1);
        grid.add(field("Titre", tfTitre), 0, r++, 2, 1);
        grid.add(field("Ville", tfVille), 0, r++, 2, 1);
        grid.add(field("Lieu", tfLieu), 0, r++, 2, 1);
        grid.add(field("Type", tfType), 0, r++, 2, 1);
        grid.add(field("Description", taDesc), 0, r++, 2, 1);

        HBox time = new HBox(10, field("Date", dp), field("Heure", spH), field("Min", spM));
        grid.add(time, 0, r++, 2, 1);

        grid.add(field("Budget", tfBudget), 0, r);
        grid.add(field("Places", spPlaces), 1, r++);
        grid.add(field("Statut", cbStatut), 0, r++, 2, 1);

        // ✅ Scroll formulaire
        ScrollPane formScroll = new ScrollPane(grid);
        formScroll.getStyleClass().add("form-scroll");
        formScroll.setFitToWidth(true);
        formScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        formScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        Button btnSave = new Button(edit ? "Enregistrer" : "Ajouter");
        btnSave.getStyleClass().add(edit ? "btn-edit" : "btn-add");

        Button btnCancel = new Button("Annuler");
        btnCancel.getStyleClass().add("btn-ghost");
        btnCancel.setOnAction(e -> dlg.close());

        HBox actions = new HBox(10, btnCancel, btnSave);
        actions.setAlignment(Pos.CENTER_RIGHT);

        btnSave.setOnAction(e -> {
            try {
                int creatorId = Integer.parseInt(tfCreator.getText().trim());
                String titre = tfTitre.getText().trim();
                String ville = tfVille.getText().trim();
                String lieu = tfLieu.getText().trim();
                String type = tfType.getText().trim();

                if (titre.isEmpty() || ville.isEmpty() || lieu.isEmpty() || type.isEmpty()) {
                    warn("Titre / Ville / Lieu / Type sont obligatoires.");
                    return;
                }

                double budget = Double.parseDouble(tfBudget.getText().trim());
                int places = spPlaces.getValue();
                LocalDateTime dateSortie = LocalDateTime.of(dp.getValue(), LocalTime.of(spH.getValue(), spM.getValue()));
                String statut = cbStatut.getValue();

                if (!edit) {
                    AnnonceSortie a = new AnnonceSortie(creatorId, titre, taDesc.getText(), ville, lieu, type, dateSortie, budget, places, statut);
                    service.add(a);
                } else {
                    AnnonceSortie a = new AnnonceSortie(existing.getId(), creatorId, titre, taDesc.getText(), ville, lieu, type, dateSortie, budget, places, statut);
                    service.update(a);
                }

                reload();
                dlg.close();
            } catch (Exception ex) {
                warn("Champs invalides: " + ex.getMessage());
            }
        });

        root.getChildren().addAll(header, formScroll, actions);

        Scene sc = new Scene(root, 560, 560);
        sc.getStylesheets().add(inlineCssUrl(cssRaw())); // ✅ même encodage ici
        dlg.setScene(sc);
        dlg.showAndWait();
    }

    private VBox field(String label, Control control) {
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        VBox box = new VBox(6, l, control);
        box.setFillWidth(true);
        return box;
    }

    // =========================
    // DATA + KPI
    // =========================

    private void reload() {
        master.setAll(service.getAll());
        applyFilter(searchField == null ? "" : searchField.getText());
        updateKpis();
    }

    private void updateKpis() {
        int total = master.size();
        long open = master.stream().filter(a -> a.getStatut() != null && a.getStatut().equalsIgnoreCase("OUVERTE")).count();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nearestFuture = master.stream()
                .map(AnnonceSortie::getDateSortie)
                .filter(d -> d != null && d.isAfter(now))
                .min(Comparator.naturalOrder())
                .orElse(null);

        if (kpiTotalValue != null) kpiTotalValue.setText(String.valueOf(total));
        if (kpiOpenValue != null) kpiOpenValue.setText(String.valueOf(open));
        if (kpiLastValue != null) kpiLastValue.setText(nearestFuture == null ? "—" : nearestFuture.format(DT_FMT));
    }

    private void applyFilter(String q) {
        String query = (q == null) ? "" : q.trim().toLowerCase();
        filtered.setPredicate(a -> query.isEmpty()
                || contains(a.getTitre(), query)
                || contains(a.getVille(), query)
                || contains(a.getLieu(), query)
                || contains(a.getTypeActivite(), query)
                || contains(a.getStatut(), query));
    }

    private boolean contains(String s, String q) {
        return s != null && s.toLowerCase().contains(q);
    }

    private void warn(String msg) {
        Alert a = new Alert(Alert.AlertType.WARNING);
        a.setTitle("Fin Tokhroj");
        a.setHeaderText("Attention");
        a.setContentText(msg);
        a.showAndWait();
    }

    // =========================
    // ✅ CSS RAW + URL encoder
    // =========================

    private static String inlineCssUrl(String css) {
        // URLEncoder encode aussi les #, {, }, :, ; … => URL safe
        String encoded = URLEncoder.encode(css, StandardCharsets.UTF_8).replace("+", "%20");
        return "data:text/css," + encoded;
    }
    private String cssRaw() {
        return """
    /* Palette: #0f4662 #2a467c #7994a0 #e8e8e8 + accent #cc8641 */

    /* ===== Global background ===== */
    .root-bg{
        -fx-font-family: "Segoe UI", "Inter", Arial;
        -fx-background-color: linear-gradient(to bottom right, #f6f9ff, #e8e8e8);
    }

    /* ===== ScrollPanes (global) ===== */
    .center-scroll, .form-scroll{
        -fx-background-color: transparent;
        -fx-background: transparent;
    }
    .center-scroll .viewport, .form-scroll .viewport{
        -fx-background-color: transparent;
    }

    /* ✅ IMPORTANT: Sidebar ScrollPane doit être BLEU sur toute la hauteur */
    .sidebar-scroll{
        -fx-background-color: linear-gradient(to bottom, #2a467c, #0f4662);
        -fx-background: linear-gradient(to bottom, #2a467c, #0f4662);
        -fx-border-width: 0;
        -fx-padding: 0;
    }
    .sidebar-scroll .viewport{
        -fx-background-color: transparent; /* le VBox .sidebar gère le style */
    }

    .scroll-bar:vertical .thumb{
        -fx-background-color: rgba(42,70,124,0.35);
        -fx-background-radius: 999;
    }
    .scroll-bar:vertical .track{
        -fx-background-color: rgba(232,232,232,0.85);
        -fx-background-radius: 999;
    }

    /* ===== Sidebar (bleu fort) ===== */
    .sidebar{
        -fx-background-color: transparent; /* ✅ le fond bleu est porté par sidebar-scroll */
        -fx-border-width: 0;
        -fx-effect: dropshadow(gaussian, rgba(15,70,98,0.30), 30, 0.20, 0, 10);
    }

    /* ✅ Brand card BLANCHE pour visibilité du logo */
    .brand{
        -fx-padding: 14;
        -fx-background-radius: 18;
        -fx-border-radius: 18;
        -fx-background-color: rgba(255,255,255,0.96);
        -fx-border-color: rgba(255,255,255,0.35);
        -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.10), 16, 0.18, 0, 6);
    }

    .app-name{
        -fx-text-fill: #0f4662;
        -fx-font-size: 18px;
        -fx-font-weight: 900;
    }

    .app-sub{
        -fx-text-fill: rgba(15,70,98,0.75);
        -fx-font-size: 12px;
        -fx-font-weight: 800;
    }

    .section-title{
        -fx-text-fill: rgba(232,232,232,0.85);
        -fx-font-size: 11px;
        -fx-font-weight: 900;
        -fx-letter-spacing: 1.2px;
    }

    .sep{ -fx-opacity: 0.18; }

    /* Nav buttons */
    .nav-btn{
        -fx-background-color: rgba(255,255,255,0.14);
        -fx-text-fill: white;
        -fx-font-weight: 900;
        -fx-background-radius: 14;
        -fx-padding: 12 14;
        -fx-cursor: hand;
        -fx-border-color: rgba(255,255,255,0.16);
        -fx-border-radius: 14;
    }
    .nav-btn:hover{
        -fx-background-color: rgba(255,255,255,0.22);
        -fx-translate-x: 2;
    }

    .nav-active{
        -fx-background-color: rgba(255,255,255,0.26);
        -fx-text-fill: white;
        -fx-border-color: rgba(204,134,65,0.70);
        -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.18), 14, 0.18, 0, 6);
    }

    /* ===== Topbar ===== */
    .topbar{
        -fx-background-color: rgba(255,255,255,0.96);
        -fx-border-color: rgba(42,70,124,0.14);
        -fx-border-width: 0 0 1 0;
        -fx-effect: dropshadow(gaussian, rgba(15,70,98,0.08), 18, 0.20, 0, 8);
    }

    .title{
        -fx-text-fill: #0f4662;
        -fx-font-size: 24px;
        -fx-font-weight: 900;
    }

    .search{
        -fx-min-width: 420;
        -fx-background-radius: 20;
        -fx-border-radius: 20;
        -fx-border-color: rgba(42,70,124,0.20);
        -fx-background-color: rgba(232,232,232,0.65);
        -fx-text-fill: #0f4662;
        -fx-prompt-text-fill: rgba(121,148,160,0.95);
        -fx-padding: 11 14;
    }
    .search:focused{
        -fx-border-color: rgba(204,134,65,0.85);
        -fx-effect: dropshadow(gaussian, rgba(204,134,65,0.18), 16, 0.20, 0, 6);
    }

    .profile-name{
        -fx-text-fill: #2a467c;
        -fx-font-weight: 900;
    }
    .chip{
        -fx-background-color: rgba(204,134,65,0.18);
        -fx-text-fill: rgba(204,134,65,0.98);
        -fx-padding: 6 12;
        -fx-background-radius: 999;
        -fx-font-weight: 900;
        -fx-font-size: 11px;
    }

    /* ===== Cards ===== */
    .card{
        -fx-background-color: rgba(255,255,255,0.98);
        -fx-background-radius: 16;
        -fx-border-radius: 16;
        -fx-border-color: rgba(42,70,124,0.12);
        -fx-effect: dropshadow(gaussian, rgba(15,70,98,0.10), 22, 0.18, 0, 10);
    }

    .kpi-label{
        -fx-text-fill: rgba(121,148,160,0.95);
        -fx-font-weight: 900;
    }
    .kpi-value{
        -fx-text-fill: #2a467c;
        -fx-font-size: 30px;
        -fx-font-weight: 900;
    }

    .muted{
        -fx-text-fill: rgba(121,148,160,0.95);
        -fx-font-size: 11px;
        -fx-font-weight: 800;
    }

    /* ===== Buttons ===== */
    /* ✅ Ajouter */
    .btn-add{
        -fx-background-color: linear-gradient(to right, #2a467c, #0f4662);
        -fx-text-fill: white;
        -fx-font-weight: 900;
        -fx-background-radius: 14;
        -fx-padding: 11 16;
        -fx-cursor: hand;
        -fx-effect: dropshadow(gaussian, rgba(42,70,124,0.22), 16, 0.18, 0, 8);
    }
    .btn-add:hover{ -fx-translate-y: -1; }

    /* ✅ Modifier = نفس design que Ajouter/Supprimer (même style bleu) */
    .btn-edit{
        -fx-background-color: linear-gradient(to right, #2a467c, #0f4662);
        -fx-text-fill: white;
        -fx-font-weight: 900;
        -fx-background-radius: 14;
        -fx-padding: 11 16;
        -fx-cursor: hand;
        -fx-effect: dropshadow(gaussian, rgba(42,70,124,0.22), 16, 0.18, 0, 8);
    }
    .btn-edit:hover{ -fx-translate-y: -1; }

    /* ✅ Supprimer (bleu aussi comme tu voulais) */
    .btn-delete{
        -fx-background-color: linear-gradient(to right, #2a467c, #0f4662);
        -fx-text-fill: white;
        -fx-font-weight: 900;
        -fx-background-radius: 14;
        -fx-padding: 11 16;
        -fx-cursor: hand;
        -fx-effect: dropshadow(gaussian, rgba(42,70,124,0.22), 16, 0.18, 0, 8);
    }
    .btn-delete:hover{ -fx-translate-y: -1; }

    .btn-refresh{
        -fx-background-color: rgba(232,232,232,0.85);
        -fx-text-fill: #0f4662;
        -fx-font-weight: 900;
        -fx-background-radius: 14;
        -fx-padding: 11 16;
        -fx-cursor: hand;
        -fx-border-color: rgba(42,70,124,0.16);
        -fx-border-radius: 14;
    }
    .btn-refresh:hover{ -fx-background-color: rgba(42,70,124,0.10); }

    .btn-ghost{
        -fx-background-color: transparent;
        -fx-text-fill: #0f4662;
        -fx-font-weight: 900;
        -fx-background-radius: 14;
        -fx-padding: 11 16;
        -fx-cursor: hand;
        -fx-border-color: rgba(42,70,124,0.18);
        -fx-border-radius: 14;
    }
    .btn-ghost:hover{ -fx-background-color: rgba(42,70,124,0.08); }

    /* ===== Inputs ===== */
    .text-field, .text-area, .combo-box, .date-picker, .spinner{
        -fx-background-radius: 14;
        -fx-border-radius: 14;
        -fx-border-color: rgba(42,70,124,0.18);
        -fx-background-color: rgba(232,232,232,0.65);
        -fx-text-fill: #0f4662;
        -fx-prompt-text-fill: rgba(121,148,160,0.95);
    }
    .text-field:focused, .text-area:focused, .combo-box:focused, .date-picker:focused, .spinner:focused{
        -fx-border-color: rgba(204,134,65,0.85);
        -fx-effect: dropshadow(gaussian, rgba(204,134,65,0.16), 14, 0.18, 0, 5);
    }

    /* ===== Table ===== */
    .table{
        -fx-background-color: transparent;
        -fx-border-color: rgba(255,255,255,0.35);
        -fx-border-radius: 16;
        -fx-background-radius: 16;
    }
    
    /* fond général du TableView */
    .table-view{
        -fx-background-color: transparent;
        -fx-padding: 0;
    }
    
    /* header */
    .table-view .column-header-background{
        -fx-background-color: linear-gradient(to bottom, rgba(42,70,124,0.22), rgba(42,70,124,0.12));
        -fx-background-radius: 16 16 0 0;
        -fx-padding: 6 6 6 6;
        -fx-border-color: rgba(42,70,124,0.18);
        -fx-border-width: 0 0 1 0;
    }
    
    .table-view .column-header{
        -fx-background-color: transparent;
    }
    
    .table-view .column-header .label{
        -fx-text-fill: rgba(15,70,98,0.98);
        -fx-font-weight: 900;
        -fx-font-size: 12px;
    }
    
    /* cellules */
    .table-view .table-cell{
        -fx-padding: 10 10 10 10;
        -fx-text-fill: #0f4662;
        -fx-border-color: transparent; /* ✅ moins de quadrillage */
    }
    
    /* lignes */
    .table-row-cell{
        -fx-background-color: rgba(255,255,255,0.96);
        -fx-border-color: rgba(42,70,124,0.06);
        -fx-border-width: 0 0 1 0;
    }
    
    .table-row-cell:odd{
        -fx-background-color: rgba(232,232,232,0.45);
    }
    
    /* hover */
    .table-row-cell:hover{
        -fx-background-color: rgba(42,70,124,0.10);
    }
    
    /* sélection */
    .table-row-cell:selected{
        -fx-background-color: rgba(204,134,65,0.14);
        -fx-border-color: rgba(204,134,65,0.45);
        -fx-border-width: 0 0 1 0;
    }
    
    /* pour éviter le bleu agressif de sélection sur le texte */
    .table-row-cell:selected .text{
        -fx-fill: #0f4662;
    }

    /* ===== Status Pills ===== */
    .status-pill{
        -fx-padding: 5 11;
        -fx-background-radius: 999;
        -fx-font-weight: 900;
        -fx-font-size: 11px;
        -fx-border-radius: 999;
        -fx-border-width: 1;
    }
    .status-open{
        -fx-background-color: rgba(15,70,98,0.14);
        -fx-text-fill: #0f4662;
        -fx-border-color: rgba(15,70,98,0.24);
    }
    .status-closed{
        -fx-background-color: rgba(42,70,124,0.14);
        -fx-text-fill: #2a467c;
        -fx-border-color: rgba(42,70,124,0.24);
    }
    .status-cancel{
        -fx-background-color: rgba(229,57,53,0.14);
        -fx-text-fill: #b71c1c;
        -fx-border-color: rgba(229,57,53,0.24);
    }

    /* ===== Dialog ===== */
    .dialog{
        -fx-background-color: linear-gradient(to bottom right, #ffffff, #e8e8e8);
    }
    .dialog-title{
        -fx-text-fill: #0f4662;
        -fx-font-size: 18px;
        -fx-font-weight: 900;
    }
    .field-label{
        -fx-text-fill: rgba(121,148,160,0.98);
        -fx-font-weight: 900;
        -fx-font-size: 12px;
    }
    """;
    }

    public static void main(String[] args) {
        launch(args);
    }
}