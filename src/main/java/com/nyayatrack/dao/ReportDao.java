package com.nyayatrack.dao;

import com.nyayatrack.db.Database;
import com.nyayatrack.model.QueryResult;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reports: the 12 analytical queries from db/Judiciary.sql (Section 3),
 * plus calls to the PL/SQL function and procedures from Sections 4-9.
 */
public class ReportDao {

    /** Query title -> SQL. Copied from Judiciary.sql, Section 3. LinkedHashMap keeps the order 1..12. */
    public static final Map<String, String> QUERIES = new LinkedHashMap<>();

    static {
        QUERIES.put("Q1  Total delay days per case", """
                SELECT c.case_number, c.case_type, c.case_status,
                       NVL(SUM(cd.delay_days), 0) AS total_delay_days
                FROM cases c
                LEFT JOIN hearings    h  ON c.case_id    = h.case_id
                LEFT JOIN case_delays cd ON h.hearing_id = cd.hearing_id
                GROUP BY c.case_id, c.case_number, c.case_type, c.case_status
                ORDER BY total_delay_days DESC""");
        QUERIES.put("Q2  Average delay per court", """
                SELECT ct.court_name, ct.court_type, ct.city,
                       COUNT(DISTINCT c.case_id)    AS total_cases,
                       NVL(SUM(cd.delay_days), 0)   AS total_delay_days,
                       ROUND(AVG(cd.delay_days), 2) AS avg_delay_per_hearing
                FROM courts ct
                LEFT JOIN cases       c  ON ct.court_id  = c.court_id
                LEFT JOIN hearings    h  ON c.case_id    = h.case_id
                LEFT JOIN case_delays cd ON h.hearing_id = cd.hearing_id
                GROUP BY ct.court_id, ct.court_name, ct.court_type, ct.city
                ORDER BY total_delay_days DESC""");
        QUERIES.put("Q3  Judge workload", """
                SELECT j.judge_name, ct.court_name,
                       COUNT(c.case_id) AS total_cases,
                       SUM(CASE WHEN c.case_status IN ('Pending','Active') THEN 1 ELSE 0 END) AS pending_cases
                FROM judges j
                JOIN courts     ct ON j.court_id = ct.court_id
                LEFT JOIN cases c  ON j.judge_id = c.judge_id
                GROUP BY j.judge_id, j.judge_name, ct.court_name
                ORDER BY pending_cases DESC""");
        QUERIES.put("Q4  Most frequent delay reasons", """
                SELECT dr.reason_description,
                       COUNT(cd.delay_id)           AS occurrence_count,
                       SUM(cd.delay_days)           AS total_days_lost,
                       ROUND(AVG(cd.delay_days), 2) AS avg_days_per_occurrence
                FROM delay_reasons dr
                JOIN case_delays cd ON dr.reason_id = cd.reason_id
                WHERE cd.delay_days > 0
                GROUP BY dr.reason_id, dr.reason_description
                ORDER BY total_days_lost DESC""");
        QUERIES.put("Q5  Cases pending for more than 3 years", """
                SELECT c.case_number, c.case_type, c.filing_date,
                       TRUNC(SYSDATE - c.filing_date) AS days_since_filing,
                       ct.court_name, j.judge_name
                FROM cases c
                JOIN courts ct ON c.court_id = ct.court_id
                JOIN judges j  ON c.judge_id = j.judge_id
                WHERE c.case_status IN ('Pending', 'Active')
                  AND (SYSDATE - c.filing_date) > 1095
                ORDER BY days_since_filing DESC""");
        QUERIES.put("Q6  Adjournment rate per case", """
                SELECT c.case_number, c.case_type,
                       COUNT(h.hearing_id) AS total_hearings,
                       SUM(CASE WHEN h.hearing_status = 'Adjourned' THEN 1 ELSE 0 END) AS adjournments,
                       ROUND(100 * SUM(CASE WHEN h.hearing_status = 'Adjourned' THEN 1 ELSE 0 END)
                             / COUNT(h.hearing_id), 2) AS adjournment_rate_pct
                FROM cases c
                JOIN hearings h ON c.case_id = h.case_id
                GROUP BY c.case_id, c.case_number, c.case_type
                ORDER BY adjournment_rate_pct DESC""");
        QUERIES.put("Q7  Resolution time for closed cases", """
                SELECT c.case_number, c.case_type, c.filing_date, v.verdict_date, v.verdict_type,
                       TRUNC(v.verdict_date - c.filing_date) AS resolution_days
                FROM cases c
                JOIN verdicts v ON c.case_id = v.case_id
                ORDER BY resolution_days DESC""");
        QUERIES.put("Q8  Courts with above-average delay", """
                SELECT ct.court_name, ROUND(AVG(cd.delay_days), 2) AS avg_delay
                FROM courts ct
                JOIN cases       c  ON ct.court_id  = c.court_id
                JOIN hearings    h  ON c.case_id    = h.case_id
                JOIN case_delays cd ON h.hearing_id = cd.hearing_id
                GROUP BY ct.court_id, ct.court_name
                HAVING AVG(cd.delay_days) > (SELECT AVG(delay_days) FROM case_delays WHERE delay_days > 0)
                ORDER BY avg_delay DESC""");
        QUERIES.put("Q9  Litigants in more than one case", """
                SELECT l.litigant_id, l.name, l.litigant_type,
                       COUNT(cl.case_id) AS total_cases,
                       LISTAGG(c.case_number, ', ') WITHIN GROUP (ORDER BY c.case_number) AS case_numbers,
                       LISTAGG(cl.role, ', ')       WITHIN GROUP (ORDER BY c.case_number) AS roles
                FROM litigants l
                JOIN case_litigants cl ON l.litigant_id = cl.litigant_id
                JOIN cases          c  ON cl.case_id    = c.case_id
                GROUP BY l.litigant_id, l.name, l.litigant_type
                HAVING COUNT(cl.case_id) > 1
                ORDER BY total_cases DESC""");
        QUERIES.put("Q10 Case history of litigant 'Ramesh Gupta'", """
                SELECT l.name AS litigant_name, cl.role, c.case_number, c.case_type, c.case_status,
                       ct.court_name, NVL(SUM(cd.delay_days), 0) AS total_delay_days
                FROM litigants l
                JOIN case_litigants cl ON l.litigant_id = cl.litigant_id
                JOIN cases          c  ON cl.case_id    = c.case_id
                JOIN courts         ct ON c.court_id    = ct.court_id
                LEFT JOIN hearings    h  ON c.case_id    = h.case_id
                LEFT JOIN case_delays cd ON h.hearing_id = cd.hearing_id
                WHERE l.name = 'Ramesh Gupta'
                GROUP BY l.name, cl.role, c.case_number, c.case_type, c.case_status, ct.court_name, c.filing_date
                ORDER BY c.filing_date""");
        QUERIES.put("Q11 Documents submitted per hearing", """
                SELECT h.hearing_id, c.case_number, h.hearing_date,
                       COUNT(hd.doc_seq) AS doc_count,
                       LISTAGG(hd.doc_name, ' | ') WITHIN GROUP (ORDER BY hd.doc_seq) AS documents
                FROM hearings h
                JOIN cases c ON h.case_id = c.case_id
                LEFT JOIN hearing_documents hd ON h.hearing_id = hd.hearing_id
                GROUP BY h.hearing_id, c.case_number, h.hearing_date
                ORDER BY h.hearing_date""");
        QUERIES.put("Q12 Lawyers handling multiple cases", """
                SELECT l.lawyer_name, l.specialization,
                       COUNT(cl.case_id) AS total_cases,
                       LISTAGG(c.case_number, ', ') WITHIN GROUP (ORDER BY c.case_number) AS case_numbers
                FROM lawyers l
                JOIN case_lawyers cl ON l.lawyer_id = cl.lawyer_id
                JOIN cases        c  ON cl.case_id  = c.case_id
                GROUP BY l.lawyer_id, l.lawyer_name, l.specialization
                HAVING COUNT(cl.case_id) > 1
                ORDER BY total_cases DESC""");
    }

