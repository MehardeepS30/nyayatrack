package com.nyayatrack.dao;

import com.nyayatrack.exception.InvalidCaseException;
import com.nyayatrack.model.CaseRegistration;
import com.nyayatrack.model.Court;
import com.nyayatrack.model.Judge;
import com.nyayatrack.model.Lawyer;
import com.nyayatrack.model.Litigant;
import com.nyayatrack.service.CaseService;
import com.nyayatrack.testsupport.TestDb;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Registering a case through CaseService (the path the "Register case" form uses), checked by reading the
 * tables directly. Seed data: 8 cases, 16 CASE_LITIGANTS rows, 7 CASE_LAWYERS rows.
 * Litigants 1 Ramesh Gupta, 2 State of Delhi, 3 Anjali Sharma; lawyers 1-4; court 1 Delhi High Court with
 * Active judges 1 and 6; court 2 Mumbai Sessions Court with judge 2 (Active) and 7 (Retired).
 */
class RegisterCaseTest {

    private final CaseService service = new CaseService(new CaseDao());

    private static final Court DELHI = new Court(1, "Delhi High Court", "New Delhi");
    private static final Court MUMBAI = new Court(2, "Mumbai Sessions Court", "Mumbai");
    private static final Judge SHARMA = new Judge(1, "Justice R.K. Sharma", 1, "Active");
    private static final Judge MENON = new Judge(2, "Justice Priya Menon", 2, "Active");
    private static final Judge NAIR = new Judge(7, "Justice Leela Nair", 2, "Retired");
    private static final Litigant GUPTA = new Litigant(1, "Ramesh Gupta", "Individual");
    private static final Litigant STATE = new Litigant(2, "State of Delhi", "Government");
    private static final Lawyer KAPOOR = new Lawyer(1, "Adv. Rajiv Kapoor", "", "");
    private static final Lawyer IYER = new Lawyer(2, "Adv. Sneha Iyer", "", "");
    private static final Lawyer MEHTA = new Lawyer(3, "Adv. Arjun Mehta", "", "");

    @BeforeEach
    void freshDatabase() {
        TestDb.reset();
    }

    private static CaseRegistration form(String number, Court court, Judge judge, Litigant petitioner,
                                         Litigant respondent, Lawyer petitionerLawyer, Lawyer respondentLawyer) {
        return new CaseRegistration(number, "Civil", LocalDate.of(2026, 11, 1), court, judge,
                petitioner, respondent, petitionerLawyer, respondentLawyer);
    }

    /** Rows in the three tables a registration writes to, e.g. [8, 16, 7] for the seed data. */
    private static List<Integer> tableSizes() {
        return List.of(TestDb.count("SELECT COUNT(*) FROM cases"),
                TestDb.count("SELECT COUNT(*) FROM case_litigants"),
                TestDb.count("SELECT COUNT(*) FROM case_lawyers"));
    }

    // breaks if a party is not stored, or petitioner and respondent get each other's role
    @Test
    void storesBothPartiesWithTheirRoles() throws Exception {
        int id = service.register(form("TST/2026/0001", DELHI, SHARMA, GUPTA, STATE, null, null));
        assertEquals(List.of("1|Petitioner", "2|Respondent"),
                TestDb.rows("SELECT litigant_id, role FROM case_litigants WHERE case_id = ? ORDER BY role", id));
    }

    // breaks if a lawyer is stored on the wrong side or not at all
    @Test
    void storesEachChosenLawyerOnTheirSide() throws Exception {
        int id = service.register(form("TST/2026/0002", DELHI, SHARMA, GUPTA, STATE, KAPOOR, IYER));
        assertEquals(List.of("1|Petitioner", "2|Respondent"),
                TestDb.rows("SELECT lawyer_id, side FROM case_lawyers WHERE case_id = ? ORDER BY side", id));
    }

    // breaks if an empty lawyer choice stores a row, or one chosen lawyer is dropped
    @Test
    void storesOnlyTheLawyersThatWereChosen() throws Exception {
        int none = service.register(form("TST/2026/0003", DELHI, SHARMA, GUPTA, STATE, null, null));
        int one = service.register(form("TST/2026/0004", DELHI, SHARMA, GUPTA, STATE, null, MEHTA));
        assertEquals(List.of(), TestDb.rows("SELECT lawyer_id FROM case_lawyers WHERE case_id = ?", none));
        assertEquals(List.of("3|Respondent"),
                TestDb.rows("SELECT lawyer_id, side FROM case_lawyers WHERE case_id = ?", one));
    }

