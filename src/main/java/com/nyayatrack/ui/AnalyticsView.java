package com.nyayatrack.ui;

import com.nyayatrack.dao.ReportDao;
import com.nyayatrack.model.QueryResult;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Judicial analytics page.
 * Top: six charts (tabs). Click a bar to see the cases behind it on the right.
 * Below: the 12 course SQL queries (with CSV export) and the PL/SQL function and procedures.
 */
public class AnalyticsView implements View {

    /**
     * One chart tab. barsSql returns (label, value) rows, one bar each.
     * membersSql returns (label, item, tag) rows: the items listed under a bar when it is selected.
     */
    private record Metric(String tab, String title, String unit, int decimals, String description,
                          String membersTitle, String barsSql, String membersSql) {
    }

    /** Open cases with an age band 1-4 (under 2 years, 2-4, 4-6, over 6), used by the "Case age" tab. */
    private static final String OPEN_CASE_AGE = """
            SELECT case_number, case_status,
                   CASE WHEN SYSDATE - filing_date < 730  THEN 1
                        WHEN SYSDATE - filing_date < 1460 THEN 2
                        WHEN SYSDATE - filing_date < 2190 THEN 3
                        ELSE 4 END AS age_band
            FROM cases
            WHERE case_status IN ('Pending', 'Active')""";
    private static final String AGE_NAME =
            "DECODE(age_band, 1, 'Under 2 years', 2, '2 to 4 years', 3, '4 to 6 years', 'Over 6 years')";

    private static final List<Metric> METRICS = List.of(
            new Metric("Court delays", "Average days per recorded delay by court", "day", 1,
                    "Average days per recorded delay. Each delay contributes once. "
                            + "Courts without delay records display zero.",
                    "Contributing cases", """
                    SELECT ct.court_name, NVL(ROUND(AVG(cd.delay_days), 1), 0) AS avg_days
                    FROM courts ct
                    LEFT JOIN cases       c  ON ct.court_id  = c.court_id
                    LEFT JOIN hearings    h  ON c.case_id    = h.case_id
                    LEFT JOIN case_delays cd ON h.hearing_id = cd.hearing_id
                    GROUP BY ct.court_id, ct.court_name
                    ORDER BY avg_days DESC, ct.court_name""", """
                    SELECT DISTINCT ct.court_name, c.case_number, c.case_status
                    FROM courts ct
                    JOIN cases       c  ON ct.court_id  = c.court_id
                    JOIN hearings    h  ON c.case_id    = h.case_id
                    JOIN case_delays cd ON h.hearing_id = cd.hearing_id
                    ORDER BY c.case_number"""),
            new Metric("Delay reasons", "Days lost by delay reason", "day", 0,
                    "Total days lost to this reason across every adjourned hearing.",
                    "Affected cases", """
                    SELECT dr.reason_description, NVL(SUM(cd.delay_days), 0) AS days_lost
                    FROM delay_reasons dr
                    JOIN case_delays cd ON dr.reason_id = cd.reason_id
                    GROUP BY dr.reason_id, dr.reason_description
                    ORDER BY days_lost DESC""", """
                    SELECT DISTINCT dr.reason_description, c.case_number, c.case_status
                    FROM delay_reasons dr
                    JOIN case_delays cd ON dr.reason_id  = cd.reason_id
                    JOIN hearings    h  ON cd.hearing_id = h.hearing_id
                    JOIN cases       c  ON h.case_id     = c.case_id
                    ORDER BY c.case_number"""),
            new Metric("Judge workload", "Open cases per judge", "open case", 0,
                    "Pending and Active cases currently assigned to this judge.",
                    "Assigned cases", """
                    SELECT j.judge_name,
                           SUM(CASE WHEN c.case_status IN ('Pending','Active') THEN 1 ELSE 0 END) AS open_cases
                    FROM judges j
                    LEFT JOIN cases c ON j.judge_id = c.judge_id
                    GROUP BY j.judge_id, j.judge_name
                    ORDER BY open_cases DESC, j.judge_name""", """
                    SELECT j.judge_name, c.case_number, c.case_status
                    FROM judges j
                    JOIN cases c ON j.judge_id = c.judge_id
                    ORDER BY c.case_number"""),
            new Metric("Case age", "Age of open cases", "case", 0,
                    "Open cases grouped by the time since they were filed.",
                    "Cases in this group",
                    "SELECT " + AGE_NAME + " AS age_group, COUNT(*) AS cases FROM (" + OPEN_CASE_AGE + ")"
                            + " GROUP BY age_band ORDER BY age_band",
                    "SELECT " + AGE_NAME + " AS age_group, case_number, case_status FROM (" + OPEN_CASE_AGE + ")"
                            + " ORDER BY case_number"),
            new Metric("High delays", "Cases with the most delay days", "day", 0,
                    "Total delay days recorded across all hearings of this case.",
                    "Recorded delays", """
                    SELECT c.case_number, SUM(cd.delay_days) AS total_days
                    FROM cases c
                    JOIN hearings    h  ON c.case_id    = h.case_id
                    JOIN case_delays cd ON h.hearing_id = cd.hearing_id
                    GROUP BY c.case_id, c.case_number
                    HAVING SUM(cd.delay_days) > 0
                    ORDER BY total_days DESC""", """
                    SELECT c.case_number, dr.reason_description, cd.delay_days || ' days' AS days
                    FROM cases c
                    JOIN hearings      h  ON c.case_id    = h.case_id
                    JOIN case_delays   cd ON h.hearing_id = cd.hearing_id
                    JOIN delay_reasons dr ON cd.reason_id = dr.reason_id
                    WHERE cd.delay_days > 0
                    ORDER BY cd.delay_days DESC"""),
            new Metric("Case status", "Cases by status", "case", 0,
                    "Number of cases currently in this status.",
                    "Cases", """
                    SELECT case_status, COUNT(*) AS cases
                    FROM cases
                    GROUP BY case_status
                    ORDER BY cases DESC""", """
                    SELECT case_status, case_number, case_type
                    FROM cases
                    ORDER BY case_number"""));

