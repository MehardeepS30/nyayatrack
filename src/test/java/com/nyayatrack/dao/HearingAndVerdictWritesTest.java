package com.nyayatrack.dao;

import com.nyayatrack.exception.InvalidCaseException;
import com.nyayatrack.testsupport.TestDb;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Hearing and verdict changes made by CaseDao, checked by reading the tables directly.
 * Seed data: case 4 (CHC/2021/0561) is Pending, filed 2021-05-30, with hearings 8 and 9 (both Adjourned);
 * case 3 (CDC/2018/0089) is Closed with 2 hearings; CASE_DELAYS has 11 rows; reason 1 = Lawyer absent.
 */
class HearingAndVerdictWritesTest {

    private final CaseDao dao = new CaseDao();

    @BeforeEach
    void freshDatabase() {
        TestDb.reset();
    }

    /** Schedules a hearing for case 4 and returns its hearing_id. */
    private int scheduleForCase4(LocalDate date) throws Exception {
        dao.scheduleHearing(4, date);
        return Integer.parseInt(TestDb.rows(
                "SELECT hearing_id FROM hearings WHERE case_id = 4 AND hearing_date = ?", java.sql.Date.valueOf(date))
                .get(0));
    }

    private static String hearing(int id) {
        return TestDb.rows("SELECT TO_CHAR(hearing_date, 'YYYY-MM-DD'), hearing_status, "
                + "NVL(TO_CHAR(next_hearing_date, 'YYYY-MM-DD'), '-') FROM hearings WHERE hearing_id = ?", id).get(0);
    }

    private static String caseStatus(int caseId) {
        return TestDb.rows("SELECT case_status FROM cases WHERE case_id = ?", caseId).get(0);
    }

    // ------------------------------------------------------------------ scheduling and completing

    // breaks if a hearing is stored with the wrong case, date or status
    @Test
    void schedulingStoresAScheduledHearingOnThatDate() throws Exception {
        int id = scheduleForCase4(LocalDate.of(2027, 1, 15));
        assertEquals("2027-01-15|Scheduled|-", hearing(id));
        assertEquals(3, TestDb.count("SELECT COUNT(*) FROM hearings WHERE case_id = 4"));
    }

    // breaks if a closed case can still get new hearings
    @Test
    void schedulingOnAClosedCaseIsRefused() {
        assertThrows(InvalidCaseException.class, () -> dao.scheduleHearing(3, LocalDate.of(2027, 1, 15)));
        assertEquals(2, TestDb.count("SELECT COUNT(*) FROM hearings WHERE case_id = 3"));
    }

    // breaks if completing does not store the new status
    @Test
    void completingStoresCompletedStatus() throws Exception {
        int id = scheduleForCase4(LocalDate.of(2027, 1, 15));
        dao.completeHearing(id);
        assertEquals("2027-01-15|Completed|-", hearing(id));
    }

    // breaks if an already adjourned (or completed) hearing can be marked Completed
    @Test
    void completingAHearingThatIsNotScheduledIsRefused() {
        assertThrows(InvalidCaseException.class, () -> dao.completeHearing(8));
        assertEquals("2021-08-20|Adjourned|2022-03-10", hearing(8));
    }

    // ------------------------------------------------------------------ adjourning

    // breaks if the delay row stores the wrong days or reason (Jan 15 -> Mar 1 2027 = 31 + 14 = 45 days),
    // the hearing is not marked Adjourned, or the new hearing is not created
    @Test
    void adjourningStoresTheDelayAndTheNextHearing() throws Exception {
        int id = scheduleForCase4(LocalDate.of(2027, 1, 15));
        long days = dao.adjournHearing(id, LocalDate.of(2027, 3, 1), 1);

        assertEquals(45, days);
        assertEquals(List.of("1|45"), TestDb.rows("SELECT reason_id, delay_days FROM case_delays WHERE hearing_id = ?", id));
        assertEquals("2027-01-15|Adjourned|2027-03-01", hearing(id));
        assertEquals(List.of("Scheduled"), TestDb.rows(
                "SELECT hearing_status FROM hearings WHERE case_id = 4 AND hearing_date = DATE '2027-03-01'"));
        assertEquals("Active", caseStatus(4)); // trigger trg_validate_and_activate_case
    }

