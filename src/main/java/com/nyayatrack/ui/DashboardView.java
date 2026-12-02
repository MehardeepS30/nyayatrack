package com.nyayatrack.ui;

import com.nyayatrack.dao.CaseDao;
import com.nyayatrack.dao.ReportDao;
import com.nyayatrack.model.CaseRecord;
import com.nyayatrack.model.PriorityResult;
import com.nyayatrack.model.QueryResult;
import com.nyayatrack.service.CaseService;
import com.nyayatrack.service.PriorityService;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dashboard page, top to bottom:
 * 1. Hero: the title, the scales drawing and the review queue (open cases, highest priority first).
 * 2. Registry overview: the cream panel with totals, the case status ring and the common delay reasons.
 * 3. Priority queue: every open case ranked by PriorityService.
 */
public class DashboardView implements View {

    /** How often each delay reason was recorded. */
    private static final String DELAY_REASON_COUNTS = """
            SELECT dr.reason_description, COUNT(cd.delay_id) AS times
            FROM delay_reasons dr
            JOIN case_delays cd ON dr.reason_id = cd.reason_id
            GROUP BY dr.reason_id, dr.reason_description
            ORDER BY times DESC, dr.reason_description""";

    private final CaseDao caseDao;
    private final ReportDao reportDao;
    private final PriorityService priorityService;
    private final Navigator nav;

    // review queue in the hero
    private List<PriorityResult> queue = List.of();
    private int queueIndex = 0;
    private final Label queueCaption = Ui.text("", "eyebrow");
    private final Label queueNumber = Ui.text("", "queue-number");
    private final Label queueMeta = Ui.text("", "queue-meta");

    // registry overview
    private final Label registered = Ui.text("0", "parch-big");
    private final VBox classification = new VBox();
    private final Label openCases = Ui.text("0", "parch-mid");
    private final Label highPriority = Ui.text("0", "parch-mid");
    private final Label delayDays = Ui.text("0", "parch-mid");
    private final HBox statusChart = new HBox(30);
    private final VBox delayReasons = new VBox(16);

    private final TableView<PriorityResult> queueTable = new TableView<>();
    private final VBox root = new VBox();

    public DashboardView(CaseDao caseDao, ReportDao reportDao, PriorityService priorityService, Navigator nav) {
        this.caseDao = caseDao;
        this.reportDao = reportDao;
        this.priorityService = priorityService;
        this.nav = nav;
        build();
    }

    private void build() {
        VBox body = new VBox(28,
                header("Registry overview", Ui.arrowLink("Open case register", () -> nav.show("Cases"))),
                registryPanel(),
                chartCards(),
                header("Priority queue", Ui.arrowLink("Hearing management", () -> nav.show("Hearings"))),
                priorityCard());
        body.getStyleClass().add("page");
        root.getChildren().addAll(hero(), body);
    }

    // ------------------------------------------------------------------ 1. hero

    private Node hero() {
        VBox headline = new VBox(-36, // negative spacing pulls the two big lines together
                Ui.text("The case", "hero-line"),
                Ui.text("register.", "hero-line-italic"));

        Button browse = Ui.button("Browse cases", () -> nav.show("Cases"));
        browse.getStyleClass().add("hero-primary");
        Hyperlink docket = Ui.link("Hearing docket", () -> nav.show("Hearings"));
        Hyperlink analytics = Ui.link("Judicial analytics", () -> nav.show("Analytics"));
        docket.getStyleClass().add("hero-link");
        analytics.getStyleClass().add("hero-link");
        HBox actions = new HBox(22, browse, docket, analytics);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox left = new VBox(28, Ui.eyebrow("Judicial case registry"), headline, actions);
        left.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(left, Priority.ALWAYS);

        // review queue: step through the open cases, highest priority first
        queueNumber.setOnMouseClicked(e -> {
            if (!queue.isEmpty()) {
                nav.openCase(queue.get(queueIndex).caseRecord().id());
            }
        });
        HBox queueBox = new HBox(10,
                new VBox(6, queueCaption, queueNumber, queueMeta),
                Ui.spacer(),
                squareButton("chevronLeft", () -> moveQueue(-1)),
                squareButton("chevronRight", () -> moveQueue(1)));
        queueBox.setAlignment(Pos.CENTER_LEFT);
        queueBox.getStyleClass().add("queue");
        queueBox.setMaxWidth(620);

        VBox right = new VBox(16, ScalesArt.create(), queueBox);
        right.setAlignment(Pos.CENTER);

        HBox hero = new HBox(40, left, right);
        hero.setAlignment(Pos.CENTER_LEFT);
        hero.getStyleClass().add("hero");
        return hero;
    }

