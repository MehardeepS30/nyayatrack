package com.nyayatrack.ui;

import com.nyayatrack.dao.ReportDao;
import com.nyayatrack.testsupport.Find;
import com.nyayatrack.testsupport.Fx;
import com.nyayatrack.testsupport.TestDb;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Judicial analytics against the seed data. Expected values worked out by hand from the raw rows, e.g.
 * Calcutta High Court has delays 203 and 239 -> average 221.0; Lawyer absent lost 97 + 132 + 222 = 451 days.
 */
class AnalyticsViewTest {

    private StackPane screen;

    @BeforeAll
    static void freshDatabase() {
        TestDb.reset();
    }

    @BeforeEach
    void openAnalytics() {
        screen = Fx.call(() -> {
            AnalyticsView view = new AnalyticsView(new ReportDao());
            StackPane holder = Fx.mount(view.getView());
            view.refresh();
            Fx.layout(holder);
            return holder;
        });
    }

    private void tab(String name) {
        Find.button(screen, name).fire();
        Fx.layout(screen);
    }

    private List<VBox> barRows() {
        return Find.all(screen, VBox.class, b -> b.getStyleClass().contains("bar-row"));
    }

    private void clickBar(int index) {
        Fx.click(barRows().get(index));
        Fx.layout(screen);
    }

    /** The cases (or delays) listed under "Contributing cases", each as "name tag". */
    private List<String> members() {
        return Find.all(screen, HBox.class, h -> h.getStyleClass().contains("member-row")).stream()
                .map(row -> Find.texts(row, "member-name").get(0) + " "
                        + Find.one(row, Label.class, l -> l.getStyleClass().contains("pill")).getText())
                .toList();
    }

    private boolean hasErrorToast() {
        return !Find.all(screen, Parent.class, p -> p.getStyleClass().contains("toast-error")).isEmpty();
    }

    // breaks if the court averages, their order, the default tab or the details card are wrong
    @Test
    void courtDelaysIsTheFirstChartAndShowsAverageDaysPerDelay() {
        Fx.run(() -> {
            assertTrue(Find.hasText(screen, "Average days per recorded delay by court"));
            assertEquals(List.of("Calcutta High Court", "Patiala House Court", "Mumbai Sessions Court",
                    "Delhi High Court", "Chennai District Court"), Find.texts(screen, "bar-name"));
            assertEquals(List.of("221.0 days", "196.0 days", "181.0 days", "131.0 days", "97.0 days"),
                    Find.texts(screen, "bar-value"));
            assertEquals(List.of("Calcutta High Court"), Find.texts(screen, "detail-name"));
            assertEquals(List.of("221.0"), Find.texts(screen, "detail-value"));
            assertEquals(List.of("days"), Find.texts(screen, "detail-unit"));
            assertEquals(List.of("Contributing cases (1)"), Find.texts(screen, "members-title"));
            assertEquals(List.of("CHC/2021/0561 Pending"), members());
        });
    }

    // breaks if clicking a bar shows another bar's details or the highlight does not follow the click
    @Test
    void clickingABarShowsTheCasesBehindIt() {
        Fx.run(() -> {
            clickBar(2);
            assertEquals(List.of("Mumbai Sessions Court"), Find.texts(screen, "detail-name"));
            assertEquals(List.of("181.0"), Find.texts(screen, "detail-value"));
            assertEquals(List.of("MSC/2020/0347 Active", "MSC/2023/0712 Pending"), members());
            List<Boolean> selected = barRows().stream().map(b -> b.getStyleClass().contains("selected")).toList();
            assertEquals(List.of(false, false, true, false, false), selected);
        });
    }

    // breaks if a new tab keeps the bar position chosen on the previous tab
    @Test
    void switchingTabsStartsAtTheFirstBar() {
        Fx.run(() -> {
            clickBar(2);
            tab("Delay reasons");
            assertEquals(List.of("Lawyer absent"), Find.texts(screen, "detail-name"));
        });
    }

    // breaks if days lost per reason are summed or sorted wrongly
    @Test
    void delayReasonsChartShowsDaysLostPerReason() {
        Fx.run(() -> {
            tab("Delay reasons");
            assertEquals(List.of("Lawyer absent", "Document submission pending", "Witness not present",
                    "Medical grounds", "Petitioner request for adjournment", "Evidence verification pending",
                    "Judge on leave"), Find.texts(screen, "bar-name"));
            assertEquals(List.of("451 days", "408 days", "330 days", "197 days", "195 days", "189 days", "97 days"),
                    Find.texts(screen, "bar-value"));
            assertEquals(List.of("DHC/2019/0112 Pending", "MSC/2020/0347 Active", "MSC/2023/0712 Pending"),
                    members());
        });
    }

