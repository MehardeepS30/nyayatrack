package com.nyayatrack.ui;

import com.nyayatrack.dao.CaseDao;
import com.nyayatrack.model.CaseRecord;
import com.nyayatrack.model.Court;
import com.nyayatrack.model.Judge;
import com.nyayatrack.model.Litigant;
import com.nyayatrack.service.CaseService;
import com.nyayatrack.service.PriorityService;
import com.nyayatrack.testsupport.Find;
import com.nyayatrack.testsupport.Fx;
import com.nyayatrack.testsupport.RecordingNavigator;
import com.nyayatrack.testsupport.TestDb;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Case register page against the seed data (8 cases). Some tests register a case, so each starts fresh. */
class CasesViewTest {

    private RecordingNavigator nav;
    private CasesView view;
    private StackPane screen;

    @BeforeEach
    void openCaseRegister() {
        TestDb.reset();
        nav = new RecordingNavigator();
        screen = Fx.call(() -> {
            CaseDao dao = new CaseDao();
            view = new CasesView(dao, new CaseService(dao), new PriorityService(), nav);
            StackPane holder = Fx.mount(view.getView());
            view.refresh();
            Fx.layout(holder);
            return holder;
        });
    }

    @SuppressWarnings("unchecked")
    private TableView<CaseRecord> table() {
        return Find.one(screen, TableView.class, t -> true);
    }

    /** Case numbers currently shown in the table (call on the FX thread). */
    private Set<String> shown() {
        return table().getItems().stream().map(CaseRecord::number).collect(Collectors.toSet());
    }

    private String countText() {
        return Find.one(screen, Label.class, l -> l.getText() != null && l.getText().startsWith("Showing")).getText();
    }

    @SuppressWarnings("unchecked")
    private <T> ComboBox<T> combo(Parent root, String caption) {
        return (ComboBox<T>) Find.field(root, caption);
    }

    // breaks if the table misses cases or the count line is wrong
    @Test
    void listsEveryCaseWithACount() {
        Fx.run(() -> {
            assertEquals(Set.of("DHC/2019/0112", "MSC/2020/0347", "CDC/2018/0089", "CHC/2021/0561",
                    "PHC/2022/0203", "DHC/2017/0445", "MSC/2023/0712", "PHC/2016/0031"), shown());
            assertEquals("Showing 8 of 8 cases", countText());
        });
    }

    // breaks if a dashboard case-type link shows the wrong cases or keeps an old status filter
    @Test
    void filterByTypeShowsOnlyThatTypeAndClearsOtherFilters() {
        Fx.run(() -> {
            combo(screen, "Statuses").setValue("Closed");
            view.filterByType("Criminal");
            assertEquals(Set.of("MSC/2020/0347", "PHC/2022/0203", "PHC/2016/0031"), shown());
            assertEquals("Showing 3 of 8 cases", countText());
        });
    }

    // breaks if the status filter compares the wrong field
    @Test
    void statusFilterShowsOnlyThatStatus() {
        Fx.run(() -> {
            combo(screen, "Statuses").setValue("Closed");
            assertEquals(Set.of("CDC/2018/0089", "DHC/2017/0445", "PHC/2016/0031"), shown());
        });
    }

    // breaks if the court list misses a court or the court filter does not filter
    @Test
    void courtFilterOffersEveryCourtAndFiltersByIt() {
        Fx.run(() -> {
            ComboBox<String> court = combo(screen, "Court");
            assertEquals(List.of("All courts", "Calcutta High Court", "Chennai District Court", "Delhi High Court",
                    "Mumbai Sessions Court", "Patiala House Court"), court.getItems());
            court.setValue("Patiala House Court");
            assertEquals(Set.of("PHC/2022/0203", "PHC/2016/0031"), shown());
        });
    }

    // breaks if search ignores the judge or court, or is case-sensitive
    @Test
    void searchMatchesCaseNumberCourtOrJudgeIgnoringCapitals() {
        Fx.run(() -> {
            TextField search = Find.field(screen, "Case number");
            search.setText("menon");
            assertEquals(Set.of("MSC/2020/0347", "MSC/2023/0712"), shown());
            search.setText("CHENNAI");
            assertEquals(Set.of("CDC/2018/0089"), shown());
            search.setText("dhc/2019");
            assertEquals(Set.of("DHC/2019/0112"), shown());
        });
    }

    // breaks if one filter replaces another instead of combining with it
    @Test
    void filtersCombine() {
        Fx.run(() -> {
            combo(screen, "Types").setValue("Criminal");
            combo(screen, "Statuses").setValue("Active");
            assertEquals(Set.of("MSC/2020/0347", "PHC/2022/0203"), shown());
            assertEquals("Showing 2 of 8 cases", countText());
        });
    }