    private Button squareButton(String icon, Runnable action) {
        Button button = Ui.button("", action);
        button.setGraphic(Icons.icon(icon, 16));
        button.getStyleClass().add("square");
        return button;
    }

    private void moveQueue(int step) {
        if (!queue.isEmpty()) {
            queueIndex = (queueIndex + step + queue.size()) % queue.size();
            showQueueItem();
        }
    }

    private void showQueueItem() {
        if (queue.isEmpty()) {
            queueCaption.setText(Ui.spaced("Review queue  /  empty"));
            queueNumber.setText("No open cases");
            queueMeta.setText("Every case in the registry is closed.");
            return;
        }
        PriorityResult item = queue.get(queueIndex);
        queueCaption.setText(Ui.spaced("Review queue   /   " + (queueIndex + 1) + " of " + queue.size()));
        queueNumber.setText(item.caseRecord().number());
        queueMeta.setText(item.caseRecord().courtName() + "  ·  " + item.score() + "/100 priority");
    }

    // ------------------------------------------------------------------ 2. registry overview

    private HBox header(String title, Node link) {
        HBox header = new HBox(Ui.sectionTitle(title), Ui.spacer(), link);
        header.setAlignment(Pos.BOTTOM_LEFT);
        return header;
    }

    /** The cream panel: total cases, cases per type, then open / high priority / delay totals. */
    private Node registryPanel() {
        StackPane seal = new StackPane(Icons.icon("scale", 44));
        seal.getStyleClass().add("parch-seal");
        seal.setMinSize(96, 96);
        seal.setMaxSize(96, 96);

        HBox total = new HBox(new VBox(0, Ui.text("Registered cases", "parch-caption"), registered), Ui.spacer(), seal);
        total.setAlignment(Pos.CENTER_LEFT);
        total.setMinWidth(320);
        total.setPrefWidth(440);

        Region divider = new Region();
        divider.getStyleClass().add("parch-vline");

        VBox types = new VBox(10, Ui.text(Ui.spaced("Case classification"), "parch-eyebrow"), classification);
        HBox.setHgrow(types, Priority.ALWAYS);
        HBox top = new HBox(44, total, divider, types);

        VBox doubleRule = new VBox(3, parchRule(), parchRule());

        HBox totals = new HBox(
                totalBox("Open cases", openCases),
                totalBox("High priority", highPriority),
                totalBox("Recorded delay days", delayDays));

        VBox panel = new VBox(26, top, doubleRule, totals);
        panel.getStyleClass().add("parchment");
        return panel;
    }

    private Region parchRule() {
        Region rule = new Region();
        rule.getStyleClass().add("parch-rule");
        return rule;
    }

