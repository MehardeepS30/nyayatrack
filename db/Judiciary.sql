-- ============================================================
-- JUDICIAL CASE DELAY & JUSTICE ACCESS ANALYTICS SYSTEM
-- Course: UCS310 – Database Management Systems
-- Thapar Institute of Engineering and Technology
-- Group: Vidit Gupta, Lavish Gambhir, Mehardeep Singh
-- Database: Oracle SQL / PL/SQL
--
-- Relationship Types Included:
--   1:M  → COURTS→JUDGES, COURTS→CASES, JUDGES→CASES,
--           CASES→HEARINGS, HEARINGS→CASE_DELAYS,
--           DELAY_REASONS→CASE_DELAYS
--   1:1  → CASES → VERDICTS (existing UNIQUE FK)
--   M:N  → CASES ↔ LITIGANTS via CASE_LITIGANTS
--          CASES ↔ LAWYERS  via CASE_LAWYERS
--   WEAK → HEARING_DOCUMENTS depends on HEARINGS
-- ============================================================


-- ============================================================
-- SECTION 1: DDL – DROP & CREATE TABLES
-- ============================================================

BEGIN
    FOR t IN (
        SELECT table_name FROM user_tables
        WHERE table_name IN (
                             'VERDICTS','CASE_DELAYS','DELAY_REASONS',
                             'HEARING_DOCUMENTS','HEARINGS',
                             'CASE_LITIGANTS','LITIGANTS',
                             'CASE_LAWYERS','LAWYERS',
                             'CASES','JUDGES','COURTS'
            )
        ) LOOP
            EXECUTE IMMEDIATE 'DROP TABLE ' || t.table_name || ' CASCADE CONSTRAINTS';
        END LOOP;
END;
/

-- ── Table 1: Courts ───────────────────────────────────────────
CREATE TABLE courts (
                        court_id   NUMBER        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        court_name VARCHAR2(100) NOT NULL,
                        court_type VARCHAR2(50)  NOT NULL,
                        city       VARCHAR2(50)  NOT NULL,
                        state      VARCHAR2(50)  NOT NULL
);

-- ── Table 2: Judges ───────────────────────────────────────────
CREATE TABLE judges (
                        judge_id         NUMBER        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        judge_name       VARCHAR2(100) NOT NULL,
                        court_id         NUMBER        NOT NULL,
                        appointment_date DATE          NOT NULL,
                        status           VARCHAR2(20)  DEFAULT 'Active',
                        CONSTRAINT fk_judge_court FOREIGN KEY (court_id) REFERENCES courts(court_id)
);

-- ── Table 3: Cases ────────────────────────────────────────────
CREATE TABLE cases (
                       case_id     NUMBER        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       case_number VARCHAR2(30)  NOT NULL UNIQUE,
                       case_type   VARCHAR2(50)  NOT NULL,
                       filing_date DATE          NOT NULL,
                       court_id    NUMBER        NOT NULL,
                       judge_id    NUMBER        NOT NULL,
                       case_status VARCHAR2(30)  DEFAULT 'Pending',
                       CONSTRAINT fk_case_court FOREIGN KEY (court_id) REFERENCES courts(court_id),
                       CONSTRAINT fk_case_judge FOREIGN KEY (judge_id) REFERENCES judges(judge_id)
);

-- ── Table 4: Litigants (Strong Entity — M:N side) ─────────────
CREATE TABLE litigants (
                           litigant_id   NUMBER        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           name          VARCHAR2(100) NOT NULL,
                           contact_no    VARCHAR2(20),
                           litigant_type VARCHAR2(30)  DEFAULT 'Individual'
);

-- ── Table 5: Case_Litigants (Junction — resolves CASES ↔ LITIGANTS M:N)
CREATE TABLE case_litigants (
                                case_id     NUMBER       NOT NULL,
                                litigant_id NUMBER       NOT NULL,
                                role        VARCHAR2(30) NOT NULL,
                                CONSTRAINT pk_case_litigant PRIMARY KEY (case_id, litigant_id),
                                CONSTRAINT fk_cl_case       FOREIGN KEY (case_id)     REFERENCES cases(case_id),
                                CONSTRAINT fk_cl_litigant   FOREIGN KEY (litigant_id) REFERENCES litigants(litigant_id),
                                CONSTRAINT chk_lit_role     CHECK (role IN ('Petitioner','Respondent'))
);

-- ── Table 6: Lawyers (Strong Entity — M:N side) ───────────────
CREATE TABLE lawyers (
                         lawyer_id      NUMBER        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                         lawyer_name    VARCHAR2(100) NOT NULL,
                         bar_id         VARCHAR2(50)  UNIQUE NOT NULL,
                         specialization VARCHAR2(100)
);

