package com.nyayatrack.ui;

import com.nyayatrack.dao.CaseDao;
import com.nyayatrack.model.CaseRecord;
import com.nyayatrack.model.DelayReason;
import com.nyayatrack.model.Hearing;
import com.nyayatrack.testsupport.Find;
import com.nyayatrack.testsupport.Fx;
import com.nyayatrack.testsupport.TestDb;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hearing management against the seed data. Case 4 is CHC/2021/0561 (Pending) with two adjourned hearings:
 * 2021-08-20 -> 2022-03-10 and 2022-03-10 -> 2022-11-05. These tests change data, so each starts fresh.
 */
class HearingsViewTest {

    private static final int CHC_2021_0561 = 4;

    private HearingsView view;
    private StackPane screen;

    @BeforeEach
    void openHearings() {
        TestDb.reset();
        screen = Fx.call(() -> {
            view = new HearingsView(new CaseDao());
            return Fx.mount(view.getView());
        });
    }

    /** Opens the page the way App does: optionally pre-selects a case, then refreshes. */
    private void open(Integer caseId) {
        Fx.run(() -> {
            if (caseId != null) {
                view.select(caseId);
            }
            view.refresh();
            Fx.layout(screen);
        });
    }

    @SuppressWarnings("unchecked")
    private TableView<Hearing> table() {
        return Find.one(screen, TableView.class, t -> true);
    }

    /** Each hearing as "date status next", next shown as "-" when empty (call on the FX thread). */
    private List<String> rows() {
        return table().getItems().stream()
                .map(h -> h.hearingDate() + " " + h.status() + " "
                        + (h.nextHearingDate() == null ? "-" : h.nextHearingDate()))
                .toList();
    }

    private String chosenCase() {
        @SuppressWarnings("unchecked")
        ComboBox<CaseRecord> box = (ComboBox<CaseRecord>) Find.field(screen, "Select case").lookup(".combo-box");
        return box.getValue() == null ? null : box.getValue().number();
    }

    /** The status pill shown under the case heading. */
    private String casePill() {
        HBox meta = (HBox) Find.one(screen, Label.class, l -> l.getStyleClass().contains("case-heading"))
                .getParent().getChildrenUnmodifiable().get(1);
        return ((Label) meta.getChildren().get(0)).getText();
    }

    private boolean hasErrorToast() {
        return !Find.all(screen, Parent.class, p -> p.getStyleClass().contains("toast-error")).isEmpty();
    }

    private void schedule(LocalDate date) {
        ((DatePicker) Find.field(screen, "Hearing date")).setValue(date);
        Find.buttons(screen, "Schedule hearing").get(0).fire();
    }

    private void selectHearingOn(LocalDate date) {
        Hearing h = table().getItems().stream().filter(x -> x.hearingDate().equals(date)).findFirst().orElseThrow();
        table().getSelectionModel().select(h);
    }

    private static String statusInDatabase(int caseId) throws Exception {
        return new CaseDao().findAllCases().stream().filter(c -> c.id() == caseId).findFirst().orElseThrow().status();
    }

    // breaks if the page opens with no case chosen (an empty page) or loads the wrong case's hearings
    @Test
    void opensOnTheFirstOpenCaseWithItsHearings() {
        open(null);
        Fx.run(() -> {
            assertEquals("DHC/2019/0112", chosenCase());
            assertEquals(List.of("DHC/2019/0112"), Find.texts(screen, "case-heading"));
            assertEquals(List.of(
                    "2019-06-10 Adjourned 2019-09-15",
                    "2019-09-15 Adjourned 2020-01-20",
                    "2020-01-20 Adjourned 2020-07-08"), rows());
        });
    }

    // breaks if a case opened from another page (Dashboard, Case register) is ignored
    @Test
    void opensTheCaseAnotherPageAskedFor() {
        open(CHC_2021_0561);
        Fx.run(() -> {
            assertEquals("CHC/2021/0561", chosenCase());
            assertEquals("Pending", casePill());
            assertEquals(List.of("2021-08-20 Adjourned 2022-03-10", "2022-03-10 Adjourned 2022-11-05"), rows());
        });
    }

    // breaks if reloading the page jumps back to another case, losing the user's choice
    @Test
    void keepsTheChosenCaseWhenThePageReloads() {
        open(CHC_2021_0561);
        open(null);
        Fx.run(() -> assertEquals("CHC/2021/0561", chosenCase()));
    }