    private final ReportDao reportDao;

    // ---- charts
    private final ToggleGroup tabs = new ToggleGroup();
    private final Label chartTitle = Ui.cardTitle("");
    private final VBox bars = new VBox(6);
    private final Label detailName = Ui.text("", "detail-name");
    private final Label detailValue = Ui.text("", "detail-value");
    private final Label detailUnit = Ui.text("", "detail-unit");
    private final Label detailText = Ui.text("", "detail-text");
    private final Label membersTitle = Ui.text("", "members-title");
    private final VBox members = new VBox();
    private Metric metric = METRICS.get(0);
    private QueryResult barsResult = new QueryResult(List.of(), List.of());
    private Map<String, List<List<String>>> membersByLabel = new HashMap<>();
    private int selectedBar = 0;

    // ---- course queries and PL/SQL
    private final ComboBox<String> queryBox =
            new ComboBox<>(FXCollections.observableArrayList(ReportDao.QUERIES.keySet()));
    private final TableView<List<String>> queryTable = new TableView<>();
    private final TextArea sqlText = new TextArea();
    private final Spinner<Integer> idInput = new Spinner<>(1, 999, 1);
    private final TextArea output = new TextArea();
    private QueryResult lastResult;

    private final VBox root = new VBox(24);

    public AnalyticsView(ReportDao reportDao) {
        this.reportDao = reportDao;
        build();
    }

    private void build() {
        root.getStyleClass().add("page");
        root.getChildren().addAll(
                new VBox(14, Ui.pageTitle("Judicial analytics"), Ui.rule()),
                tabBar(),
                charts(),
                new VBox(6, Ui.sectionTitle("Course queries"),
                        Ui.text("The 12 analytical queries from Judiciary.sql (Section 3), run against the live database.",
                                "subtle")),
                queryCard(),
                plsqlCard());
    }

    // ------------------------------------------------------------------ charts

    private HBox tabBar() {
        HBox segments = new HBox(8);
        for (Metric m : METRICS) {
            ToggleButton button = new ToggleButton(m.tab());
            button.getStyleClass().add("segment");
            button.setUserData(m);
            button.setToggleGroup(tabs);
            segments.getChildren().add(button);
        }
        ((ToggleButton) segments.getChildren().get(0)).setSelected(true);
        tabs.selectedToggleProperty().addListener((o, oldTab, newTab) -> {
            if (newTab == null) {
                oldTab.setSelected(true); // one tab is always selected
                return;
            }
            metric = (Metric) newTab.getUserData();
            selectedBar = 0;
            loadMetric();
        });
        return segments;
    }