-- ── Table 7: Case_Lawyers (Junction — resolves CASES ↔ LAWYERS M:N)
CREATE TABLE case_lawyers (
                              case_id   NUMBER       NOT NULL,
                              lawyer_id NUMBER       NOT NULL,
                              side      VARCHAR2(20) NOT NULL,
                              CONSTRAINT pk_case_lawyer PRIMARY KEY (case_id, lawyer_id),
                              CONSTRAINT fk_clw_case    FOREIGN KEY (case_id)   REFERENCES cases(case_id),
                              CONSTRAINT fk_clw_lawyer  FOREIGN KEY (lawyer_id) REFERENCES lawyers(lawyer_id),
                              CONSTRAINT chk_side       CHECK (side IN ('Petitioner','Respondent'))
);

-- ── Table 8: Hearings ─────────────────────────────────────────
CREATE TABLE hearings (
                          hearing_id        NUMBER       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                          case_id           NUMBER       NOT NULL,
                          hearing_date      DATE         NOT NULL,
                          next_hearing_date DATE,
                          hearing_status    VARCHAR2(30) DEFAULT 'Scheduled',
                          CONSTRAINT fk_hearing_case FOREIGN KEY (case_id) REFERENCES cases(case_id)
);

-- ── Table 9: Hearing_Documents (WEAK ENTITY) ──────────────────
CREATE TABLE hearing_documents (
                                   hearing_id     NUMBER        NOT NULL,
                                   doc_seq        NUMBER        NOT NULL,
                                   doc_name       VARCHAR2(200) NOT NULL,
                                   doc_type       VARCHAR2(50),
                                   submitted_date DATE,
                                   CONSTRAINT pk_hearing_doc  PRIMARY KEY (hearing_id, doc_seq),
                                   CONSTRAINT fk_hdoc_hearing FOREIGN KEY (hearing_id) REFERENCES hearings(hearing_id)
);

-- ── Table 10: Delay Reasons ───────────────────────────────────
CREATE TABLE delay_reasons (
                               reason_id          NUMBER        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                               reason_description VARCHAR2(200) NOT NULL
);

-- ── Table 11: Case Delays ─────────────────────────────────────
CREATE TABLE case_delays (
                             delay_id   NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                             hearing_id NUMBER NOT NULL,
                             reason_id  NUMBER NOT NULL,
                             delay_days NUMBER DEFAULT 0,
                             CONSTRAINT fk_delay_hearing FOREIGN KEY (hearing_id) REFERENCES hearings(hearing_id),
                             CONSTRAINT fk_delay_reason  FOREIGN KEY (reason_id)  REFERENCES delay_reasons(reason_id)
);

-- ── Table 12: Verdicts (1:1 with CASES via UNIQUE FK) ─────────
CREATE TABLE verdicts (
                          verdict_id   NUMBER        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                          case_id      NUMBER        NOT NULL UNIQUE,
                          verdict_date DATE          NOT NULL,
                          verdict_type VARCHAR2(50)  NOT NULL,
                          CONSTRAINT fk_verdict_case FOREIGN KEY (case_id) REFERENCES cases(case_id)
);


-- ============================================================
-- SECTION 2: DML – INSERT SAMPLE DATA
-- ============================================================

-- Courts
INSERT INTO courts (court_name, court_type, city, state)
VALUES ('Delhi High Court',       'High Court',     'New Delhi', 'Delhi');
INSERT INTO courts (court_name, court_type, city, state)
VALUES ('Mumbai Sessions Court',  'Sessions Court', 'Mumbai',    'Maharashtra');
INSERT INTO courts (court_name, court_type, city, state)
VALUES ('Chennai District Court', 'District Court', 'Chennai',   'Tamil Nadu');
INSERT INTO courts (court_name, court_type, city, state)
VALUES ('Calcutta High Court',    'High Court',     'Kolkata',   'West Bengal');
INSERT INTO courts (court_name, court_type, city, state)
VALUES ('Patiala House Court',    'District Court', 'New Delhi', 'Delhi');

-- Judges
INSERT INTO judges (judge_name, court_id, appointment_date, status)
VALUES ('Justice R.K. Sharma',  1, DATE '2015-03-10', 'Active');
INSERT INTO judges (judge_name, court_id, appointment_date, status)
VALUES ('Justice Priya Menon',  2, DATE '2018-07-22', 'Active');
INSERT INTO judges (judge_name, court_id, appointment_date, status)
VALUES ('Justice A.N. Bose',    3, DATE '2012-01-15', 'Active');
INSERT INTO judges (judge_name, court_id, appointment_date, status)
VALUES ('Justice Sunita Reddy', 4, DATE '2020-09-01', 'Active');
INSERT INTO judges (judge_name, court_id, appointment_date, status)
VALUES ('Justice Harpal Singh', 5, DATE '2017-06-30', 'Active');
INSERT INTO judges (judge_name, court_id, appointment_date, status)
VALUES ('Justice M.K. Verma',   1, DATE '2019-11-05', 'Active');
INSERT INTO judges (judge_name, court_id, appointment_date, status)
VALUES ('Justice Leela Nair',   2, DATE '2016-04-20', 'Retired');