    // breaks if scheduling does not save a Scheduled hearing on the chosen date, or the table is not reloaded
    @Test
    void schedulingAddsAScheduledHearing() {
        open(CHC_2021_0561);
        Fx.run(() -> {
            schedule(LocalDate.of(2027, 1, 15));
            assertEquals("2027-01-15 Scheduled -", rows().get(rows().size() - 1));
            assertTrue(Find.toasts(screen).get(0).contains("2027-01-15"), Find.toasts(screen).toString());
        });
    }

    // breaks if the delay is counted wrongly (Jan 15 -> Mar 1 2027 is 31 + 14 = 45 days), the next hearing
    // is not created, or the page keeps showing the old status after the trigger makes the case Active
    @Test
    void adjourningRecordsTheDelayAndSchedulesTheNewDate() throws Exception {
        open(CHC_2021_0561);
        Fx.run(() -> {
            schedule(LocalDate.of(2027, 1, 15));
            selectHearingOn(LocalDate.of(2027, 1, 15));
            ((DatePicker) Find.field(screen, "Move selected hearing to")).setValue(LocalDate.of(2027, 3, 1));
            @SuppressWarnings("unchecked")
            ComboBox<DelayReason> reason = (ComboBox<DelayReason>) Find.field(screen, "Delay reason");
            reason.setValue(reason.getItems().stream()
                    .filter(r -> r.description().equals("Lawyer absent")).findFirst().orElseThrow());
            Find.buttons(screen, "Adjourn hearing").get(0).fire();

            assertTrue(Find.toasts(screen).get(1).contains("45 delay days"), Find.toasts(screen).toString());
            assertTrue(rows().contains("2027-01-15 Adjourned 2027-03-01"), rows().toString());
            assertTrue(rows().contains("2027-03-01 Scheduled -"), rows().toString());
            assertEquals("Active", casePill());
        });
        assertEquals("Active", statusInDatabase(CHC_2021_0561));
    }

    // breaks if "Mark completed" does not change the selected hearing
    @Test
    void completingMarksTheSelectedHearingCompleted() {
        open(CHC_2021_0561);
        Fx.run(() -> {
            schedule(LocalDate.of(2027, 1, 15));
            selectHearingOn(LocalDate.of(2027, 1, 15));
            Find.buttons(screen, "Mark completed").get(0).fire();
            assertEquals("2027-01-15 Completed -", rows().get(rows().size() - 1));
        });
    }

    // breaks if adjourning with no hearing selected crashes, fails silently, or changes data
    @Test
    void adjourningWithoutChoosingAHearingShowsAnErrorAndChangesNothing() {
        open(CHC_2021_0561);
        Fx.run(() -> {
            @SuppressWarnings("unchecked")
            ComboBox<DelayReason> reason = (ComboBox<DelayReason>) Find.field(screen, "Delay reason");
            reason.setValue(reason.getItems().get(0));
            Find.buttons(screen, "Adjourn hearing").get(0).fire();
            assertTrue(hasErrorToast());
            assertEquals(2, rows().size());
        });
        // and nothing was written: still 2 hearings for the case and the 11 seed delay rows
        assertEquals(2, TestDb.count("SELECT COUNT(*) FROM hearings WHERE case_id = ?", CHC_2021_0561));
        assertEquals(11, TestDb.count("SELECT COUNT(*) FROM case_delays"));
    }

    // breaks if the verdict does not close the case, or the page still shows it as open
    @Test
    void recordingAVerdictClosesTheCase() throws Exception {
        open(CHC_2021_0561);
        Fx.run(() -> {
            ((DatePicker) Find.field(screen, "Verdict date")).setValue(LocalDate.of(2026, 11, 1));
            @SuppressWarnings("unchecked")
            ComboBox<String> type = (ComboBox<String>) Find.field(screen, "Verdict type");
            type.setValue("Settled");
            Find.buttons(screen, "Save verdict and close case").get(0).fire();
            assertFalse(hasErrorToast(), Find.toasts(screen).toString());
            assertEquals("Closed", casePill());
        });
        assertEquals("Closed", statusInDatabase(CHC_2021_0561));
    }

    // breaks if a verdict without a type is saved
    @Test
    void verdictWithoutATypeIsRefused() throws Exception {
        open(CHC_2021_0561);
        Fx.run(() -> {
            Find.buttons(screen, "Save verdict and close case").get(0).fire();
            assertTrue(hasErrorToast());
        });
        assertEquals("Pending", statusInDatabase(CHC_2021_0561));
    }
}