    private HBox charts() {
        Hyperlink export = Ui.link("Export CSV", () -> exportCsv(barsResult, "analytics.csv"));
        export.getStyleClass().add("copper");
        HBox head = new HBox(12, chartTitle, Ui.spacer(), export);
        head.setAlignment(Pos.CENTER_LEFT);
        chartTitle.setWrapText(true);
        VBox chartCard = Ui.card(head, bars);
        HBox.setHgrow(chartCard, Priority.ALWAYS);
        chartCard.setMaxWidth(Double.MAX_VALUE);

        detailName.setWrapText(true);
        detailText.setWrapText(true);
        HBox value = new HBox(10, detailValue, detailUnit);
        value.setAlignment(Pos.BASELINE_LEFT);
        VBox detailCard = Ui.card(
                Ui.text(Ui.spaced("Selected group"), "eyebrow-muted"),
                detailName, value, detailText, membersTitle, members);
        detailCard.setMinWidth(340);
        detailCard.setPrefWidth(420);
        detailCard.setMaxWidth(440);

        HBox row = new HBox(18, chartCard, detailCard);
        row.setFillHeight(false);
        return row;
    }

    private void loadMetric() {
        chartTitle.setText(metric.title());
        try {
            barsResult = reportDao.runQuery(metric.barsSql());
            membersByLabel = new HashMap<>();
            for (List<String> row : reportDao.runQuery(metric.membersSql()).rows()) {
                membersByLabel.computeIfAbsent(row.get(0), k -> new ArrayList<>()).add(row);
            }
        } catch (SQLException e) {
            Ui.error(e);
            return;
        }
        drawBars();
        showDetail();
    }

    private void drawBars() {
        bars.getChildren().clear();
        List<List<String>> rows = barsResult.rows();
        if (rows.isEmpty()) {
            bars.getChildren().add(Ui.text("No data recorded yet.", "subtle"));
            return;
        }
        double max = rows.stream().mapToDouble(r -> Ui.parseNumber(r.get(1))).max().orElse(0);
        for (int i = 0; i < rows.size(); i++) {
            double value = Ui.parseNumber(rows.get(i).get(1));
            VBox bar = Charts.bar(rows.get(i).get(0), format(value) + " " + unit(value),
                    max == 0 ? 0 : value / max, 8);
            bar.getStyleClass().add("bar-row");
            if (i == selectedBar) {
                bar.getStyleClass().add("selected");
            }
            final int index = i;
            bar.setOnMouseClicked(e -> {
                selectedBar = index;
                drawBars();
                showDetail();
            });
            bars.getChildren().add(bar);
        }
    }

    /** The right-hand card: the selected bar's value, what it means, and the cases behind it. */
    private void showDetail() {
        members.getChildren().clear();
        List<List<String>> rows = barsResult.rows();
        if (rows.isEmpty()) {
            detailName.setText("Nothing to show");
            detailValue.setText("");
            detailUnit.setText("");
            detailText.setText(metric.description());
            membersTitle.setText("");
            return;
        }
        List<String> row = rows.get(Math.min(selectedBar, rows.size() - 1));
        double value = Ui.parseNumber(row.get(1));
        detailName.setText(row.get(0));
        detailValue.setText(format(value));
        detailUnit.setText(unit(value));
        detailText.setText(metric.description());

        List<List<String>> items = membersByLabel.getOrDefault(row.get(0), List.of());
        membersTitle.setText(metric.membersTitle() + " (" + items.size() + ")");
        if (items.isEmpty()) {
            members.getChildren().add(Ui.text("None recorded.", "subtle"));
        }
        for (List<String> item : items) {
            HBox line = new HBox(10, Ui.text(item.get(1), "member-name"), Ui.spacer(), Ui.pill(item.get(2)));
            line.setAlignment(Pos.CENTER_LEFT);
            line.getStyleClass().add("member-row");
            members.getChildren().add(line);
        }
    }