    // breaks if closed cases count as workload, judges without cases vanish, or "1 open cases" is shown
    @Test
    void judgeWorkloadChartCountsOpenCasesPerJudge() {
        Fx.run(() -> {
            tab("Judge workload");
            assertEquals(List.of("Justice Priya Menon", "Justice Harpal Singh", "Justice R.K. Sharma",
                    "Justice Sunita Reddy", "Justice A.N. Bose", "Justice Leela Nair", "Justice M.K. Verma"),
                    Find.texts(screen, "bar-name"));
            assertEquals(List.of("2 open cases", "1 open case", "1 open case", "1 open case",
                    "0 open cases", "0 open cases", "0 open cases"), Find.texts(screen, "bar-value"));
        });
    }

    // breaks if closed cases are included or an open case lands in two age groups (or none).
    // Which group a case is in depends on today's date, so only the totals are fixed.
    @Test
    void caseAgeChartPutsEachOpenCaseInExactlyOneGroup() {
        Fx.run(() -> {
            tab("Case age");
            int total = Find.texts(screen, "bar-value").stream()
                    .mapToInt(v -> Integer.parseInt(v.split(" ")[0])).sum();
            assertEquals(5, total);
            List<String> cases = new ArrayList<>();
            for (int i = 0; i < barRows().size(); i++) {
                clickBar(i);
                members().forEach(m -> cases.add(m.split(" ")[0]));
            }
            cases.sort(null);
            assertEquals(List.of("CHC/2021/0561", "DHC/2019/0112", "MSC/2020/0347", "MSC/2023/0712",
                    "PHC/2022/0203"), cases);
        });
    }

    // breaks if per-case totals are wrong, cases with no delay appear, or a case's delays are not listed
    @Test
    void highDelaysChartRanksCasesByTotalDelay() {
        Fx.run(() -> {
            tab("High delays");
            assertEquals(List.of("CHC/2021/0561", "DHC/2019/0112", "PHC/2022/0203", "MSC/2020/0347",
                    "MSC/2023/0712", "CDC/2018/0089"), Find.texts(screen, "bar-name"));
            assertEquals(List.of("442 days", "393 days", "392 days", "321 days", "222 days", "97 days"),
                    Find.texts(screen, "bar-value"));
            assertEquals(List.of("Document submission pending 239 days", "Witness not present 203 days"), members());
        });
    }

    // breaks if a status is miscounted
    @Test
    void caseStatusChartCountsCasesPerStatus() {
        Fx.run(() -> {
            tab("Case status");
            Map<String, String> counts = new LinkedHashMap<>();
            List<String> names = Find.texts(screen, "bar-name");
            List<String> values = Find.texts(screen, "bar-value");
            for (int i = 0; i < names.size(); i++) {
                counts.put(names.get(i), values.get(i));
            }
            assertEquals(Map.of("Pending", "3 cases", "Active", "2 cases", "Closed", "3 cases"), counts);
        });
    }

    // breaks if picking a course query does not run it (stale SQL or results) or a query fails
    @Test
    void everyCourseQueryRunsAndShowsItsSqlAndResults() {
        Fx.run(() -> {
            @SuppressWarnings("unchecked")
            ComboBox<String> queries = Find.one(screen, ComboBox.class, c -> c.getItems().size() == 12);
            TableView<?> results = Find.all(screen, TableView.class, t -> true).get(0);
            TextArea sql = Find.one(screen, TextArea.class, t -> t.getPromptText() == null || t.getPromptText().isEmpty());
            for (String query : queries.getItems()) {
                queries.setValue(query);
                assertEquals(ReportDao.QUERIES.get(query), sql.getText(), query);
                assertFalse(results.getColumns().isEmpty(), query);
                assertFalse(hasErrorToast(), query + ": " + Find.toasts(screen));
            }
            queries.setValue(queries.getItems().get(0)); // Q1: total delay per case, largest first
            assertEquals("CHC/2021/0561", ((List<?>) results.getItems().get(0)).get(0));
        });
    }

    private String runPlsql(String button, int id) {
        @SuppressWarnings("unchecked")
        Spinner<Integer> idInput = Find.one(screen, Spinner.class, s -> true);
        idInput.getValueFactory().setValue(id);
        Find.button(screen, button).fire();
        return Find.one(screen, TextArea.class, t -> t.getPromptText() != null && !t.getPromptText().isEmpty())
                .getText();
    }

    // breaks if the function is called with the wrong ID or its result is not shown
    @Test
    void totalDelayFunctionPrintsTheCaseTotal() {
        String output = Fx.call(() -> runPlsql("get_total_delay(case_id)", 4));
        assertEquals("get_total_delay(4) = 442 days", output);
    }

    // breaks if a procedure's printed report (DBMS_OUTPUT) is not read back and shown
    @Test
    void courtDelayProcedurePrintsItsReport() {
        String output = Fx.call(() -> runPlsql("get_court_delay_report(court_id)", 4));
        assertTrue(output.contains("Delay Report: Calcutta High Court") && output.contains("CHC/2021/0561"), output);
    }
}