    // breaks if a hearing can be "adjourned" to the same day (0 delay days) or an earlier day
    @Test
    void adjourningToTheSameOrAnEarlierDayIsRefusedAndChangesNothing() throws Exception {
        int id = scheduleForCase4(LocalDate.of(2027, 1, 15));
        assertThrows(InvalidCaseException.class, () -> dao.adjournHearing(id, LocalDate.of(2027, 1, 15), 1));
        assertThrows(InvalidCaseException.class, () -> dao.adjournHearing(id, LocalDate.of(2027, 1, 10), 1));
        assertEquals("2027-01-15|Scheduled|-", hearing(id));
        assertEquals(11, TestDb.count("SELECT COUNT(*) FROM case_delays"));
        assertEquals(3, TestDb.count("SELECT COUNT(*) FROM hearings WHERE case_id = 4"));
        assertEquals("Pending", caseStatus(4));
    }

    // breaks if an already adjourned hearing can be adjourned again (a second delay row)
    @Test
    void adjourningAHearingThatIsNotScheduledIsRefused() {
        assertThrows(InvalidCaseException.class, () -> dao.adjournHearing(9, LocalDate.of(2027, 3, 1), 1));
        assertEquals(11, TestDb.count("SELECT COUNT(*) FROM case_delays"));
        assertEquals("2022-03-10|Adjourned|2022-11-05", hearing(9));
    }

    // breaks if a failure part-way through leaves a half-done adjournment: the hearing is updated first,
    // then the delay row fails (reason 999 does not exist), so the hearing must go back to Scheduled
    @Test
    void failurePartWayThroughAnAdjournmentIsUndone() throws Exception {
        int id = scheduleForCase4(LocalDate.of(2027, 1, 15));
        assertThrows(Exception.class, () -> dao.adjournHearing(id, LocalDate.of(2027, 3, 1), 999));
        assertEquals("2027-01-15|Scheduled|-", hearing(id));
        assertEquals(3, TestDb.count("SELECT COUNT(*) FROM hearings WHERE case_id = 4"));
        assertEquals(11, TestDb.count("SELECT COUNT(*) FROM case_delays"));
    }

    // ------------------------------------------------------------------ verdicts

    // breaks if the verdict row stores the wrong date or type, or the case is not closed
    @Test
    void verdictStoresItsDateAndTypeAndClosesTheCase() throws Exception {
        dao.recordVerdict(4, LocalDate.of(2026, 11, 1), "Settled");
        assertEquals(List.of("2026-11-01|Settled"), TestDb.rows(
                "SELECT TO_CHAR(verdict_date, 'YYYY-MM-DD'), verdict_type FROM verdicts WHERE case_id = 4"));
        assertEquals("Closed", caseStatus(4));
    }

    // breaks if a verdict dated before the filing date (2021-05-30) is accepted
    @Test
    void verdictDatedBeforeFilingIsRefusedAndTheCaseStaysOpen() {
        assertThrows(InvalidCaseException.class, () -> dao.recordVerdict(4, LocalDate.of(2021, 5, 29), "Settled"));
        assertEquals(0, TestDb.count("SELECT COUNT(*) FROM verdicts WHERE case_id = 4"));
        assertEquals("Pending", caseStatus(4));
    }

    // breaks if the boundary is off by one: a verdict on the filing day itself is allowed
    @Test
    void verdictOnTheFilingDayIsAllowed() throws Exception {
        dao.recordVerdict(4, LocalDate.of(2021, 5, 30), "Dismissed");
        assertEquals("Closed", caseStatus(4));
    }

    // breaks if a closed case can get a second verdict
    @Test
    void verdictOnAClosedCaseIsRefused() {
        int before = TestDb.count("SELECT COUNT(*) FROM verdicts");
        assertThrows(InvalidCaseException.class, () -> dao.recordVerdict(3, LocalDate.of(2026, 11, 1), "Allowed"));
        assertEquals(before, TestDb.count("SELECT COUNT(*) FROM verdicts"));
    }
}