-- Cases
INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
VALUES ('DHC/2019/0112', 'Civil',          DATE '2019-03-05', 1, 1, 'Pending');
INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
VALUES ('MSC/2020/0347', 'Criminal',       DATE '2020-08-14', 2, 2, 'Active');
INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
VALUES ('CDC/2018/0089', 'Civil',          DATE '2018-01-22', 3, 3, 'Closed');
INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
VALUES ('CHC/2021/0561', 'Constitutional', DATE '2021-05-30', 4, 4, 'Pending');
INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
VALUES ('PHC/2022/0203', 'Criminal',       DATE '2022-02-11', 5, 5, 'Active');
INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
VALUES ('DHC/2017/0445', 'Civil',          DATE '2017-07-19', 1, 6, 'Closed');
INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
VALUES ('MSC/2023/0712', 'Family',         DATE '2023-04-03', 2, 2, 'Pending');
INSERT INTO cases (case_number, case_type, filing_date, court_id, judge_id, case_status)
VALUES ('PHC/2016/0031', 'Criminal',       DATE '2016-09-15', 5, 5, 'Closed');

-- Litigants (independent strong entities)
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('Ramesh Gupta',    '9811001001', 'Individual');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('State of Delhi',  NULL,         'Organisation');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('Anjali Sharma',   '9822002002', 'Individual');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('Vikram Malhotra', '9833003003', 'Individual');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('Sundar Rajan',    '9844004004', 'Individual');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('TNEB Ltd.',       NULL,         'Organisation');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('Citizens Forum',  NULL,         'Organisation');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('Union of India',  NULL,         'Organisation');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('Harpreet Singh',  '9855005005', 'Individual');
INSERT INTO litigants (name, contact_no, litigant_type)
VALUES ('Delhi Police',    NULL,         'Organisation');

-- Case_Litigants (M:N junction)
INSERT INTO case_litigants VALUES (1, 1,  'Petitioner');
INSERT INTO case_litigants VALUES (1, 2,  'Respondent');
INSERT INTO case_litigants VALUES (2, 3,  'Petitioner');
INSERT INTO case_litigants VALUES (2, 4,  'Respondent');
INSERT INTO case_litigants VALUES (3, 5,  'Petitioner');
INSERT INTO case_litigants VALUES (3, 6,  'Respondent');
INSERT INTO case_litigants VALUES (4, 7,  'Petitioner');
INSERT INTO case_litigants VALUES (4, 8,  'Respondent');
INSERT INTO case_litigants VALUES (5, 9,  'Petitioner');
INSERT INTO case_litigants VALUES (5, 10, 'Respondent');
INSERT INTO case_litigants VALUES (6, 1,  'Petitioner');
INSERT INTO case_litigants VALUES (6, 2,  'Respondent');
INSERT INTO case_litigants VALUES (7, 3,  'Petitioner');
INSERT INTO case_litigants VALUES (7, 4,  'Respondent');
INSERT INTO case_litigants VALUES (8, 5,  'Petitioner');
INSERT INTO case_litigants VALUES (8, 10, 'Respondent');

-- Lawyers
INSERT INTO lawyers (lawyer_name, bar_id, specialization)
VALUES ('Adv. Rajiv Kapoor', 'BCI-DL-1234', 'Civil Litigation');
INSERT INTO lawyers (lawyer_name, bar_id, specialization)
VALUES ('Adv. Sneha Iyer',   'BCI-MH-5678', 'Criminal Defense');
INSERT INTO lawyers (lawyer_name, bar_id, specialization)
VALUES ('Adv. Arjun Mehta',  'BCI-DL-9012', 'Constitutional Law');
INSERT INTO lawyers (lawyer_name, bar_id, specialization)
VALUES ('Adv. Preethi Nair', 'BCI-TN-3456', 'Civil Litigation');

-- Case_Lawyers (M:N junction)
INSERT INTO case_lawyers VALUES (1, 1, 'Petitioner');
INSERT INTO case_lawyers VALUES (1, 3, 'Respondent');
INSERT INTO case_lawyers VALUES (2, 2, 'Petitioner');
INSERT INTO case_lawyers VALUES (2, 1, 'Respondent');
INSERT INTO case_lawyers VALUES (4, 3, 'Petitioner');
INSERT INTO case_lawyers VALUES (5, 2, 'Petitioner');
INSERT INTO case_lawyers VALUES (5, 4, 'Respondent');

