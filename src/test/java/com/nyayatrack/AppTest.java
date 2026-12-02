package com.nyayatrack;

import com.nyayatrack.testsupport.Find;
import com.nyayatrack.testsupport.Fx;
import com.nyayatrack.testsupport.TestDb;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The whole window: top bar, page switching and the links between pages. Opens a real window per test. */
class AppTest {

    private Stage stage;
    private Parent root;

    @BeforeEach
    void startApp() {
        TestDb.reset();
        Fx.run(() -> {
            stage = new Stage();
            new App().start(stage);
            root = stage.getScene().getRoot();
            settle();
        });
    }

    @AfterEach
    void closeApp() {
        Fx.run(() -> stage.close());
    }

    /** Lays the window out now, so tables have built their rows. Call on the FX thread. */
    private void settle() {
        root.applyCss();
        root.layout();
        root.applyCss();
        root.layout();
    }

    private ToggleButton nav(String page) {
        return Find.one(root, ToggleButton.class, b -> b.getStyleClass().contains("nav-item") && page.equals(b.getText()));
    }

    private String selectedNav() {
        return Find.one(root, ToggleButton.class, b -> b.getStyleClass().contains("nav-item") && b.isSelected())
                .getText();
    }

    /** The current page's big title, or "Dashboard" for the dashboard (which has the hero instead). */
    private String page() {
        List<String> titles = Find.texts(root, "page-title");
        return titles.isEmpty() && Find.hasText(root, "The case") ? "Dashboard" : String.join("|", titles);
    }

    // breaks if the app does not open on the dashboard
    @Test
    void opensOnTheDashboard() {
        Fx.run(() -> {
            assertEquals("Dashboard", page());
            assertEquals("Dashboard", selectedNav());
        });
    }

    // breaks if a top-bar link shows the wrong page or highlights the wrong link
    @Test
    void topBarLinksSwitchPages() {
        Fx.run(() -> {
            nav("Cases").fire();
            assertEquals("Case register", page());
            assertEquals("Cases", selectedNav());
            nav("Hearings").fire();
            assertEquals("Hearing management", page());
            nav("Analytics").fire();
            assertEquals("Judicial analytics", page());
            assertEquals("Analytics", selectedNav());
            Fx.click(Find.one(root, HBox.class, h -> Find.hasText(h, "NyayaTrack") && h.getChildren().size() == 2));
            assertEquals("Dashboard", page());
        });
    }

    // breaks if clicking the selected link again un-highlights every link
    @Test
    void clickingTheCurrentPageLinkKeepsItHighlighted() {
        Fx.run(() -> {
            nav("Dashboard").fire();
            assertEquals("Dashboard", selectedNav());
        });
    }

    // breaks if the directory cannot be reached or leaves no top-bar link highlighted
    @Test
    void directoryOpensFromTheCaseRegisterUnderCases() {
        Fx.run(() -> {
            nav("Cases").fire();
            Find.button(root, "Court and people directory").fire();
            assertEquals("Court and people directory", page());
            assertEquals("Cases", selectedNav());
        });
    }

    // breaks if a case number on the dashboard does not open that case on the Hearings page
    @Test
    void caseNumberOnTheDashboardOpensThatCaseInHearings() {
        Fx.run(() -> {
            Find.one(root, Hyperlink.class, h -> "CHC/2021/0561".equals(h.getText())).fire();
            assertEquals("Hearing management", page());
            assertEquals("Hearings", selectedNav());
            assertEquals(List.of("CHC/2021/0561"), Find.texts(root, "case-heading"));
        });
    }

    // breaks if a case type on the dashboard does not open the case register filtered to it
    @Test
    void caseTypeOnTheDashboardOpensTheCaseRegisterFiltered() {
        Fx.run(() -> {
            Fx.click(Find.one(root, HBox.class, row -> row.getStyleClass().contains("parch-row")
                    && Find.hasText(row, "Family")));
            assertEquals("Case register", page());
            assertTrue(Find.hasText(root, "Showing 1 of 8 cases"));
        });
    }

    // breaks if the top bar names the wrong database
    @Test
    void topBarShowsWhichDatabaseIsUsed() {
        Fx.run(() -> assertTrue(Find.hasText(root, "Oracle  ·  FREEPDB1")));
    }

    // breaks if the top-bar button does not open the form, or the page underneath is not refreshed after saving
    @Test
    void registeringFromTheTopBarUpdatesThePageUnderneath() {
        Fx.run(() -> {
            assertEquals(List.of("8"), Find.texts(root, "parch-big"));
            Find.one(root, Button.class, b -> b.getStyleClass().contains("topbar-action")).fire();
            Parent form = Find.modal(root);
            assertNotNull(form);
            assertTrue(Find.hasText(form, "Register a new case"));

            ((TextField) Find.field(form, "Case number")).setText("TST/2026/0100");
            choose(Find.field(form, "Case type"), "Family");
            choose(Find.field(form, "Court"), "Delhi High Court");
            choose(Find.field(form, "Judge"), "Justice M.K. Verma");
            choose(Find.field(form, "Petitioner"), "Anjali Sharma");
            choose(Find.field(form, "Respondent"), "Ramesh Gupta");
            Find.buttons(form, "Register case").get(0).fire();
            settle();

            assertEquals(null, Find.modal(root));
            assertEquals(List.of("9"), Find.texts(root, "parch-big"));
        });
    }

    @SuppressWarnings("unchecked")
    private static void choose(javafx.scene.Node box, String text) {
        ComboBox<Object> combo = (ComboBox<Object>) box;
        combo.setValue(combo.getItems().stream().filter(i -> i.toString().startsWith(text)).findFirst()
                .orElseThrow(() -> new AssertionError("no option " + text + " in " + combo.getItems())));
    }
}