    private VBox totalBox(String caption, Label value) {
        VBox box = new VBox(4, Ui.text(caption, "parch-caption"), value);
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setPrefWidth(0); // equal thirds
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    /** One line of "Case classification": type, count, arrow. Clicking it lists those cases. */
    private HBox typeRow(String type, long count) {
        HBox row = new HBox(12,
                Ui.text(type, "parch-row-name"), Ui.spacer(),
                Ui.text(String.valueOf(count), "parch-row-count"), Icons.icon("arrowUpRight", 13));
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("parch-row");
        row.setCursor(Cursor.HAND);
        row.setOnMouseClicked(e -> nav.showCasesOfType(type));
        return row;
    }

    private Node chartCards() {
        statusChart.setAlignment(Pos.CENTER_LEFT);
        VBox statusCard = Ui.card(Ui.cardTitle("Case status"), statusChart);
        VBox reasonsCard = Ui.card(Ui.cardTitle("Common delay reasons"), delayReasons);
        for (VBox card : List.of(statusCard, reasonsCard)) {
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setPrefWidth(0); // equal halves
            card.setMaxWidth(Double.MAX_VALUE);
        }
        return new HBox(18, statusCard, reasonsCard);
    }

    private void showStatus(List<CaseRecord> cases) {
        long pending = cases.stream().filter(c -> c.status().equals("Pending")).count();
        long active = cases.stream().filter(c -> c.status().equals("Active")).count();
        long closed = cases.stream().filter(c -> c.status().equals("Closed")).count();

        VBox legend = new VBox(12, legendRow("Pending", pending), legendRow("Active", active), legendRow("Closed", closed));
        legend.setAlignment(Pos.CENTER_LEFT);
        statusChart.getChildren().setAll(
                Charts.donut(List.of(
                        new Charts.Slice("Pending", pending, "#c99a3c"),
                        new Charts.Slice("Active", active, "#2f8f7d"),
                        new Charts.Slice("Closed", closed, "#8d9db6")), 140, 16),
                legend);
    }

    private HBox legendRow(String status, long count) {
        HBox row = new HBox(10, Ui.pill(status), Ui.text(String.valueOf(count), "legend-count"));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private void showDelayReasons(QueryResult result) {
        delayReasons.getChildren().clear();
        if (result.rows().isEmpty()) {
            delayReasons.getChildren().add(Ui.text("No delays recorded yet.", "subtle"));
            return;
        }
        double max = result.rows().stream().mapToDouble(r -> Ui.parseNumber(r.get(1))).max().orElse(1);
        for (List<String> row : result.rows().subList(0, Math.min(5, result.rows().size()))) {
            double times = Ui.parseNumber(row.get(1));
            delayReasons.getChildren().add(Charts.bar(row.get(0), Ui.number((long) times), times / max, 4));
        }
    }

    // ------------------------------------------------------------------ 3. priority queue

    private Node priorityCard() {
        queueTable.getColumns().addAll(List.<TableColumn<PriorityResult, ?>>of(
                Ui.<PriorityResult>nodeColumn("Case number", r -> caseLink(r.caseRecord())),
                Ui.<PriorityResult>column("Court", r -> r.caseRecord().courtName()),
                Ui.<PriorityResult>column("Filed", r -> r.caseRecord().filingDate()),
                Ui.<PriorityResult>column("Delay days", r -> r.caseRecord().delayDays()),
                Ui.<PriorityResult>column("Adjournments", r -> r.caseRecord().adjournments()),
                Ui.<PriorityResult>nodeColumn("Status", r -> Ui.pill(r.caseRecord().status())),
                Ui.<PriorityResult>nodeColumn("Priority", DashboardView::priorityCell)));
        queueTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        queueTable.setPlaceholder(Ui.text("No open cases.", "subtle"));
        Ui.autoHeight(queueTable);

        return Ui.card(
                Ui.text("Open cases ranked by score out of 100 (case age + delay days + adjournments). "
                        + "Click a case number to open its hearings.", "subtle"),
                queueTable);
    }

    private Hyperlink caseLink(CaseRecord c) {
        Hyperlink link = Ui.link(c.number(), () -> nav.openCase(c.id()));
        link.getStyleClass().add("case-link");
        return link;
    }

    /** "HIGH 85": the level as a pill, then the score. Also used by the Cases page. */
    static Node priorityCell(PriorityResult p) {
        HBox cell = new HBox(8, Ui.pill(p.level().toUpperCase()), Ui.text(String.valueOf(p.score()), "score"));
        cell.setAlignment(Pos.CENTER_LEFT);
        return cell;
    }

    // ------------------------------------------------------------------ View

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void refresh() {
        try {
            List<CaseRecord> cases = caseDao.findAllCases();
            queue = priorityService.rank(cases, LocalDate.now());

            registered.setText(Ui.number(cases.size()));

            // cases per type; LinkedHashMap keeps the order of CASE_TYPES
            Map<String, Long> perType = new LinkedHashMap<>();
            CaseService.CASE_TYPES.forEach(type -> perType.put(type, 0L));
            cases.forEach(c -> perType.merge(c.type(), 1L, Long::sum));
            classification.getChildren().clear();
            perType.forEach((type, count) -> classification.getChildren().add(typeRow(type, count)));

            openCases.setText(Ui.number(cases.stream().filter(CaseRecord::isOpen).count()));
            highPriority.setText(Ui.number(queue.stream().filter(p -> "High".equals(p.level())).count()));
            delayDays.setText(Ui.number(cases.stream().mapToLong(CaseRecord::delayDays).sum()));

            showStatus(cases);
            showDelayReasons(reportDao.runQuery(DELAY_REASON_COUNTS));

            queueTable.setItems(FXCollections.observableArrayList(queue));
            queueIndex = Math.max(0, Math.min(queueIndex, queue.size() - 1));
            showQueueItem();
        } catch (SQLException e) {
            Ui.error(e);
        }
    }
}
