package com.nyayatrack.ui;

import com.nyayatrack.dao.CaseDao;
import com.nyayatrack.exception.InvalidCaseException;
import com.nyayatrack.model.CaseRecord;
import com.nyayatrack.model.DelayReason;
import com.nyayatrack.model.Hearing;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Hearing management page: pick a case and see its hearings, then
 * schedule a new hearing, adjourn or complete the selected one, or record the verdict (closes the case).
 */
public class HearingsView implements View {

    private final CaseDao caseDao;

    private final ComboBox<CaseRecord> caseBox = new ComboBox<>();
    private final Label caseHeading = Ui.text("", "case-heading");
    private final HBox caseMeta = new HBox(10);
    private final TableView<Hearing> table = new TableView<>();

    private final DatePicker scheduleDate = new DatePicker(LocalDate.now().plusDays(7));
    private final DatePicker newDate = new DatePicker(LocalDate.now().plusDays(30));
    private final ComboBox<DelayReason> reason = new ComboBox<>();
    private final DatePicker verdictDate = new DatePicker(LocalDate.now());
    private final ComboBox<String> verdictType = new ComboBox<>(FXCollections.observableArrayList(
            "Allowed", "Dismissed", "Settled", "Conviction", "Acquittal"));

    /** Set by select() when another page opens a case here; applied on the next refresh(). */
    private Integer wantedCaseId;

    private final VBox root = new VBox(24);

    public HearingsView(CaseDao caseDao) {
        this.caseDao = caseDao;
        build();
    }

