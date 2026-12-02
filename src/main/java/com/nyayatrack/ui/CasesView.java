package com.nyayatrack.ui;

import com.nyayatrack.dao.CaseDao;
import com.nyayatrack.model.CaseRecord;
import com.nyayatrack.model.CaseRegistration;
import com.nyayatrack.model.Court;
import com.nyayatrack.model.Judge;
import com.nyayatrack.model.Lawyer;
import com.nyayatrack.model.Litigant;
import com.nyayatrack.model.PriorityResult;
import com.nyayatrack.service.CaseService;
import com.nyayatrack.service.PriorityService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Case register page: filters (number, type, status, court) above the table of all cases.
 * "Register case" opens a pop-up form; a case number opens that case on the Hearings page.
 */
public class CasesView implements View {

    private static final String ALL_TYPES = "All types";
    private static final String ALL_STATUSES = "All statuses";
    private static final String ALL_COURTS = "All courts";

    private final CaseDao caseDao;
    private final CaseService caseService;
    private final PriorityService priorityService;
    private final Navigator nav;

    // the table shows allCases -> filtered by the controls -> sorted by the clicked column header
    private final ObservableList<CaseRecord> allCases = FXCollections.observableArrayList();
    private final FilteredList<CaseRecord> shownCases = new FilteredList<>(allCases);
    private final TableView<CaseRecord> table = new TableView<>();
    private final Map<Integer, PriorityResult> priorities = new HashMap<>();

    private final TextField search = new TextField();
    private final ComboBox<String> typeFilter = new ComboBox<>();
    private final ComboBox<String> statusFilter = new ComboBox<>();
    private final ComboBox<String> courtFilter = new ComboBox<>();
    private final Label countLabel = Ui.text("", "subtle");

    private final VBox root = new VBox(24);

    public CasesView(CaseDao caseDao, CaseService caseService, PriorityService priorityService, Navigator nav) {
        this.caseDao = caseDao;
        this.caseService = caseService;
        this.priorityService = priorityService;
        this.nav = nav;
        build();
    }

    private void build() {
        // ---- filters (they apply as you type / choose; Search does the same)
        search.setPromptText("Number, court or judge");
        typeFilter.getItems().add(ALL_TYPES);
        typeFilter.getItems().addAll(CaseService.CASE_TYPES);
        typeFilter.setValue(ALL_TYPES);
        statusFilter.getItems().addAll(ALL_STATUSES, "Pending", "Active", "Closed");
        statusFilter.setValue(ALL_STATUSES);
        courtFilter.getItems().add(ALL_COURTS);
        courtFilter.setValue(ALL_COURTS);

        search.textProperty().addListener((o, a, b) -> applyFilter());
        typeFilter.valueProperty().addListener((o, a, b) -> applyFilter());
        statusFilter.valueProperty().addListener((o, a, b) -> applyFilter());
        courtFilter.valueProperty().addListener((o, a, b) -> applyFilter());

        search.setPrefWidth(230);
        typeFilter.setPrefWidth(170);
        statusFilter.setPrefWidth(170);
        courtFilter.setPrefWidth(230);
        HBox filters = new HBox(14,
                Ui.field("Case number", search),
                Ui.field("Types", typeFilter),
                Ui.field("Statuses", statusFilter),
                Ui.field("Court", courtFilter),
                Ui.button("Search", this::applyFilter));
        filters.setAlignment(Pos.BOTTOM_LEFT);

        // ---- table
        SortedList<CaseRecord> sorted = new SortedList<>(shownCases);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        table.getColumns().addAll(List.<TableColumn<CaseRecord, ?>>of(
                Ui.<CaseRecord>nodeColumn("Case number", this::caseLink),
                Ui.<CaseRecord>column("Type", CaseRecord::type),
                Ui.<CaseRecord>column("Filed", CaseRecord::filingDate),
                Ui.<CaseRecord>column("Court", CaseRecord::courtName),
                Ui.<CaseRecord>column("Judge", CaseRecord::judgeName),
                Ui.<CaseRecord>nodeColumn("Status", c -> Ui.pill(c.status())),
                Ui.<CaseRecord>column("Delay days", CaseRecord::delayDays),
                Ui.<CaseRecord>nodeColumn("Priority", this::priorityCell)));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(Ui.text("No cases match these filters.", "subtle"));
        Ui.autoHeight(table);

        // ---- page
        Hyperlink directory = Ui.link("Court and people directory", () -> nav.show("Directory"));
        HBox actions = new HBox(20, Ui.button("Register case", () -> openRegisterForm(null)), directory);
        actions.setAlignment(Pos.CENTER_LEFT);

        root.getStyleClass().add("page");
        root.getChildren().addAll(
                new VBox(14, Ui.pageTitle("Case register"), Ui.rule()),
                actions,
                Ui.card(filters, countLabel, table));
    }

    private Hyperlink caseLink(CaseRecord c) {
        Hyperlink link = Ui.link(c.number(), () -> nav.openCase(c.id()));
        link.getStyleClass().add("case-link");
        return link;
    }

    /** Open cases show their priority ("HIGH 85"); closed cases show a dash. */
    private Node priorityCell(CaseRecord c) {
        PriorityResult p = priorities.get(c.id());
        return p == null ? Ui.text("—", "subtle") : DashboardView.priorityCell(p);
    }

