package com.nyayatrack.ui;

import com.nyayatrack.dao.CaseDao;
import com.nyayatrack.dao.ReportDao;
import com.nyayatrack.model.PriorityResult;
import com.nyayatrack.service.PriorityService;
import com.nyayatrack.testsupport.Find;
import com.nyayatrack.testsupport.Fx;
import com.nyayatrack.testsupport.RecordingNavigator;
import com.nyayatrack.testsupport.TestDb;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Dashboard against the seed data of db/Judiciary.sql. Expected values were worked out by hand from the
 * raw rows, e.g. recorded delay days = 97+127+169+132+189+97+203+239+195+197+222 = 1,867.
 */
class DashboardViewTest {

    private RecordingNavigator nav;
    private StackPane screen;

    @BeforeAll
    static void freshDatabase() {
        TestDb.reset();
    }

    @BeforeEach
    void openDashboard() {
        nav = new RecordingNavigator();
        screen = Fx.call(() -> {
            DashboardView view = new DashboardView(new CaseDao(), new ReportDao(), new PriorityService(), nav);
            StackPane holder = Fx.mount(view.getView());
            view.refresh();
            Fx.layout(holder);
            return holder;
        });
    }

    /** The review-queue caption without its letter spacing, e.g. "REVIEWQUEUE/1OF5". */
    private String queueCaption() {
        String caption = Find.all(screen, Label.class, l -> l.getStyleClass().contains("eyebrow")
                && l.getText().replace(" ", "").startsWith("REVIEWQUEUE")).get(0).getText();
        return caption.replace(" ", "").replace(" ", "");
    }

    // breaks if cases are counted per type wrongly, closed cases count as open, or delays are summed wrongly
    @Test
    void registryOverviewShowsTheTotalsOfTheRegistry() {
        Fx.run(() -> {
            assertEquals(List.of("8"), Find.texts(screen, "parch-big"));
            assertEquals(List.of("Civil", "Criminal", "Family", "Constitutional"), Find.texts(screen, "parch-row-name"));
            assertEquals(List.of("3", "3", "1", "1"), Find.texts(screen, "parch-row-count"));
            // open cases, high priority, recorded delay days
            assertEquals(List.of("5", "5", "1,867"), Find.texts(screen, "parch-mid"));
        });
    }

    // breaks if a status is miscounted in the legend or the ring's total
    @Test
    void caseStatusShowsPendingActiveClosedCounts() {
        Fx.run(() -> {
            assertEquals(List.of("3", "2", "3"), Find.texts(screen, "legend-count"));
            assertEquals(List.of("8"), Find.texts(screen, "donut-total"));
        });
    }

    // breaks if reasons are not sorted by how often they happen, or more than five are shown
    @Test
    void commonDelayReasonsShowsTheFiveMostFrequent() {
        Fx.run(() -> {
            assertEquals(List.of("Lawyer absent", "Document submission pending", "Witness not present",
                    "Evidence verification pending", "Judge on leave"), Find.texts(screen, "bar-name"));
            assertEquals(List.of("3", "2", "2", "1", "1"), Find.texts(screen, "bar-value"));
        });
    }

    // breaks if the review queue does not start at the highest-priority case (score 40 + 35 + 25 = 100)
    @Test
    void reviewQueueStartsWithTheHighestPriorityCase() {
        Fx.run(() -> {
            assertEquals(List.of("DHC/2019/0112"), Find.texts(screen, "queue-number"));
            assertEquals(List.of("Delhi High Court  ·  100/100 priority"), Find.texts(screen, "queue-meta"));
            assertEquals("REVIEWQUEUE/1OF5", queueCaption());
        });
    }

    // breaks if the arrows step the wrong way, or going back from the first case does not wrap to the last
    @Test
    void queueArrowsStepThroughOpenCasesAndWrapAround() {
        Fx.run(() -> {
            List<Button> arrows = Find.all(screen, Button.class, b -> b.getStyleClass().contains("square"));
            Button previous = arrows.get(0);
            Button next = arrows.get(1);

            next.fire();
            assertEquals(List.of("MSC/2020/0347"), Find.texts(screen, "queue-number"));
            assertEquals("REVIEWQUEUE/2OF5", queueCaption());

            previous.fire();
            previous.fire();
            assertEquals(List.of("MSC/2023/0712"), Find.texts(screen, "queue-number"));
            assertEquals("REVIEWQUEUE/5OF5", queueCaption());
        });
    }

    // breaks if clicking the case in the review queue opens the wrong case, or nothing
    @Test
    void clickingTheQueueCaseOpensItsHearings() {
        Fx.run(() -> Fx.click(Find.one(screen, Label.class, l -> l.getStyleClass().contains("queue-number"))));
        assertEquals(List.of("openCase 1"), nav.calls);
    }

    // breaks if a case-type row lists the wrong type
    @Test
    void clickingACaseTypeListsThoseCases() {
        Fx.run(() -> Fx.click(Find.one(screen, HBox.class, row -> row.getStyleClass().contains("parch-row")
                && Find.hasText(row, "Family"))));
        assertEquals(List.of("showCasesOfType Family"), nav.calls);
    }

    // breaks if closed cases enter the priority queue or the ranking order changes
    // (ties at 85 are broken by the older filing date)
    @Test
    void priorityQueueListsOnlyOpenCasesHighestScoreFirst() {
        List<String> numbers = Fx.call(() -> {
            @SuppressWarnings("unchecked")
            TableView<PriorityResult> table = Find.one(screen, TableView.class, t -> true);
            return table.getItems().stream().map(p -> p.caseRecord().number()).toList();
        });
        assertEquals(List.of("DHC/2019/0112", "MSC/2020/0347", "CHC/2021/0561", "PHC/2022/0203", "MSC/2023/0712"),
                numbers);
    }

    // breaks if a case number in the priority table opens a different case
    @Test
    void caseNumberInThePriorityTableOpensThatCase() {
        Fx.run(() -> Find.one(screen, Hyperlink.class, h -> "CHC/2021/0561".equals(h.getText())).fire());
        assertEquals(List.of("openCase 4"), nav.calls);
    }

    // breaks if a link on the dashboard leads to the wrong page
    @Test
    void linksLeadToTheirPages() {
        Fx.run(() -> {
            Find.button(screen, "Browse cases").fire();
            Find.button(screen, "Hearing docket").fire();
            Find.button(screen, "Judicial analytics").fire();
            Find.button(screen, "Open case register").fire();
            Find.button(screen, "Hearing management").fire();
        });
        assertEquals(List.of("show Cases", "show Hearings", "show Analytics", "show Cases", "show Hearings"),
                nav.calls);
    }
}