    // breaks if the case row itself is stored with the wrong values (number cleaned up, status Pending)
    @Test
    void storesTheCaseAsPendingWithACleanedUpNumber() throws Exception {
        int id = service.register(form("  tst/2026/0005 ", MUMBAI, MENON, GUPTA, STATE, null, null));
        assertEquals(List.of("TST/2026/0005|Civil|2026-11-01|2|2|Pending"), TestDb.rows(
                "SELECT case_number, case_type, TO_CHAR(filing_date, 'YYYY-MM-DD'), court_id, judge_id, case_status "
                        + "FROM cases WHERE case_id = ?", id));
    }

    // breaks if a second case with an existing number is saved, or the user is not told why
    @Test
    void duplicateCaseNumberIsRefusedAndNothingIsSaved() {
        InvalidCaseException e = assertThrows(InvalidCaseException.class,
                () -> service.register(form("DHC/2019/0112", DELHI, SHARMA, GUPTA, STATE, KAPOOR, IYER)));
        assertTrue(e.getMessage().contains("DHC/2019/0112") && e.getMessage().contains("already exists"),
                e.getMessage());
        assertEquals(List.of(8, 16, 7), tableSizes());
    }

    // breaks if a failure part-way through leaves a half-saved case: here the case row and the petitioner
    // are written, then the respondent (a litigant that does not exist) fails, so all of it must be undone
    @Test
    void failurePartWayThroughLeavesNothingHalfSaved() {
        Litigant missing = new Litigant(9999, "Nobody", "Individual");
        assertThrows(Exception.class,
                () -> service.register(form("TST/2026/0006", DELHI, SHARMA, GUPTA, missing, KAPOOR, null)));
        assertEquals(0, TestDb.count("SELECT COUNT(*) FROM cases WHERE case_number = 'TST/2026/0006'"));
        assertEquals(List.of(8, 16, 7), tableSizes());
    }

    // breaks if a missing person (e.g. deleted while the form was open) is reported as a duplicate case number
    @Test
    void missingPersonIsReportedAsMissingNotAsADuplicateNumber() {
        Litigant missing = new Litigant(9999, "Nobody", "Individual");
        InvalidCaseException e = assertThrows(InvalidCaseException.class,
                () -> service.register(form("TST/2026/0011", DELHI, SHARMA, GUPTA, missing, null, null)));
        assertFalse(e.getMessage().contains("Case number TST/2026/0011 already exists"), e.getMessage());
        assertTrue(e.getMessage().contains("no longer exists"), e.getMessage());
    }

    // breaks if any other broken database rule is reported as a duplicate case number. Here the same litigant
    // is added twice to one case, straight through CaseDao (CaseService would normally stop this earlier).
    // Oracle's own message may say "row ... already exists" about CASE_LITIGANTS; that is accurate.
    @Test
    void otherDatabaseRuleFailuresAreNotReportedAsADuplicateNumber() {
        Exception e = assertThrows(Exception.class, () -> new CaseDao().registerCase(
                form("TST/2026/0012", DELHI, SHARMA, GUPTA, GUPTA, null, null)));
        assertFalse(e.getMessage().contains("Case number TST/2026/0012 already exists"), e.getMessage());
        assertEquals(List.of(8, 16, 7), tableSizes());
    }

    // breaks if the same person may be both petitioner and respondent, or the user is told the wrong reason
    // (without CaseService's check the database still refuses, but says "Case number ... already exists")
    @Test
    void samePersonOnBothSidesIsRefusedWithTheRealReason() {
        InvalidCaseException e = assertThrows(InvalidCaseException.class,
                () -> service.register(form("TST/2026/0007", DELHI, SHARMA, GUPTA, GUPTA, null, null)));
        assertTrue(e.getMessage().contains("litigant"), e.getMessage());
        assertEquals(List.of(8, 16, 7), tableSizes());
    }

    // breaks if the same lawyer may represent both sides, or the user is told the wrong reason
    @Test
    void sameLawyerOnBothSidesIsRefusedWithTheRealReason() {
        InvalidCaseException e = assertThrows(InvalidCaseException.class,
                () -> service.register(form("TST/2026/0008", DELHI, SHARMA, GUPTA, STATE, KAPOOR, KAPOOR)));
        assertTrue(e.getMessage().contains("lawyer"), e.getMessage());
        assertEquals(List.of(8, 16, 7), tableSizes());
    }

    // breaks if a judge of another court can be assigned
    @Test
    void judgeFromAnotherCourtIsRefused() {
        assertThrows(InvalidCaseException.class,
                () -> service.register(form("TST/2026/0009", DELHI, MENON, GUPTA, STATE, null, null)));
        assertEquals(List.of(8, 16, 7), tableSizes());
    }

    // breaks if a retired judge can be assigned (Justice Leela Nair sits in court 2 but is Retired)
    @Test
    void retiredJudgeIsRefused() {
        assertThrows(InvalidCaseException.class,
                () -> service.register(form("TST/2026/0010", MUMBAI, NAIR, GUPTA, STATE, null, null)));
        assertEquals(List.of(8, 16, 7), tableSizes());
    }
}
