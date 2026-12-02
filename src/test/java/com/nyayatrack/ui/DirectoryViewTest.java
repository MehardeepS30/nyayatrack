package com.nyayatrack.ui;

import com.nyayatrack.dao.ReportDao;
import com.nyayatrack.testsupport.Find;
import com.nyayatrack.testsupport.Fx;
import com.nyayatrack.testsupport.RecordingNavigator;
import com.nyayatrack.testsupport.TestDb;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Court and people directory against the seed data: 5 courts, 7 judges, 4 lawyers, 10 litigants. */
class DirectoryViewTest {

    private RecordingNavigator nav;
    private StackPane screen;

    @BeforeAll
    static void freshDatabase() {
        TestDb.reset();
    }

    @BeforeEach
    void openDirectory() {
        nav = new RecordingNavigator();
        screen = Fx.call(() -> {
            DirectoryView view = new DirectoryView(new ReportDao(), nav);
            StackPane holder = Fx.mount(view.getView());
            view.refresh();
            Fx.layout(holder);
            return holder;
        });
    }

    @SuppressWarnings("unchecked")
    private TableView<List<String>> table() {
        return Find.one(screen, TableView.class, t -> true);
    }

    private String countText() {
        return Find.one(screen, Label.class, l -> l.getStyleClass().contains("subtle")
                && l.getText() != null && l.getText().matches("\\d+ \\w+")).getText();
    }

    // breaks if a list button loads the wrong list, or the count does not match the rows
    @Test
    void eachListShowsAllItsRowsAndCountsThem() {
        Fx.run(() -> {
            assertEquals("5 courts", countText());
            assertEquals(5, table().getItems().size());
            Find.button(screen, "Judges").fire();
            assertEquals("7 judges", countText());
            assertEquals(7, table().getItems().size());
            Find.button(screen, "Lawyers").fire();
            assertEquals("4 lawyers", countText());
            Find.button(screen, "Litigants").fire();
            assertEquals("10 litigants", countText());
            assertEquals(10, table().getItems().size());
        });
    }

    // breaks if SQL column names reach the headers unformatted
    @Test
    void headersAreReadable() {
        Fx.run(() -> assertEquals(List.of("Court id", "Court name", "Court type", "City", "State"),
                table().getColumns().stream().map(TableColumn::getText).toList()));
    }

    // breaks if the judges list miscounts open cases (Justice Priya Menon has one Active and one Pending case)
    @Test
    void judgesListShowsOpenCasesPerJudge() {
        Fx.run(() -> {
            Find.button(screen, "Judges").fire();
            List<String> menon = table().getItems().stream()
                    .filter(row -> row.contains("Justice Priya Menon")).findFirst().orElseThrow();
            assertEquals("2", menon.get(menon.size() - 1));
        });
    }

    // breaks if the back link goes somewhere else
    @Test
    void backLinkReturnsToTheCaseRegister() {
        Fx.run(() -> Find.button(screen, "Case register").fire());
        assertEquals(List.of("show Cases"), nav.calls);
    }
}