    private void build() {
        // ---- case picker: shows "CHC/2021/0561  ·  Pending"
        caseBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(CaseRecord c) {
                return c == null ? "" : c.number() + "  ·  " + c.status();
            }

            @Override
            public CaseRecord fromString(String text) {
                return null;
            }
        });
        caseBox.setPromptText("Choose a case");
        caseBox.setPrefWidth(300);
        caseBox.valueProperty().addListener((o, a, b) -> loadHearings());
        HBox picker = new HBox(12, caseBox, Ui.button("View hearings", this::loadHearings));
        picker.setAlignment(Pos.CENTER_LEFT);

        // ---- hearings of the chosen case
        table.getColumns().addAll(List.<TableColumn<Hearing, ?>>of(
                Ui.<Hearing>column("Hearing date", Hearing::hearingDate),
                Ui.<Hearing>nodeColumn("Status", h -> Ui.pill(h.status())),
                Ui.<Hearing>column("Next hearing", h -> h.nextHearingDate() == null ? "—" : h.nextHearingDate())));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(Ui.text("No hearings recorded for this case yet.", "subtle"));
        Ui.autoHeight(table);
        caseMeta.setAlignment(Pos.CENTER_LEFT);

        VBox caseCard = Ui.card(
                new VBox(8, caseHeading, caseMeta),
                table,
                Ui.text("Select a hearing row to adjourn it or mark it completed.", "subtle"));

        // ---- the three action cards
        reason.setPromptText("Choose a delay reason");
        verdictType.setPromptText("Choose verdict");
        VBox scheduleCard = Ui.card(
                Ui.cardTitle("Schedule hearing"),
                Ui.field("Hearing date", scheduleDate),
                Ui.button("Schedule hearing", this::scheduleHearing));
        VBox adjournCard = Ui.card(
                Ui.cardTitle("Adjourn or complete"),
                Ui.field("Move selected hearing to", newDate),
                Ui.field("Delay reason", reason),
                new HBox(10,
                        Ui.button("Adjourn hearing", this::adjournHearing),
                        Ui.secondaryButton("Mark completed", this::completeHearing)));
        VBox verdictCard = Ui.card(
                Ui.cardTitle("Record verdict"),
                Ui.field("Verdict date", verdictDate),
                Ui.field("Verdict type", verdictType),
                Ui.button("Save verdict and close case", this::recordVerdict));
        HBox actionCards = new HBox(18, scheduleCard, adjournCard, verdictCard);
        for (VBox card : List.of(scheduleCard, adjournCard, verdictCard)) {
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setPrefWidth(0); // equal thirds
            card.setMaxWidth(Double.MAX_VALUE);
        }

        root.getStyleClass().add("page");
        root.getChildren().addAll(
                new VBox(14, Ui.pageTitle("Hearing management"), Ui.rule()),
                Ui.field("Select case", picker),
                caseCard,
                actionCards);
    }

    /** Called by App before showing this page, so the given case is selected. */
    public void select(int caseId) {
        wantedCaseId = caseId;
    }

    private void loadHearings() {
        CaseRecord c = caseBox.getValue();
        if (c == null) {
            caseHeading.setText("No case selected");
            caseMeta.getChildren().setAll(Ui.text("Choose a case above to see its hearings.", "subtle"));
            table.getItems().clear();
            return;
        }
        caseHeading.setText(c.number());
        caseMeta.getChildren().setAll(
                Ui.pill(c.status()),
                Ui.text(c.type() + "  ·  " + c.courtName() + "  ·  " + c.judgeName(), "subtle"));
        try {
            table.getItems().setAll(caseDao.findHearings(c.id()));
        } catch (SQLException e) {
            Ui.error(e);
        }
    }

    private CaseRecord selectedCase() throws InvalidCaseException {
        if (caseBox.getValue() == null) {
            throw new InvalidCaseException("Choose a case first.");
        }
        return caseBox.getValue();
    }

    private Hearing selectedHearing() throws InvalidCaseException {
        Hearing h = table.getSelectionModel().getSelectedItem();
        if (h == null) {
            throw new InvalidCaseException("Select a hearing in the table first.");
        }
        return h;
    }

    private void scheduleHearing() {
        try {
            CaseRecord c = selectedCase();
            if (scheduleDate.getValue() == null) {
                throw new InvalidCaseException("Choose the hearing date.");
            }
            caseDao.scheduleHearing(c.id(), scheduleDate.getValue());
            Ui.info("Hearing for " + c.number() + " scheduled on " + scheduleDate.getValue() + ".");
            loadHearings();
        } catch (InvalidCaseException | SQLException e) {
            Ui.error(e);
        }
    }

    private void completeHearing() {
        try {
            Hearing h = selectedHearing();
            caseDao.completeHearing(h.id());
            Ui.info("Hearing of " + h.hearingDate() + " marked Completed.");
            loadHearings();
        } catch (InvalidCaseException | SQLException e) {
            Ui.error(e);
        }
    }

    private void adjournHearing() {
        try {
            Hearing h = selectedHearing();
            if (reason.getValue() == null || newDate.getValue() == null) {
                throw new InvalidCaseException("Choose the new date and a delay reason.");
            }
            long days = caseDao.adjournHearing(h.id(), newDate.getValue(), reason.getValue().id());
            Ui.info("Hearing adjourned: " + days + " delay days recorded and a new hearing scheduled.");
            refresh(); // the case may have changed from Pending to Active (Oracle trigger)
        } catch (InvalidCaseException | SQLException e) {
            Ui.error(e);
        }
    }

    private void recordVerdict() {
        try {
            CaseRecord c = selectedCase();
            if (verdictType.getValue() == null || verdictDate.getValue() == null) {
                throw new InvalidCaseException("Choose a verdict date and type.");
            }
            caseDao.recordVerdict(c.id(), verdictDate.getValue(), verdictType.getValue());
            Ui.info("Verdict recorded. " + c.number() + " is now Closed.");
            refresh();
        } catch (InvalidCaseException | SQLException e) {
            Ui.error(e);
        }
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void refresh() {
        try {
            Integer keepId = wantedCaseId != null ? wantedCaseId
                    : caseBox.getValue() == null ? null : caseBox.getValue().id();
            wantedCaseId = null;

            List<CaseRecord> cases = caseDao.findAllCases();
            caseBox.getItems().setAll(cases);
            // keep the same case selected; otherwise start with the first open case
            CaseRecord pick = cases.stream().filter(c -> keepId != null && c.id() == keepId).findFirst()
                    .orElse(cases.stream().filter(CaseRecord::isOpen).findFirst()
                            .orElse(cases.isEmpty() ? null : cases.get(0)));
            caseBox.setValue(pick);
            reason.getItems().setAll(caseDao.findDelayReasons());
            loadHearings();
        } catch (SQLException e) {
            Ui.error(e);
        }
    }
}
