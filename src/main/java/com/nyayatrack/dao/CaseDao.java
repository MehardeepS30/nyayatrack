package com.nyayatrack.dao;

import com.nyayatrack.db.Database;
import com.nyayatrack.exception.InvalidCaseException;
import com.nyayatrack.model.CaseRecord;
import com.nyayatrack.model.CaseRegistration;
import com.nyayatrack.model.Court;
import com.nyayatrack.model.DelayReason;
import com.nyayatrack.model.Hearing;
import com.nyayatrack.model.Judge;
import com.nyayatrack.model.Lawyer;
import com.nyayatrack.model.Litigant;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO = Data Access Object. Every SQL statement that READS or WRITES case data lives here.
 * Each method: open connection -> PreparedStatement -> ResultSet -> Java objects.
 * Writes that touch several tables use a transaction (setAutoCommit(false) + commit/rollback).
 */
public class CaseDao {

    // ------------------------------------------------------------------ READS

    /** All cases with court, judge, total delay (PL/SQL function get_total_delay) and adjournment count. */
    public List<CaseRecord> findAllCases() throws SQLException {
        String sql = """
                SELECT c.case_id, c.case_number, c.case_type, c.filing_date, c.case_status,
                       ct.court_name, j.judge_name,
                       get_total_delay(c.case_id) AS total_delay,
                       (SELECT COUNT(*) FROM hearings h
                         WHERE h.case_id = c.case_id AND h.hearing_status = 'Adjourned') AS adjournments
                FROM cases c
                JOIN courts ct ON c.court_id = ct.court_id
                JOIN judges j  ON c.judge_id = j.judge_id
                ORDER BY c.case_id
                """;
        List<CaseRecord> list = new ArrayList<>();
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new CaseRecord(
                        rs.getInt("case_id"),
                        rs.getString("case_number"),
                        rs.getString("case_type"),
                        rs.getDate("filing_date").toLocalDate(),
                        rs.getString("case_status"),
                        rs.getString("court_name"),
                        rs.getString("judge_name"),
                        rs.getInt("total_delay"),
                        rs.getInt("adjournments")));
            }
        }
        return list;
    }

    public List<Court> findCourts() throws SQLException {
        String sql = "SELECT court_id, court_name, city FROM courts ORDER BY court_name";
        List<Court> list = new ArrayList<>();
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Court(rs.getInt("court_id"), rs.getString("court_name"), rs.getString("city")));
            }
        }
        return list;
    }

    /** Only Active judges of the chosen court can take a new case. */
    public List<Judge> findActiveJudges(int courtId) throws SQLException {
        String sql = """
                SELECT judge_id, judge_name, court_id, status FROM judges
                WHERE court_id = ? AND status = 'Active' ORDER BY judge_name
                """;
        List<Judge> list = new ArrayList<>();
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, courtId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Judge(rs.getInt("judge_id"), rs.getString("judge_name"),
                            rs.getInt("court_id"), rs.getString("status")));
                }
            }
        }
        return list;
    }

    public List<Litigant> findLitigants() throws SQLException {
        String sql = "SELECT litigant_id, name, litigant_type FROM litigants ORDER BY name";
        List<Litigant> list = new ArrayList<>();
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Litigant(rs.getInt("litigant_id"), rs.getString("name"),
                        rs.getString("litigant_type")));
            }
        }
        return list;
    }

    public List<Lawyer> findLawyers() throws SQLException {
        String sql = "SELECT lawyer_id, lawyer_name, bar_id, specialization FROM lawyers ORDER BY lawyer_name";
        List<Lawyer> list = new ArrayList<>();
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Lawyer(rs.getInt("lawyer_id"), rs.getString("lawyer_name"),
                        rs.getString("bar_id"), rs.getString("specialization")));
            }
        }
        return list;
    }

    public List<Hearing> findHearings(int caseId) throws SQLException {
        String sql = """
                SELECT hearing_id, case_id, hearing_date, next_hearing_date, hearing_status
                FROM hearings WHERE case_id = ? ORDER BY hearing_date
                """;
        List<Hearing> list = new ArrayList<>();
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, caseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date next = rs.getDate("next_hearing_date");
                    list.add(new Hearing(
                            rs.getInt("hearing_id"),
                            rs.getInt("case_id"),
                            rs.getDate("hearing_date").toLocalDate(),
                            next == null ? null : next.toLocalDate(),
                            rs.getString("hearing_status")));
                }
            }
        }
        return list;
    }

    public List<DelayReason> findDelayReasons() throws SQLException {
        String sql = "SELECT reason_id, reason_description FROM delay_reasons ORDER BY reason_id";
        List<DelayReason> list = new ArrayList<>();
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new DelayReason(rs.getInt("reason_id"), rs.getString("reason_description")));
            }
        }
        return list;
    }

    // ----------------------------------------------------------------- WRITES

    /**
     * Registers a case: 1 row in CASES + 2 rows in CASE_LITIGANTS + 0-2 rows in CASE_LAWYERS.
     * All inserts are one transaction, so either everything is saved or nothing is.
     */
    public int registerCase(CaseRegistration r) throws SQLException, InvalidCaseException {
        try (Connection con = Database.getConnection()) {
            con.setAutoCommit(false);
            boolean caseRowSaved = false; // tells the catch below which INSERT failed
            try {
                checkJudgeCanTakeCase(con, r.judge().getId(), r.court().id());

                // 1. the case itself (case_id is an IDENTITY column, so we ask Oracle to return it)
                int caseId;
                String insertCase = """
                        INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
                        VALUES (?, ?, ?, ?, ?, 'Pending')
                        """;
                try (PreparedStatement ps = con.prepareStatement(insertCase, new String[]{"case_id"})) {
                    ps.setString(1, r.caseNumber());
                    ps.setString(2, r.caseType());
                    ps.setDate(3, Date.valueOf(r.filingDate()));
                    ps.setInt(4, r.court().id());
                    ps.setInt(5, r.judge().getId());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        caseId = keys.getInt(1);
                    }
                }
                caseRowSaved = true;

                // 2. both parties (M:N junction table)
                String insertParty = "INSERT INTO case_litigants (case_id, litigant_id, role) VALUES (?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(insertParty)) {
                    ps.setInt(1, caseId);
                    ps.setInt(2, r.petitioner().getId());
                    ps.setString(3, "Petitioner");
                    ps.executeUpdate();
                    ps.setInt(1, caseId);
                    ps.setInt(2, r.respondent().getId());
                    ps.setString(3, "Respondent");
                    ps.executeUpdate();
                }

                // 3. optional lawyers (M:N junction table)
                String insertLawyer = "INSERT INTO case_lawyers (case_id, lawyer_id, side) VALUES (?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(insertLawyer)) {
                    if (r.petitionerLawyer() != null) {
                        ps.setInt(1, caseId);
                        ps.setInt(2, r.petitionerLawyer().getId());
                        ps.setString(3, "Petitioner");
                        ps.executeUpdate();
                    }
                    if (r.respondentLawyer() != null) {
                        ps.setInt(1, caseId);
                        ps.setInt(2, r.respondentLawyer().getId());
                        ps.setString(3, "Respondent");
                        ps.executeUpdate();
                    }
                }

                con.commit();
                return caseId;
            } catch (SQLIntegrityConstraintViolationException e) {
                con.rollback();
                // ORA-00001 (unique) while writing the CASES row: its only unique column is case_number
                if (e.getErrorCode() == 1 && !caseRowSaved) {
                    throw new InvalidCaseException("Case number " + r.caseNumber() + " already exists.");
                }
                // ORA-02291 (parent key not found): a chosen court, judge, litigant or lawyer is not in the database
                if (e.getErrorCode() == 2291) {
                    throw new InvalidCaseException("A chosen court, judge, litigant or lawyer no longer exists. "
                            + "Reload the form and try again.");
                }
                throw e; // any other broken rule: shown as a database error with Oracle's own message
            } catch (SQLException | InvalidCaseException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /** Schedules a new hearing. Closed cases cannot get new hearings. */
    public void scheduleHearing(int caseId, LocalDate date) throws SQLException, InvalidCaseException {
        try (Connection con = Database.getConnection()) {
            checkCaseIsOpen(con, caseId);
            String sql = "INSERT INTO hearings (case_id, hearing_date, hearing_status) VALUES (?, ?, 'Scheduled')";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, caseId);
                ps.setDate(2, Date.valueOf(date));
                ps.executeUpdate();
            }
        }
    }

    /** Marks a Scheduled hearing as Completed. */
    public void completeHearing(int hearingId) throws SQLException, InvalidCaseException {
        String sql = "UPDATE hearings SET hearing_status = 'Completed' "
                + "WHERE hearing_id = ? AND hearing_status = 'Scheduled'";
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, hearingId);
            if (ps.executeUpdate() == 0) {
                throw new InvalidCaseException("Only a Scheduled hearing can be marked Completed.");
            }
        }
    }

    /**
     * Adjourns a Scheduled hearing in ONE transaction:
     *   1. hearing -> 'Adjourned' with its next_hearing_date
     *   2. CASE_DELAYS row with the reason and the number of days lost
     *      (the Oracle trigger trg_validate_and_activate_case fires here: Pending -> Active)
     *   3. a new 'Scheduled' hearing on the new date
     * Returns the delay in days.
     */
    public long adjournHearing(int hearingId, LocalDate newDate, int reasonId)
            throws SQLException, InvalidCaseException {
        try (Connection con = Database.getConnection()) {
            con.setAutoCommit(false);
            try {
                // read the hearing and lock the row (FOR UPDATE) so two clicks can't adjourn it twice
                int caseId;
                LocalDate oldDate;
                String status;
                String read = "SELECT case_id, hearing_date, hearing_status FROM hearings "
                        + "WHERE hearing_id = ? FOR UPDATE";
                try (PreparedStatement ps = con.prepareStatement(read)) {
                    ps.setInt(1, hearingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new InvalidCaseException("Hearing not found.");
                        }
                        caseId = rs.getInt("case_id");
                        oldDate = rs.getDate("hearing_date").toLocalDate();
                        status = rs.getString("hearing_status");
                    }
                }
                if (!"Scheduled".equals(status)) {
                    throw new InvalidCaseException("Only a Scheduled hearing can be adjourned (this one is "
                            + status + ").");
                }
                if (!newDate.isAfter(oldDate)) {
                    throw new InvalidCaseException("The new date must be after " + oldDate + ".");
                }
                checkCaseIsOpen(con, caseId);
                long delayDays = ChronoUnit.DAYS.between(oldDate, newDate);

                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE hearings SET hearing_status = 'Adjourned', next_hearing_date = ? WHERE hearing_id = ?")) {
                    ps.setDate(1, Date.valueOf(newDate));
                    ps.setInt(2, hearingId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (?, ?, ?)")) {
                    ps.setInt(1, hearingId);
                    ps.setInt(2, reasonId);
                    ps.setLong(3, delayDays);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO hearings (case_id, hearing_date, hearing_status) VALUES (?, ?, 'Scheduled')")) {
                    ps.setInt(1, caseId);
                    ps.setDate(2, Date.valueOf(newDate));
                    ps.executeUpdate();
                }

                con.commit();
                return delayDays;
            } catch (SQLException | InvalidCaseException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /** Records the verdict and closes the case, in one transaction. */
    public void recordVerdict(int caseId, LocalDate verdictDate, String verdictType)
            throws SQLException, InvalidCaseException {
        try (Connection con = Database.getConnection()) {
            con.setAutoCommit(false);
            try {
                LocalDate filingDate = checkCaseIsOpen(con, caseId);
                if (verdictDate.isBefore(filingDate)) {
                    throw new InvalidCaseException("The verdict date cannot be before the filing date ("
                            + filingDate + ").");
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO verdicts (case_id, verdict_date, verdict_type) VALUES (?, ?, ?)")) {
                    ps.setInt(1, caseId);
                    ps.setDate(2, Date.valueOf(verdictDate));
                    ps.setString(3, verdictType);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE cases SET case_status = 'Closed' WHERE case_id = ?")) {
                    ps.setInt(1, caseId);
                    ps.executeUpdate();
                }
                con.commit();
            } catch (SQLException | InvalidCaseException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // ---------------------------------------------------------------- HELPERS

    /** Throws if the case is missing or Closed. Returns its filing date. */
    private LocalDate checkCaseIsOpen(Connection con, int caseId) throws SQLException, InvalidCaseException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT case_status, filing_date FROM cases WHERE case_id = ?")) {
            ps.setInt(1, caseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new InvalidCaseException("Case not found.");
                }
                if ("Closed".equals(rs.getString("case_status"))) {
                    throw new InvalidCaseException("This case is Closed.");
                }
                return rs.getDate("filing_date").toLocalDate();
            }
        }
    }

    /** The judge must be Active and sit in the chosen court. */
    private void checkJudgeCanTakeCase(Connection con, int judgeId, int courtId)
            throws SQLException, InvalidCaseException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT COUNT(*) FROM judges WHERE judge_id = ? AND court_id = ? AND status = 'Active'")) {
            ps.setInt(1, judgeId);
            ps.setInt(2, courtId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                if (rs.getInt(1) == 0) {
                    throw new InvalidCaseException("That judge is not an active judge of the chosen court.");
                }
            }
        }
    }
}