    private String format(double value) {
        return metric.decimals() == 1
                ? String.format(Locale.US, "%,.1f", value)
                : Ui.number(Math.round(value));
    }

    private String unit(double value) {
        return value == 1 ? metric.unit() : metric.unit() + "s";
    }

    // ------------------------------------------------------------------ course queries and PL/SQL

    private VBox queryCard() {
        queryBox.getSelectionModel().selectFirst();
        queryBox.setPrefWidth(440);
        queryBox.valueProperty().addListener((o, a, b) -> runSelectedQuery());
        HBox top = new HBox(12, queryBox, Ui.secondaryButton("Export CSV", () -> exportCsv(lastResult, "report.csv")));
        top.setAlignment(Pos.CENTER_LEFT);

        sqlText.setEditable(false);
        sqlText.setPrefRowCount(6);
        sqlText.getStyleClass().add("code-area");

        queryTable.setMinHeight(340);
        queryTable.setPrefHeight(340);
        queryTable.setPlaceholder(Ui.text("This query returned no rows.", "subtle"));

        return Ui.card(top, sqlText, queryTable);
    }

    private VBox plsqlCard() {
        // the number in the spinner is the ID passed to the function / procedure
        Button fn = Ui.secondaryButton("get_total_delay(case_id)", this::runFunction);
        Button courtReport = Ui.secondaryButton("get_court_delay_report(court_id)",
                () -> runProcedure("get_court_delay_report(?)"));
        Button litigant = Ui.secondaryButton("get_litigant_history(litigant_id)",
                () -> runProcedure("get_litigant_history(?)"));
        Button docs = Ui.secondaryButton("get_hearing_documents(case_id)",
                () -> runProcedure("get_hearing_documents(?)"));
        Button audit = Ui.secondaryButton("backlog_audit_report", () -> runProcedure("backlog_audit_report"));

        idInput.setPrefWidth(110);
        HBox idRow = new HBox(12, Ui.text("ID", "field-label"), idInput);
        idRow.setAlignment(Pos.CENTER_LEFT);

        output.setEditable(false);
        output.setPrefRowCount(9);
        output.getStyleClass().add("code-area");
        output.setPromptText("What the function or procedure prints appears here.");

        return Ui.card(
                Ui.cardTitle("PL/SQL function and procedures"),
                Ui.text("Enter a case, court or litigant ID, then run a function or procedure.", "subtle"),
                idRow,
                new FlowPane(10, 10, fn, courtReport, litigant, docs, audit),
                output);
    }

    private void runSelectedQuery() {
        String sql = ReportDao.QUERIES.get(queryBox.getValue());
        sqlText.setText(sql);
        try {
            lastResult = reportDao.runQuery(sql);
            Ui.fillTable(queryTable, lastResult);
        } catch (SQLException e) {
            Ui.error(e);
        }
    }

    private void runFunction() {
        try {
            int caseId = idInput.getValue();
            output.setText("get_total_delay(" + caseId + ") = " + reportDao.callGetTotalDelay(caseId) + " days");
        } catch (SQLException e) {
            Ui.error(e);
        }
    }

    private void runProcedure(String call) {
        try {
            output.setText(reportDao.callProcedure(call, idInput.getValue()));
        } catch (SQLException e) {
            Ui.error(e);
        }
    }

    /** Writes a result (column names + rows) to a UTF-8 CSV file chosen by the user. */
    private void exportCsv(QueryResult result, String defaultName) {
        if (result == null || result.columns().isEmpty()) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName(defaultName);
        File file = chooser.showSaveDialog(root.getScene().getWindow());
        if (file == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(toCsvLine(result.columns()));
        for (List<String> row : result.rows()) {
            lines.add(toCsvLine(row));
        }
        try {
            Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
            Ui.info("Saved " + Ui.plural(result.rows().size(), "row") + " to " + file.getName());
        } catch (IOException e) {
            Ui.error(e);
        }
    }

    private String toCsvLine(List<String> values) {
        List<String> quoted = new ArrayList<>();
        for (String v : values) {
            quoted.add("\"" + v.replace("\"", "\"\"") + "\"");
        }
        return String.join(",", quoted);
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void refresh() {
        loadMetric();
        runSelectedQuery();
    }
}