    private void applyFilter() {
        String text = search.getText() == null ? "" : search.getText().trim().toLowerCase();
        String type = typeFilter.getValue();
        String status = statusFilter.getValue();
        String court = courtFilter.getValue();
        shownCases.setPredicate(c ->
                (type == null || type.equals(ALL_TYPES) || c.type().equals(type))
                        && (status == null || status.equals(ALL_STATUSES) || c.status().equals(status))
                        && (court == null || court.equals(ALL_COURTS) || c.courtName().equals(court))
                        && (text.isEmpty()
                        || c.number().toLowerCase().contains(text)
                        || c.courtName().toLowerCase().contains(text)
                        || c.judgeName().toLowerCase().contains(text)));
        countLabel.setText("Showing " + shownCases.size() + " of " + Ui.plural(allCases.size(), "case"));
    }

    /** Called from the dashboard's "Case classification" rows: show only one type. */
    public void filterByType(String type) {
        search.clear();
        statusFilter.setValue(ALL_STATUSES);
        courtFilter.setValue(ALL_COURTS);
        typeFilter.setValue(type);
    }

    /**
     * The "Register a new case" pop-up: collect the form -> CaseService validates -> CaseDao saves.
     *
     * @param afterSave run after a successful save (App uses it to refresh the page underneath), may be null
     */
    public void openRegisterForm(Runnable afterSave) {
        TextField number = new TextField();
        number.setPromptText("e.g. DHC/2026/0901");
        ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList(CaseService.CASE_TYPES));
        DatePicker filed = new DatePicker(LocalDate.now());
        ComboBox<Court> court = new ComboBox<>();
        ComboBox<Judge> judge = new ComboBox<>();
        ComboBox<Litigant> petitioner = new ComboBox<>();
        ComboBox<Litigant> respondent = new ComboBox<>();
        ComboBox<Lawyer> petitionerLawyer = new ComboBox<>();
        ComboBox<Lawyer> respondentLawyer = new ComboBox<>();

        type.setPromptText("Choose type");
        court.setPromptText("Choose court");
        judge.setPromptText("Choose a court first");
        petitioner.setPromptText("Choose petitioner");
        respondent.setPromptText("Choose respondent");
        petitionerLawyer.setPromptText("Optional");
        respondentLawyer.setPromptText("Optional");

        try {
            court.getItems().setAll(caseDao.findCourts());
            List<Litigant> litigants = caseDao.findLitigants();
            petitioner.getItems().setAll(litigants);
            respondent.getItems().setAll(litigants);
            List<Lawyer> lawyers = caseDao.findLawyers();
            petitionerLawyer.getItems().setAll(lawyers);
            respondentLawyer.getItems().setAll(lawyers);
        } catch (SQLException e) {
            Ui.error(e);
            return;
        }
        // when the court changes, load only the active judges of that court
        court.valueProperty().addListener((o, oldCourt, newCourt) -> {
            judge.getItems().clear();
            judge.setPromptText(newCourt == null ? "Choose a court first" : "Choose judge");
            if (newCourt != null) {
                try {
                    judge.getItems().setAll(caseDao.findActiveJudges(newCourt.id()));
                } catch (SQLException e) {
                    Ui.error(e);
                }
            }
        });

        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(14);
        ColumnConstraints left = new ColumnConstraints();
        left.setPercentWidth(50);
        ColumnConstraints right = new ColumnConstraints();
        right.setPercentWidth(50);
        grid.getColumnConstraints().addAll(left, right);
        grid.add(Ui.field("Case number", number), 0, 0, 2, 1);
        grid.add(Ui.field("Case type", type), 0, 1);
        grid.add(Ui.field("Filing date", filed), 1, 1);
        grid.add(Ui.field("Court", court), 0, 2);
        grid.add(Ui.field("Judge", judge), 1, 2);
        grid.add(Ui.field("Petitioner", petitioner), 0, 3);
        grid.add(Ui.field("Respondent", respondent), 1, 3);
        grid.add(Ui.field("Petitioner lawyer", petitionerLawyer), 0, 4);
        grid.add(Ui.field("Respondent lawyer", respondentLawyer), 1, 4);
        Hyperlink clearLawyers = Ui.link("Clear lawyer choices", () -> {
            petitionerLawyer.setValue(null);
            respondentLawyer.setValue(null);
        });
        clearLawyers.getStyleClass().add("copper");
        grid.add(clearLawyers, 1, 5);

        Dialogs.form("Case registry", "Register a new case", grid, "Register case", () -> {
            CaseRegistration form = new CaseRegistration(
                    number.getText(), type.getValue(), filed.getValue(),
                    court.getValue(), judge.getValue(),
                    petitioner.getValue(), respondent.getValue(),
                    petitionerLawyer.getValue(), respondentLawyer.getValue());
            int newId = caseService.register(form); // throws InvalidCaseException -> shown in the form
            refresh();
            // show the number as saved (CaseService trims and upper-cases it), not as typed
            String saved = allCases.stream().filter(c -> c.id() == newId).map(CaseRecord::number)
                    .findFirst().orElse(number.getText().trim());
            Ui.info("Case " + saved + " registered (case_id " + newId + ", status Pending).");
            if (afterSave != null) {
                afterSave.run();
            }
        });
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void refresh() {
        try {
            List<CaseRecord> cases = caseDao.findAllCases();
            priorities.clear();
            for (PriorityResult p : priorityService.rank(cases, LocalDate.now())) {
                priorities.put(p.caseRecord().id(), p);
            }
            allCases.setAll(cases);

            // court filter: keep the chosen court if it still exists
            String chosen = courtFilter.getValue();
            List<String> courts = cases.stream().map(CaseRecord::courtName).distinct().sorted().toList();
            courtFilter.getItems().setAll(ALL_COURTS);
            courtFilter.getItems().addAll(courts);
            courtFilter.setValue(courts.contains(chosen) ? chosen : ALL_COURTS);

            applyFilter();
            table.refresh();
        } catch (SQLException e) {
            Ui.error(e);
        }
    }
}