-- Hearings
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (1, DATE '2019-06-10', DATE '2019-09-15', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (1, DATE '2019-09-15', DATE '2020-01-20', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (1, DATE '2020-01-20', DATE '2020-07-08', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (2, DATE '2020-10-05', DATE '2021-02-14', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (2, DATE '2021-02-14', DATE '2021-08-22', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (3, DATE '2018-03-10', DATE '2018-06-15', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (3, DATE '2018-06-15', NULL,              'Completed');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (4, DATE '2021-08-20', DATE '2022-03-10', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (4, DATE '2022-03-10', DATE '2022-11-05', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (5, DATE '2022-04-18', DATE '2022-10-30', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (5, DATE '2022-10-30', DATE '2023-05-15', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (6, DATE '2017-10-22', NULL,              'Completed');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (7, DATE '2023-06-12', DATE '2024-01-20', 'Adjourned');
INSERT INTO hearings (case_id, hearing_date, next_hearing_date, hearing_status)
VALUES (8, DATE '2016-12-05', NULL,              'Completed');

-- Hearing_Documents (WEAK ENTITY)
INSERT INTO hearing_documents VALUES (1, 1, 'Property Deed Copy',      'Evidence',     DATE '2019-06-10');
INSERT INTO hearing_documents VALUES (1, 2, 'Witness Affidavit',       'Affidavit',    DATE '2019-06-10');
INSERT INTO hearing_documents VALUES (2, 1, 'Cross Examination Notes', 'Legal Record', DATE '2019-09-15');
INSERT INTO hearing_documents VALUES (4, 1, 'FIR Copy',                'Legal Record', DATE '2020-10-05');
INSERT INTO hearing_documents VALUES (4, 2, 'Charge Sheet',            'Evidence',     DATE '2020-10-05');
INSERT INTO hearing_documents VALUES (5, 1, 'Bail Application',        'Petition',     DATE '2021-02-14');
INSERT INTO hearing_documents VALUES (8, 1, 'Constitutional Petition', 'Petition',     DATE '2021-08-20');
INSERT INTO hearing_documents VALUES (8, 2, 'Government Response',     'Response',     DATE '2021-08-20');
INSERT INTO hearing_documents VALUES (9, 1, 'Amended Petition',        'Petition',     DATE '2022-03-10');
INSERT INTO hearing_documents VALUES (10,1, 'Medical Certificate',     'Evidence',     DATE '2022-04-18');

-- Delay Reasons
INSERT INTO delay_reasons (reason_description) VALUES ('Lawyer absent');
INSERT INTO delay_reasons (reason_description) VALUES ('Witness not present');
INSERT INTO delay_reasons (reason_description) VALUES ('Document submission pending');
INSERT INTO delay_reasons (reason_description) VALUES ('Judge on leave');
INSERT INTO delay_reasons (reason_description) VALUES ('Court strike');
INSERT INTO delay_reasons (reason_description) VALUES ('Evidence verification pending');
INSERT INTO delay_reasons (reason_description) VALUES ('Petitioner request for adjournment');
INSERT INTO delay_reasons (reason_description) VALUES ('Medical grounds');

-- Case Delays
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (1,  1,  97);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (2,  2, 127);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (3,  3, 169);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (4,  1, 132);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (5,  6, 189);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (6,  4,  97);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (8,  2, 203);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (9,  3, 239);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (10, 7, 195);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (11, 8, 197);
INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (13, 1, 222);

-- Verdicts (1:1 with CASES — UNIQUE FK enforces it)
INSERT INTO verdicts (case_id, verdict_date, verdict_type)
VALUES (3, DATE '2018-06-15', 'Dismissed');
INSERT INTO verdicts (case_id, verdict_date, verdict_type)
VALUES (6, DATE '2017-10-22', 'Settled');
INSERT INTO verdicts (case_id, verdict_date, verdict_type)
VALUES (8, DATE '2016-12-05', 'Acquittal');

COMMIT;


-- ============================================================
-- SECTION 3: ANALYTICAL SQL QUERIES
-- ============================================================

-- Query 1: Total delay days per case
SELECT
    c.case_number,
    c.case_type,
    c.case_status,
    NVL(SUM(cd.delay_days), 0) AS total_delay_days
FROM cases c
         LEFT JOIN hearings    h  ON c.case_id    = h.case_id
         LEFT JOIN case_delays cd ON h.hearing_id = cd.hearing_id
GROUP BY c.case_id, c.case_number, c.case_type, c.case_status
ORDER BY total_delay_days DESC;

-- Query 2: Average delay per court
SELECT
    ct.court_name,
    ct.court_type,
    ct.city,
    COUNT(DISTINCT c.case_id)    AS total_cases,
    NVL(SUM(cd.delay_days), 0)   AS total_delay_days,
    ROUND(AVG(cd.delay_days), 2) AS avg_delay_per_hearing
FROM courts ct
         LEFT JOIN cases       c  ON ct.court_id   = c.court_id
         LEFT JOIN hearings    h  ON c.case_id     = h.case_id
         LEFT JOIN case_delays cd ON h.hearing_id  = cd.hearing_id
GROUP BY ct.court_id, ct.court_name, ct.court_type, ct.city
ORDER BY total_delay_days DESC;

-- Query 3: Judge workload
SELECT
    j.judge_name,
    ct.court_name,
    COUNT(c.case_id) AS total_cases,
    SUM(CASE WHEN c.case_status IN ('Pending','Active') THEN 1 ELSE 0 END) AS pending_cases
FROM judges j
         JOIN courts     ct ON j.court_id  = ct.court_id
         LEFT JOIN cases c  ON j.judge_id  = c.judge_id
GROUP BY j.judge_id, j.judge_name, ct.court_name
ORDER BY pending_cases DESC;

-- Query 4: Most frequent delay reasons
SELECT
    dr.reason_description,
    COUNT(cd.delay_id)           AS occurrence_count,
    SUM(cd.delay_days)           AS total_days_lost,
    ROUND(AVG(cd.delay_days), 2) AS avg_days_per_occurrence
FROM delay_reasons dr
         JOIN case_delays cd ON dr.reason_id = cd.reason_id
WHERE cd.delay_days > 0
GROUP BY dr.reason_id, dr.reason_description
ORDER BY total_days_lost DESC;

-- Query 5: Cases pending for more than 3 years
SELECT
    c.case_number,
    c.case_type,
    c.filing_date,
    TRUNC(SYSDATE - c.filing_date) AS days_since_filing,
    ct.court_name,
    j.judge_name
FROM cases c
         JOIN courts ct ON c.court_id = ct.court_id
         JOIN judges j  ON c.judge_id = j.judge_id
WHERE c.case_status IN ('Pending', 'Active')
  AND (SYSDATE - c.filing_date) > 1095
ORDER BY days_since_filing DESC;

-- Query 6: Adjournment rate per case
SELECT
    c.case_number,
    c.case_type,
    COUNT(h.hearing_id) AS total_hearings,
    SUM(CASE WHEN h.hearing_status = 'Adjourned' THEN 1 ELSE 0 END) AS adjournments,
    ROUND(
            100 * SUM(CASE WHEN h.hearing_status = 'Adjourned' THEN 1 ELSE 0 END)
        / COUNT(h.hearing_id), 2
    ) AS adjournment_rate_pct
FROM cases c
         JOIN hearings h ON c.case_id = h.case_id
GROUP BY c.case_id, c.case_number, c.case_type
ORDER BY adjournment_rate_pct DESC;

-- Query 7: Resolution time for closed cases
SELECT
    c.case_number,
    c.case_type,
    c.filing_date,
    v.verdict_date,
    v.verdict_type,
    TRUNC(v.verdict_date - c.filing_date) AS resolution_days
FROM cases c
         JOIN verdicts v ON c.case_id = v.case_id
ORDER BY resolution_days DESC;

-- Query 8: Courts with above-average delay (subquery)
SELECT
    ct.court_name,
    ROUND(AVG(cd.delay_days), 2) AS avg_delay
FROM courts ct
         JOIN cases       c  ON ct.court_id   = c.court_id
         JOIN hearings    h  ON c.case_id     = h.case_id
         JOIN case_delays cd ON h.hearing_id  = cd.hearing_id
GROUP BY ct.court_id, ct.court_name
HAVING AVG(cd.delay_days) > (
    SELECT AVG(delay_days) FROM case_delays WHERE delay_days > 0
)
ORDER BY avg_delay DESC;

-- Query 9: Litigants involved in more than one case (M:N proof)
SELECT
    l.litigant_id,
    l.name,
    l.litigant_type,
    COUNT(cl.case_id)                               AS total_cases,
    LISTAGG(c.case_number, ', ')
            WITHIN GROUP (ORDER BY c.case_number)       AS case_numbers,
    LISTAGG(cl.role, ', ')
            WITHIN GROUP (ORDER BY c.case_number)       AS roles
FROM litigants     l
         JOIN case_litigants cl ON l.litigant_id = cl.litigant_id
         JOIN cases          c  ON cl.case_id    = c.case_id
GROUP BY l.litigant_id, l.name, l.litigant_type
HAVING COUNT(cl.case_id) > 1
ORDER BY total_cases DESC;

-- Query 10: Full case history for a specific litigant (M:N traversal)
SELECT
    l.name                     AS litigant_name,
    cl.role,
    c.case_number,
    c.case_type,
    c.case_status,
    ct.court_name,
    NVL(SUM(cd.delay_days), 0) AS total_delay_days
FROM litigants      l
         JOIN case_litigants cl ON l.litigant_id  = cl.litigant_id
         JOIN cases          c  ON cl.case_id     = c.case_id
         JOIN courts         ct ON c.court_id     = ct.court_id
         LEFT JOIN hearings  h  ON c.case_id      = h.case_id
         LEFT JOIN case_delays cd ON h.hearing_id = cd.hearing_id
WHERE l.name = 'Ramesh Gupta'
GROUP BY l.name, cl.role, c.case_number, c.case_type,
         c.case_status, ct.court_name, c.filing_date
ORDER BY c.filing_date;

-- Query 11: Documents submitted per hearing (Weak Entity query)
SELECT
    h.hearing_id,
    c.case_number,
    h.hearing_date,
    COUNT(hd.doc_seq)                               AS doc_count,
    LISTAGG(hd.doc_name, ' | ')
            WITHIN GROUP (ORDER BY hd.doc_seq)          AS documents
FROM hearings          h
         JOIN cases             c  ON h.case_id    = c.case_id
         LEFT JOIN hearing_documents hd ON h.hearing_id = hd.hearing_id
GROUP BY h.hearing_id, c.case_number, h.hearing_date
ORDER BY h.hearing_date;

-- Query 12: Lawyers handling multiple cases (M:N LAWYERS proof)
SELECT
    l.lawyer_name,
    l.specialization,
    COUNT(cl.case_id)                               AS total_cases,
    LISTAGG(c.case_number, ', ')
            WITHIN GROUP (ORDER BY c.case_number)       AS case_numbers
FROM lawyers     l
         JOIN case_lawyers cl ON l.lawyer_id = cl.lawyer_id
         JOIN cases        c  ON cl.case_id  = c.case_id
GROUP BY l.lawyer_id, l.lawyer_name, l.specialization
HAVING COUNT(cl.case_id) > 1
ORDER BY total_cases DESC;


-- ============================================================
-- SECTION 4: FUNCTION
-- get_total_delay(p_case_id) → total delay days for a case
-- ============================================================

CREATE OR REPLACE FUNCTION get_total_delay(p_case_id IN NUMBER)
    RETURN NUMBER IS
    v_total NUMBER := 0;
BEGIN
    SELECT NVL(SUM(cd.delay_days), 0)
    INTO   v_total
    FROM   hearings    h
               JOIN   case_delays cd ON h.hearing_id = cd.hearing_id
    WHERE  h.case_id = p_case_id;
    RETURN v_total;
EXCEPTION
    WHEN NO_DATA_FOUND THEN RETURN 0;
    WHEN OTHERS THEN
        RAISE_APPLICATION_ERROR(-20001, 'get_total_delay error: ' || SQLERRM);
END get_total_delay;
/

-- Test: SELECT case_number, get_total_delay(case_id) AS total_delay FROM cases;


-- ============================================================
-- SECTION 5: STORED PROCEDURE – Court Delay Report
-- ============================================================

CREATE OR REPLACE PROCEDURE get_court_delay_report(p_court_id IN NUMBER) IS
    CURSOR cur_cases IS
        SELECT
            c.case_number,
            c.case_type,
            c.case_status,
            j.judge_name,
            get_total_delay(c.case_id)                                       AS total_delay,
            COUNT(h.hearing_id)                                              AS total_hearings,
            SUM(CASE WHEN h.hearing_status = 'Adjourned' THEN 1 ELSE 0 END) AS adjourn_count
        FROM cases    c
                 JOIN judges   j ON c.judge_id = j.judge_id
                 JOIN hearings h ON c.case_id  = h.case_id
        WHERE c.court_id = p_court_id
        GROUP BY c.case_id, c.case_number, c.case_type, c.case_status, j.judge_name
        ORDER BY total_delay DESC;

    v_court_name courts.court_name%TYPE;
BEGIN
    SELECT court_name INTO v_court_name
    FROM courts WHERE court_id = p_court_id;

    DBMS_OUTPUT.PUT_LINE('=== Delay Report: ' || v_court_name || ' ===');
    DBMS_OUTPUT.PUT_LINE(
            RPAD('Case No.',   18) || RPAD('Type',      16) ||
            RPAD('Status',     10) || RPAD('Judge',     22) ||
            RPAD('Delay Days', 12) || RPAD('Hearings',  10) ||
            'Adjournments'
    );
    DBMS_OUTPUT.PUT_LINE(RPAD('-', 100, '-'));

    FOR rec IN cur_cases LOOP
            DBMS_OUTPUT.PUT_LINE(
                    RPAD(rec.case_number,    18) || RPAD(rec.case_type,      16) ||
                    RPAD(rec.case_status,    10) || RPAD(rec.judge_name,     22) ||
                    RPAD(rec.total_delay,    12) || RPAD(rec.total_hearings, 10) ||
                    rec.adjourn_count
            );
        END LOOP;
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        DBMS_OUTPUT.PUT_LINE('No court found with ID: ' || p_court_id);
    WHEN OTHERS THEN
        DBMS_OUTPUT.PUT_LINE('Error: ' || SQLERRM);
END get_court_delay_report;
/

-- Test: SET SERVEROUTPUT ON; EXEC get_court_delay_report(1);


-- ============================================================
-- SECTION 6: TRIGGER
-- BEFORE INSERT on case_delays:
--   • Rejects negative delay_days
--   • Auto-promotes case Pending → Active
-- ============================================================

CREATE OR REPLACE TRIGGER trg_validate_and_activate_case
    BEFORE INSERT ON case_delays
    FOR EACH ROW
DECLARE
    v_case_id     cases.case_id%TYPE;
    v_case_status cases.case_status%TYPE;
BEGIN
    IF :NEW.delay_days < 0 THEN
        RAISE_APPLICATION_ERROR(-20002,
                                'delay_days cannot be negative. Insert rejected.');
    END IF;

    SELECT h.case_id, c.case_status
    INTO   v_case_id, v_case_status
    FROM   hearings h
               JOIN   cases    c ON h.case_id = c.case_id
    WHERE  h.hearing_id = :NEW.hearing_id;

    IF v_case_status = 'Pending' THEN
        UPDATE cases SET case_status = 'Active' WHERE case_id = v_case_id;
        DBMS_OUTPUT.PUT_LINE('Case ID ' || v_case_id || ' promoted to Active.');
    END IF;
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        RAISE_APPLICATION_ERROR(-20003,
                                'No case found for hearing_id: ' || :NEW.hearing_id);
END trg_validate_and_activate_case;
/

-- Test: INSERT INTO case_delays (hearing_id, reason_id, delay_days) VALUES (1,1,-5);


-- ============================================================
-- SECTION 7: CURSOR – Backlog Audit Report
-- Lists Pending/Active cases with total delay > 300 days.
-- ============================================================

CREATE OR REPLACE PROCEDURE backlog_audit_report IS
    CURSOR cur_backlog IS
        SELECT c.case_id, c.case_number, c.case_type,
               c.filing_date, ct.court_name, j.judge_name
        FROM cases    c
                 JOIN courts   ct ON c.court_id = ct.court_id
                 JOIN judges   j  ON c.judge_id = j.judge_id
        WHERE c.case_status IN ('Pending', 'Active');

    v_delay   NUMBER;
    v_flagged NUMBER := 0;
BEGIN
    DBMS_OUTPUT.PUT_LINE('======= BACKLOG AUDIT REPORT (Delay > 300 days) =======');
    DBMS_OUTPUT.PUT_LINE(
            RPAD('Case No.', 18) || RPAD('Type',  16) ||
            RPAD('Filed',    13) || RPAD('Court', 25) ||
            RPAD('Judge',    22) || 'Total Delay'
    );
    DBMS_OUTPUT.PUT_LINE(RPAD('-', 110, '-'));

    FOR rec IN cur_backlog LOOP
            v_delay := get_total_delay(rec.case_id);
            IF v_delay > 300 THEN
                v_flagged := v_flagged + 1;
                DBMS_OUTPUT.PUT_LINE(
                        RPAD(rec.case_number,                     18) ||
                        RPAD(rec.case_type,                       16) ||
                        RPAD(TO_CHAR(rec.filing_date,'DD-MON-YY'), 13) ||
                        RPAD(rec.court_name,                      25) ||
                        RPAD(rec.judge_name,                      22) ||
                        v_delay || ' days  *** HIGH BACKLOG ***'
                );
            END IF;
        END LOOP;

    DBMS_OUTPUT.PUT_LINE(RPAD('-', 110, '-'));
    DBMS_OUTPUT.PUT_LINE('Total flagged cases: ' || v_flagged);
EXCEPTION
    WHEN OTHERS THEN DBMS_OUTPUT.PUT_LINE('Audit error: ' || SQLERRM);
END backlog_audit_report;
/

-- Test: SET SERVEROUTPUT ON; EXEC backlog_audit_report;


-- ============================================================
-- SECTION 8: PROCEDURE – Litigant Case History
-- Traverses M:N junction to print all cases for a litigant.
-- ============================================================

CREATE OR REPLACE PROCEDURE get_litigant_history(p_litigant_id IN NUMBER) IS
    CURSOR cur_cases IS
        SELECT
            cl.role,
            c.case_number,
            c.case_type,
            c.filing_date,
            c.case_status,
            ct.court_name,
            get_total_delay(c.case_id) AS total_delay
        FROM case_litigants cl
                 JOIN cases  c  ON cl.case_id  = c.case_id
                 JOIN courts ct ON c.court_id  = ct.court_id
        WHERE cl.litigant_id = p_litigant_id
        ORDER BY c.filing_date;

    v_name litigants.name%TYPE;
BEGIN
    SELECT name INTO v_name
    FROM litigants WHERE litigant_id = p_litigant_id;

    DBMS_OUTPUT.PUT_LINE('=== Case History for: ' || v_name || ' ===');
    DBMS_OUTPUT.PUT_LINE(
            RPAD('Role',     12) || RPAD('Case No.', 18) ||
            RPAD('Type',     16) || RPAD('Status',   10) ||
            RPAD('Court',    26) || 'Delay Days'
    );
    DBMS_OUTPUT.PUT_LINE(RPAD('-', 100, '-'));

    FOR rec IN cur_cases LOOP
            DBMS_OUTPUT.PUT_LINE(
                    RPAD(rec.role,       12) || RPAD(rec.case_number, 18) ||
                    RPAD(rec.case_type,  16) || RPAD(rec.case_status, 10) ||
                    RPAD(rec.court_name, 26) || rec.total_delay
            );
        END LOOP;
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        DBMS_OUTPUT.PUT_LINE('No litigant found with ID: ' || p_litigant_id);
    WHEN OTHERS THEN
        DBMS_OUTPUT.PUT_LINE('Error: ' || SQLERRM);
END get_litigant_history;
/

-- Test: SET SERVEROUTPUT ON; EXEC get_litigant_history(1);


-- ============================================================
-- SECTION 9: PROCEDURE – Hearing Document Report (Weak Entity)
-- Lists all documents submitted for every hearing in a case.
-- ============================================================

CREATE OR REPLACE PROCEDURE get_hearing_documents(p_case_id IN NUMBER) IS
    CURSOR cur_docs IS
        SELECT
            h.hearing_id,
            h.hearing_date,
            h.hearing_status,
            hd.doc_seq,
            hd.doc_name,
            hd.doc_type,
            hd.submitted_date
        FROM hearings           h
                 LEFT JOIN hearing_documents hd ON h.hearing_id = hd.hearing_id
        WHERE h.case_id = p_case_id
        ORDER BY h.hearing_date, hd.doc_seq;

    v_case_number cases.case_number%TYPE;
BEGIN
    SELECT case_number INTO v_case_number
    FROM cases WHERE case_id = p_case_id;

    DBMS_OUTPUT.PUT_LINE('=== Documents for Case: ' || v_case_number || ' ===');
    DBMS_OUTPUT.PUT_LINE(
            RPAD('Hearing Date', 14) || RPAD('Status',   12) ||
            RPAD('Doc#',          6) || RPAD('Doc Name', 30) ||
            RPAD('Type',         16) || 'Submitted'
    );
    DBMS_OUTPUT.PUT_LINE(RPAD('-', 95, '-'));

    FOR rec IN cur_docs LOOP
            DBMS_OUTPUT.PUT_LINE(
                    RPAD(TO_CHAR(rec.hearing_date,'DD-MON-YY'), 14) ||
                    RPAD(rec.hearing_status,  12) ||
                    RPAD(NVL(TO_CHAR(rec.doc_seq),'—'),  6) ||
                    RPAD(NVL(rec.doc_name,    '(none)'), 30) ||
                    RPAD(NVL(rec.doc_type,    '—'),      16) ||
                    NVL(TO_CHAR(rec.submitted_date,'DD-MON-YY'), '—')
            );
        END LOOP;
EXCEPTION
    WHEN NO_DATA_FOUND THEN
        DBMS_OUTPUT.PUT_LINE('No case found with ID: ' || p_case_id);
    WHEN OTHERS THEN
        DBMS_OUTPUT.PUT_LINE('Error: ' || SQLERRM);
END get_hearing_documents;
/

-- Test: SET SERVEROUTPUT ON; EXEC get_hearing_documents(1);


-- ============================================================
-- END OF SCRIPT
-- ============================================================