    // breaks if closed cases get a priority, or open cases lose theirs
    @Test
    void priorityColumnRatesOpenCasesAndShowsADashForClosedOnes() {
        Fx.run(() -> {
            assertEquals(5, Find.all(table(), Label.class, l -> "HIGH".equals(l.getText())).size());
            assertEquals(3, Find.all(table(), Label.class, l -> "—".equals(l.getText())).size());
        });
    }

    // breaks if a case number opens the wrong case, or the directory link goes elsewhere
    @Test
    void linksOpenTheCaseOrTheDirectory() {
        Fx.run(() -> {
            Find.one(screen, Hyperlink.class, h -> "MSC/2023/0712".equals(h.getText())).fire();
            Find.button(screen, "Court and people directory").fire();
        });
        assertEquals(List.of("openCase 7", "show Directory"), nav.calls);
    }

    /** Opens the form with the page's "Register case" button and returns it. */
    private Parent openForm() {
        Find.buttons(screen, "Register case").get(0).fire();
        Parent form = Find.modal(screen);
        assertNotNull(form, "the Register case form should open");
        return form;
    }

    private static <T> T pick(ComboBox<T> box, String text) {
        Optional<T> item = box.getItems().stream().filter(i -> i.toString().startsWith(text)).findFirst();
        box.setValue(item.orElseThrow(() -> new AssertionError("no option " + text + " in " + box.getItems())));
        return item.get();
    }

    private void fillValidForm(Parent form, String caseNumber) {
        ((TextField) Find.field(form, "Case number")).setText(caseNumber);
        combo(form, "Case type").setValue("Civil");
        pick(this.<Court>combo(form, "Court"), "Delhi High Court");
        pick(this.<Judge>combo(form, "Judge"), "Justice R.K. Sharma");
        pick(this.<Litigant>combo(form, "Petitioner"), "Ramesh Gupta");
        pick(this.<Litigant>combo(form, "Respondent"), "State of Delhi");
    }

    // breaks if changing the court keeps the old judges, or offers retired judges / judges of other courts
    @Test
    void choosingACourtOffersOnlyItsActiveJudges() {
        Fx.run(() -> {
            Parent form = openForm();
            ComboBox<Judge> judge = combo(form, "Judge");
            pick(this.<Court>combo(form, "Court"), "Mumbai Sessions Court");
            // court 2 has Justice Priya Menon (Active) and Justice Leela Nair (Retired)
            assertEquals(List.of("Justice Priya Menon"), judge.getItems().stream().map(Judge::getName).toList());
            pick(this.<Court>combo(form, "Court"), "Delhi High Court");
            assertEquals(Set.of("Justice R.K. Sharma", "Justice M.K. Verma"),
                    judge.getItems().stream().map(Judge::getName).collect(Collectors.toSet()));
        });
    }

    // breaks if the form does not save, the case number is not cleaned up, or the list is not refreshed
    @Test
    void registeringACaseSavesItAndListsIt() throws Exception {
        Fx.run(() -> {
            Parent form = openForm();
            fillValidForm(form, " tst/2026/0001 ");
            Find.buttons(form, "Register case").get(0).fire();

            assertNull(Find.modal(screen), "form should close after saving");
            assertTrue(shown().contains("TST/2026/0001"), shown().toString());
            assertEquals("Showing 9 of 9 cases", countText());
            assertTrue(Find.toasts(screen).get(0).contains("TST/2026/0001"), Find.toasts(screen).toString());
        });
        CaseRecord saved = new CaseDao().findAllCases().stream()
                .filter(c -> c.number().equals("TST/2026/0001")).findFirst().orElseThrow();
        assertEquals(List.of("Civil", "Pending", "Delhi High Court", "Justice R.K. Sharma"),
                List.of(saved.type(), saved.status(), saved.courtName(), saved.judgeName()));
    }

    // breaks if an invalid form closes, hides the reason, or saves anyway
    @Test
    void invalidFormStaysOpenShowsWhyAndSavesNothing() throws Exception {
        Fx.run(() -> {
            Parent form = openForm();
            Find.buttons(form, "Register case").get(0).fire();
            assertNotNull(Find.modal(screen), "form should stay open");
            Label error = Find.one(form, Label.class, l -> l.getStyleClass().contains("form-error"));
            assertFalse(error.getText().isBlank());
        });
        assertEquals(8, new CaseDao().findAllCases().size());
    }

    // breaks if the page under the form is not told about the new case (App refreshes it with this callback)
    @Test
    void afterSaveCallbackRunsOnceWhenTheCaseIsSaved() {
        AtomicInteger calls = new AtomicInteger();
        Fx.run(() -> {
            view.openRegisterForm(calls::incrementAndGet);
            Parent form = Find.modal(screen);
            fillValidForm(form, "TST/2026/0002");
            Button save = Find.buttons(form, "Register case").get(0);
            save.fire();
        });
        assertEquals(1, calls.get());
    }
}