    /**
     * Runs any SELECT and returns column names + rows as text.
     * ResultSetMetaData tells us the column names, so one method works for every query.
     */
    public QueryResult runQuery(String sql) throws SQLException {
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            ResultSetMetaData meta = rs.getMetaData();
            List<String> columns = new ArrayList<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                columns.add(meta.getColumnLabel(i));
            }
            List<List<String>> rows = new ArrayList<>();
            while (rs.next()) {
                List<String> row = new ArrayList<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    String value = rs.getString(i);
                    if (value != null && meta.getColumnType(i) == Types.TIMESTAMP) {
                        value = value.substring(0, 10); // Oracle DATE -> show only yyyy-mm-dd
                    }
                    row.add(value == null ? "" : value);
                }
                rows.add(row);
            }
            return new QueryResult(columns, rows);
        }
    }

    /** Calls the PL/SQL FUNCTION get_total_delay(p_case_id) with a CallableStatement. */
    public int callGetTotalDelay(int caseId) throws SQLException {
        try (Connection con = Database.getConnection();
             CallableStatement cs = con.prepareCall("{ ? = call get_total_delay(?) }")) {
            cs.registerOutParameter(1, Types.NUMERIC);
            cs.setInt(2, caseId);
            cs.execute();
            return cs.getInt(1);
        }
    }

    /**
     * Calls one of the PL/SQL PROCEDURES (they print with DBMS_OUTPUT) and returns what they printed.
     * Steps: DBMS_OUTPUT.ENABLE -> call the procedure -> read lines back with DBMS_OUTPUT.GET_LINE.
     *
     * @param call e.g. "get_court_delay_report(?)" or "backlog_audit_report"
     * @param arg  value for the ? (ignored when the call has no ?)
     */
    public String callProcedure(String call, int arg) throws SQLException {
        try (Connection con = Database.getConnection()) {
            try (CallableStatement cs = con.prepareCall("{ call DBMS_OUTPUT.ENABLE(NULL) }")) {
                cs.execute();
            }
            try (CallableStatement cs = con.prepareCall("{ call " + call + " }")) {
                if (call.contains("?")) {
                    cs.setInt(1, arg);
                }
                cs.execute();
            }
            StringBuilder out = new StringBuilder();
            try (CallableStatement cs = con.prepareCall("{ call DBMS_OUTPUT.GET_LINE(?, ?) }")) {
                cs.registerOutParameter(1, Types.VARCHAR);
                cs.registerOutParameter(2, Types.INTEGER);
                while (true) {
                    cs.execute();
                    if (cs.getInt(2) != 0) {
                        break; // status 1 = no more lines
                    }
                    String line = cs.getString(1);
                    out.append(line == null ? "" : line).append('\n');
                }
            }
            return out.toString();
        }
    }
}
