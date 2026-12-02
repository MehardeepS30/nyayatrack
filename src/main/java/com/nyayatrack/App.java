package com.nyayatrack;

import com.nyayatrack.dao.CaseDao;
import com.nyayatrack.dao.ReportDao;
import com.nyayatrack.db.Database;
import com.nyayatrack.service.CaseService;
import com.nyayatrack.service.PriorityService;
import com.nyayatrack.ui.AnalyticsView;
import com.nyayatrack.ui.CasesView;
import com.nyayatrack.ui.DashboardView;
import com.nyayatrack.ui.Dialogs;
import com.nyayatrack.ui.DirectoryView;
import com.nyayatrack.ui.HearingsView;
import com.nyayatrack.ui.Icons;
import com.nyayatrack.ui.Navigator;
import com.nyayatrack.ui.Ui;
import com.nyayatrack.ui.View;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Entry point. Creates the DAOs and services once, builds the pages and opens the window:
 * a top bar (brand, page links, data source, "Register case") above a scrollable page.
 */
public class App extends Application {

    /** The pages in the top bar. "Directory" is a page too, opened from the Case register. */
    private static final List<String> NAV_PAGES = List.of("Dashboard", "Cases", "Hearings", "Analytics");

    private final Map<String, View> pages = new LinkedHashMap<>();
    private final Map<String, ToggleButton> navButtons = new HashMap<>();
    private final ScrollPane content = new ScrollPane();
    private String currentPage;

    private CasesView casesView;
    private HearingsView hearingsView;

    @Override
    public void start(Stage stage) {
        // data + logic layer (created once, shared by all pages)
        CaseDao caseDao = new CaseDao();
        ReportDao reportDao = new ReportDao();
        CaseService caseService = new CaseService(caseDao);
        PriorityService priorityService = new PriorityService();

        // what the pages may ask the window to do (switch page, open a case, open the register form)
        Navigator nav = new Navigator() {
            @Override
            public void show(String page) {
                showPage(page);
            }

            @Override
            public void openCase(int caseId) {
                hearingsView.select(caseId);
                showPage("Hearings");
            }

            @Override
            public void showCasesOfType(String type) {
                casesView.filterByType(type);
                showPage("Cases");
            }

            @Override
            public void registerCase() {
                casesView.openRegisterForm(() -> pages.get(currentPage).refresh());
            }
        };

        casesView = new CasesView(caseDao, caseService, priorityService, nav);
        hearingsView = new HearingsView(caseDao);
        pages.put("Dashboard", new DashboardView(caseDao, reportDao, priorityService, nav));
        pages.put("Cases", casesView);
        pages.put("Hearings", hearingsView);
        pages.put("Analytics", new AnalyticsView(reportDao));
        pages.put("Directory", new DirectoryView(reportDao, nav));

        content.setFitToWidth(true);
        content.getStyleClass().add("page-scroll");
        BorderPane shell = new BorderPane(content);
        shell.setTop(topBar(nav));

        StackPane root = new StackPane(shell);
        Dialogs.install(root); // pop-up form and toast layers above the pages

        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, Math.min(1500, screen.getWidth() - 40), Math.min(960, screen.getHeight() - 40));
        scene.getStylesheets().add(App.class.getResource("/style.css").toExternalForm());
        stage.setTitle("NyayaTrack - Judiciary Case Management");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();

        showPage("Dashboard");
    }

    private HBox topBar(Navigator nav) {
        // brand: scales in a circle + name; clicking it goes home
        StackPane seal = new StackPane(Icons.icon("scale", 18));
        seal.getStyleClass().add("brand-seal");
        seal.setMinSize(38, 38);
        seal.setMaxSize(38, 38);
        HBox brand = new HBox(12, seal, Ui.text("NyayaTrack", "brand"));
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setCursor(Cursor.HAND);
        brand.setOnMouseClicked(e -> showPage("Dashboard"));

        // page links; one is always selected
        ToggleGroup group = new ToggleGroup();
        HBox links = new HBox(4);
        for (String page : NAV_PAGES) {
            ToggleButton button = new ToggleButton(page);
            button.getStyleClass().add("nav-item");
            button.setToggleGroup(group);
            button.setOnAction(e -> showPage(page));
            navButtons.put(page, button);
            links.getChildren().add(button);
        }
        group.selectedToggleProperty().addListener((o, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                oldToggle.setSelected(true);
            }
        });
        links.setAlignment(Pos.CENTER_LEFT);

        // which database the app uses, e.g. "Oracle · FREEPDB1"
        String url = Database.describe();
        VBox source = new VBox(3,
                Ui.text(Ui.spaced("Data source"), "source-caption"),
                Ui.text("Oracle  ·  " + url.substring(url.lastIndexOf('/') + 1), "source-value"));
        Tooltip.install(source, new Tooltip(url));

        Button register = Ui.button("Register case", nav::registerCase);
        register.setGraphic(Icons.icon("plus", 14));
        register.getStyleClass().add("topbar-action");

        HBox bar = new HBox(32, brand, links, Ui.spacer(), source, register);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("topbar");
        return bar;
    }

    /** Puts a page in the window and reloads its data, so it always shows the latest rows. */
    private void showPage(String name) {
        View view = pages.get(name);
        currentPage = name;
        content.setContent(view.getView());
        content.setVvalue(0);
        navButtons.get(name.equals("Directory") ? "Cases" : name).setSelected(true);
        view.refresh();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
