# NyayaTrack: Judiciary Case Management (JavaFX + JDBC + Oracle)

[![build](https://github.com/MehardeepS30/nyayatrack/actions/workflows/build.yml/badge.svg)](https://github.com/MehardeepS30/nyayatrack/actions/workflows/build.yml) ![Java 21](https://img.shields.io/badge/Java-21-orange) ![JavaFX 21](https://img.shields.io/badge/JavaFX-21-blue) ![Oracle 23ai](https://img.shields.io/badge/Oracle-23ai%20Free-c74634) ![JUnit 5](https://img.shields.io/badge/tests-96%20JUnit%205-25a162) [![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)

A small Java desktop app built on the group's 12-table Oracle database (`db/Judiciary.sql`).
It registers court cases, schedules and adjourns hearings, records verdicts, ranks open cases by a
priority score and charts where delays build up, using the database's own PL/SQL function, procedures and trigger.
It only uses **JavaFX** for the screens and **plain JDBC** for the database.
There's no Spring, Hibernate, Lombok, FXML or any other framework.
Maven downloads the two libraries the app uses (JavaFX and the Oracle JDBC driver), plus JUnit for the tests.

The look: a dark maroon window with cream and gold text, large serif (Georgia) headings and a top navigation bar.
Four pages sit in the top bar (**Dashboard, Cases, Hearings, Analytics**); a fifth, the **Court and people
directory**, opens from the Case register page.

This README is a **code map**. It tells you which file and line holds each piece of code, so you can answer
questions like *"Where does Java connect to the database?"* by pointing at the exact line.

![Dashboard](docs/screenshots/dashboard.png)

<table>
  <tr>
    <td><img src="docs/screenshots/cases.png" alt="Case register" /><br/><sub><b>Case register</b>: search, filter by type, open a case</sub></td>
    <td><img src="docs/screenshots/register-case.png" alt="Register a new case" /><br/><sub><b>Register case</b>: one transaction across 4 tables</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/hearings.png" alt="Hearings" /><br/><sub><b>Hearings</b>: schedule, adjourn (fires the trigger), record a verdict</sub></td>
    <td><img src="docs/screenshots/analytics.png" alt="Analytics" /><br/><sub><b>Analytics</b>: 6 charts, the 12 course queries, PL/SQL procedures</sub></td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/screenshots/directory.png" alt="Court and people directory" width="50%" /><br/><sub><b>Directory</b>: courts, judges, lawyers and litigants</sub></td>
  </tr>
</table>

Contents:

1. [How to run it](#1-how-to-run-it)
2. [Quick answers for the viva](#2-quick-answers-for-the-viva)
3. [How the pieces fit together](#3-how-the-pieces-fit-together)
4. [File-by-file map](#4-file-by-file-map)
5. [Try it (demo script)](#5-try-it-demo-script)
6. [Simple on purpose](#6-simple-on-purpose)
7. [Licence](#7-licence)

See [`CHANGELOG.md`](CHANGELOG.md) for release notes.

---

## 1. How to run it

You need **Java 21** (JDK), **Maven**, and an **Oracle database**.

### Step 1: set up the database (pick one)

**A. Docker (easiest, what this project was tested with)**

```bash
bash db/setup-db.sh        # Mac / Linux
db\setup-db.bat            # Windows (Docker Desktop must be running)
```

This starts *Oracle Database Free 23ai* in a container, creates the user `judiciary` / `judiciary`,
and runs `db/Judiciary.sql` (12 tables, sample data, the function, 4 procedures and the trigger).
If Docker restarts, the container stops: run `docker start judiciary-db` and wait about a minute.

> The `judiciary` / `judiciary` login (and `oracle` for SYS inside the container) are throwaway defaults for a
> local Docker database bound to your own machine. They are not secrets; change them in the setup script and
> `db.properties` if you point the app at a shared database.

**B. Your own Oracle install (XE / Free, e.g. the one from the DBMS lab)**

1. Connect as `SYSTEM` and run `db/create_user.sql` (creates the `judiciary` user).
2. Connect as `judiciary` and run `db/Judiciary.sql`.
3. If your service name is `XEPDB1` (Oracle XE 21c), change `db.url` in
   `src/main/resources/db.properties` to `jdbc:oracle:thin:@//localhost:1521/XEPDB1`.

### Step 2: start the app

```bash
./run.sh          # Mac / Linux
run.bat           # Windows
# or directly:  mvn javafx:run
```

In IntelliJ / Eclipse, run **`com.nyayatrack.Launcher`**. Don't run `App` directly, see `Launcher.java`.

### Running the tests

96 JUnit tests in `src/test/java` click through every screen and check what is really stored in the
tables (cases, parties, lawyers, hearings, delays, verdicts), all against a real Oracle database.
They use a **separate test database** (Docker container `judiciary-test-db` on port 1522), so they never
change the demo data on port 1521. They reload `db/Judiciary.sql` into it themselves before they run.

```bash
db\setup-test-db.bat   # once: creates the test database (Docker Desktop must be running)
mvn test               # about 1.5 minutes; a few tests briefly open the app window
```

### Why Oracle?

The group's script is written in Oracle SQL and PL/SQL (`GENERATED ALWAYS AS IDENTITY`, `NVL`, `LISTAGG`,
`SYSDATE`, a PL/SQL function, procedures and a trigger). Using Oracle lets the app run the script and call
the PL/SQL code **without changing anything**. The only edit to the original script: the `-- id=1` style comments at
the end of the litigant/lawyer `INSERT` lines were removed, because SQL\*Plus treats a comment after `;` as part
of the statement and skipped those inserts.

---

## 2. Quick answers for the viva

| Teacher asks | Answer (file : line) |
|---|---|
| **Where does Java connect to the database?** | [`db/Database.java:39`](src/main/java/com/nyayatrack/db/Database.java#L39): `DriverManager.getConnection(url, user, password)` |
| Where are the URL / username / password? | [`src/main/resources/db.properties`](src/main/resources/db.properties), read at [`Database.java:22`](src/main/java/com/nyayatrack/db/Database.java#L22) |
| Where is the JDBC driver? | Declared in [`pom.xml`](pom.xml) (`ojdbc11`). It registers itself, so there's no `Class.forName` |
| **Where is a query run?** | [`CaseDao.java:35`](src/main/java/com/nyayatrack/dao/CaseDao.java#L35) `findAllCases()`: `prepareStatement` → `executeQuery()` (line 50) → `while (rs.next())` |
| Where is a `PreparedStatement` with `?` parameters? | [`CaseDao.java:81`](src/main/java/com/nyayatrack/dao/CaseDao.java#L81) `findActiveJudges(courtId)`: `ps.setInt(1, courtId)` |
| Where is an INSERT? | [`CaseDao.java:171`](src/main/java/com/nyayatrack/dao/CaseDao.java#L171) `registerCase(...)`: `executeUpdate()` at line 190 |
| Where is an UPDATE? | [`CaseDao.java:263`](src/main/java/com/nyayatrack/dao/CaseDao.java#L263) `completeHearing(...)` |
| **Where is a transaction (commit / rollback)?** | [`CaseDao.java:171`](src/main/java/com/nyayatrack/dao/CaseDao.java#L171) (register), [`:283`](src/main/java/com/nyayatrack/dao/CaseDao.java#L283) (adjourn), [`:345`](src/main/java/com/nyayatrack/dao/CaseDao.java#L345) (verdict). Each one calls `setAutoCommit(false)`, then `commit()`, or `rollback()` in the `catch` |
| Where are the 12 SQL queries from the DBMS project? | [`ReportDao.java:27-145`](src/main/java/com/nyayatrack/dao/ReportDao.java#L27), run by `runQuery()` at [line 149](src/main/java/com/nyayatrack/dao/ReportDao.java#L149). On screen: **Analytics → Course queries** |
| Where is the **PL/SQL function** called? | [`ReportDao.java:175`](src/main/java/com/nyayatrack/dao/ReportDao.java#L175): `CallableStatement` `{ ? = call get_total_delay(?) }`. It's also used inside a SELECT at [`CaseDao.java:39`](src/main/java/com/nyayatrack/dao/CaseDao.java#L39) |
| Where are the **stored procedures** called? | [`ReportDao.java:192`](src/main/java/com/nyayatrack/dao/ReportDao.java#L192) `callProcedure()`, which reads their `DBMS_OUTPUT` back into Java |
| Where does the **trigger** fire? | When `adjournHearing` inserts into `case_delays` ([`CaseDao.java:322`](src/main/java/com/nyayatrack/dao/CaseDao.java#L322)). The trigger is in [`db/Judiciary.sql:604`](db/Judiciary.sql#L604) and turns a Pending case into Active |
| **Where is the UI built?** | [`App.java:58`](src/main/java/com/nyayatrack/App.java#L58) `start()` builds the top bar ([`topBar()` line 118](src/main/java/com/nyayatrack/App.java#L118)) and the 5 pages (lines 90-96). Each page is a class in `ui/` with a `build()` method (e.g. [`CasesView.java:74`](src/main/java/com/nyayatrack/ui/CasesView.java#L74)) |
| How do you switch pages? | [`App.java:165`](src/main/java/com/nyayatrack/App.java#L165) `showPage(name)` puts the page in the window, highlights its top-bar link and calls its `refresh()` |
| Where is the `main` method? | [`Launcher.java:11`](src/main/java/com/nyayatrack/Launcher.java#L11) (and [`App.java:174`](src/main/java/com/nyayatrack/App.java#L174)) |
| Where does a button click go? | e.g. [`CasesView.java:121`](src/main/java/com/nyayatrack/ui/CasesView.java#L121) "Register case" → [`openRegisterForm()` line 172](src/main/java/com/nyayatrack/ui/CasesView.java#L172) → `Dialogs.form(...)` (line 241) → `caseService.register(form)` (line 247) → `CaseDao.registerCase` |
| Where is input validated? | [`CaseService.java:26`](src/main/java/com/nyayatrack/service/CaseService.java#L26) `register(...)`, then the database checks in `CaseDao` (judge belongs to the court, case still open, dates in order) |
| Where is the custom exception? | [`exception/InvalidCaseException.java`](src/main/java/com/nyayatrack/exception/InvalidCaseException.java). Thrown in `CaseService` and `CaseDao`. Inside the Register form it's shown in the form ([`Dialogs.java:65`](src/main/java/com/nyayatrack/ui/Dialogs.java#L65)); everywhere else as a red message in the corner by [`Ui.error()` line 258](src/main/java/com/nyayatrack/ui/Ui.java#L258) |
| Where is **inheritance**? | [`model/Person.java`](src/main/java/com/nyayatrack/model/Person.java) (abstract) ← `Judge`, `Lawyer`, `Litigant`. Each one overrides `getRole()` |
| Where is an **interface**? | [`ui/View.java`](src/main/java/com/nyayatrack/ui/View.java), implemented by all 5 pages. [`ui/Navigator.java`](src/main/java/com/nyayatrack/ui/Navigator.java), implemented by an **anonymous class** in [`App.java:66`](src/main/java/com/nyayatrack/App.java#L66), lets a page open another page (e.g. a case number opens its hearings) |
| Where are **records** used? | The `model/` data classes (e.g. `CaseRecord`, `Hearing`), plus `Charts.Slice` ([`Charts.java:22`](src/main/java/com/nyayatrack/ui/Charts.java#L22)) and the chart definitions `AnalyticsView.Metric` ([line 45](src/main/java/com/nyayatrack/ui/AnalyticsView.java#L45)) |
| Where are **collections** used? | `PriorityQueue` in [`PriorityService.java:72`](src/main/java/com/nyayatrack/service/PriorityService.java#L72). `LinkedHashMap` in [`ReportDao.java:25`](src/main/java/com/nyayatrack/dao/ReportDao.java#L25) and for cases per type in [`DashboardView.java:322`](src/main/java/com/nyayatrack/ui/DashboardView.java#L322). `HashMap` in [`CasesView.java:56`](src/main/java/com/nyayatrack/ui/CasesView.java#L56). `FilteredList` + `SortedList` for the case table ([`CasesView.java:54`](src/main/java/com/nyayatrack/ui/CasesView.java#L54), [:103](src/main/java/com/nyayatrack/ui/CasesView.java#L103)). `List`/`ArrayList` everywhere |
| Where is the priority score calculated? | [`PriorityService.java:24`](src/main/java/com/nyayatrack/service/PriorityService.java#L24) `score()`; ranking in `rank()` at [line 71](src/main/java/com/nyayatrack/service/PriorityService.java#L71). On screen: the Dashboard's review queue and priority table |
| Where is file I/O (CSV export)? | [`AnalyticsView.java:398`](src/main/java/com/nyayatrack/ui/AnalyticsView.java#L398) `exportCsv()`, which calls `Files.write` (line 414) |
| Where is the styling? | [`src/main/resources/style.css`](src/main/resources/style.css), loaded at [`App.java:108`](src/main/java/com/nyayatrack/App.java#L108). The colours are named once at the top of the file (`-nt-gold`, `-nt-cream`...) |
| Where are the tests? | `src/test/java`. Screens in `ui/*Test.java`, stored data in `dao/RegisterCaseTest.java` and `dao/HearingAndVerdictWritesTest.java` |

---

## 3. How the pieces fit together

```
 JavaFX page (ui/)            Service (service/)        DAO (dao/)                 Oracle
 ─────────────────            ──────────────────        ──────────                 ──────
 CasesView register form ─▶ CaseService.register() ──▶ CaseDao.registerCase() ──JDBC──▶ CASES, CASE_LITIGANTS...
 HearingsView buttons ────────────────────────────────▶ CaseDao.adjournHearing() ─JDBC──▶ HEARINGS, CASE_DELAYS (trigger)
 DashboardView ─────────▶ PriorityService.rank()  ◀── CaseDao.findAllCases() ◀─────  SELECT + get_total_delay()
 AnalyticsView, DirectoryView ─────────────────────▶ ReportDao.runQuery()   ──JDBC──▶  12 queries, PL/SQL, lists
                                                        │
                                           db/Database.getConnection()  ◀── db.properties

 App.java (window) ── top bar + one page at a time; pages ask it to switch through the Navigator interface
```

* **ui/** only builds pages and reacts to clicks. It never opens a connection itself (the Dashboard, Analytics
  and Directory keep the text of their read-only SELECTs and hand it to `ReportDao.runQuery()`).
* **service/** holds the rules (validation, priority score). It has no JavaFX and no SQL.
* **dao/** is the only package that talks to the database. Every method opens a connection with
  `Database.getConnection()` inside `try ( ... )` (try-with-resources), so connections close automatically.
* **model/** holds plain data classes (`record`s and the `Person` classes) passed between the layers.

---

## 4. File-by-file map

### Project root

| File | What it does |
|---|---|
| `pom.xml` | Maven file. Java 21, `javafx-controls` and `ojdbc11` (Oracle JDBC driver), plus `junit-jupiter` for tests only. `mvn javafx:run` starts the app, `mvn test` runs the tests |
| `run.sh` / `run.bat` | Start the app (`mvn javafx:run`) |
| `db/Judiciary.sql` | The group's DBMS script: 12 tables (line 40-153), sample data (157-338), 12 queries (342-515), function `get_total_delay` (523), procedures `get_court_delay_report` (547), `backlog_audit_report` (641), `get_litigant_history` (691), `get_hearing_documents` (743), trigger (604) |
| `db/setup-db.sh` / `db/setup-db.bat` | Starts Oracle in Docker and loads `Judiciary.sql` (the demo database, port 1521) |
| `db/setup-test-db.bat` | Creates the separate test database (port 1522) used by `mvn test` |
| `db/create_user.sql` | Creates the `judiciary` user on your own Oracle install |
| `src/main/resources/db.properties` | **Connection settings**: `db.url`, `db.user`, `db.password` |
| `src/main/resources/style.css` | The whole theme: colours, fonts, top bar, cards, tables, status badges, pop-up form |
| `src/test/resources/db.properties` | Connection settings for the tests (test database on port 1522) |

### `com.nyayatrack` (start-up)

| File : line | What it does |
|---|---|
| `Launcher.java:11` | `main()`. Calls `Application.launch(App.class)`. Run this one from an IDE |
| `App.java:58` | `start(Stage)`. Creates the DAOs and services once, the `Navigator` (line 66), the 5 pages (90-96), the pop-up layers (104), then the `Scene` and stylesheet (107-108) |
| `App.java:118` | `topBar()`: brand, the 4 page links, the data source (from `Database.describe()`, line 148) and the **Register case** button |
| `App.java:165` | `showPage(name)`: shows a page, highlights its link (the Directory highlights "Cases"), reloads its data |

### `db` (connection)

| File : line | What it does |
|---|---|
| `Database.java:22` | `loadSettings()` reads `db.properties` from the classpath |
| `Database.java:39` | **`getConnection()`**. The only `DriverManager.getConnection(...)` in the project |
| `Database.java:47` | `describe()` returns the user and URL; the top bar shows the service name under **DATA SOURCE** |

### `dao` (all SQL lives here)

**`CaseDao.java`** handles cases, hearings and verdicts

| Line | Method | SQL / what it does |
|---|---|---|
| 35 | `findAllCases()` | SELECT cases + court + judge + `get_total_delay(case_id)` + adjournment count |
| 67 | `findCourts()` | SELECT from `courts` (fills the Court drop-down) |
| 81 | `findActiveJudges(courtId)` | SELECT active judges of one court (`?` parameter) |
| 100 / 114 | `findLitigants()` / `findLawyers()` | Fill the party and lawyer drop-downs |
| 128 | `findHearings(caseId)` | SELECT hearings of one case |
| 152 | `findDelayReasons()` | SELECT from `delay_reasons` |
| 171 | **`registerCase(...)`** | **Transaction**: INSERT into `cases` (gets the new ID back with `getGeneratedKeys`, line 191), 2× `case_litigants`, 0-2× `case_lawyers`. Errors become clear messages: a duplicate case number (line 234), a court / judge / person that no longer exists (line 238) |
| 250 | `scheduleHearing(...)` | INSERT a `Scheduled` hearing. Not allowed if the case is Closed |
| 263 | `completeHearing(...)` | UPDATE a Scheduled hearing to `Completed` |
| 283 | **`adjournHearing(...)`** | **Transaction**: locks the hearing (`FOR UPDATE`, line 293), checks it is Scheduled and the new date is later, UPDATEs it to Adjourned, INSERTs into `case_delays` (line 322, **fires the trigger**), INSERTs the replacement hearing |
| 345 | **`recordVerdict(...)`** | **Transaction**: INSERT into `verdicts` and UPDATE the case to `Closed`. The verdict can't be dated before the filing date |
| 378 | `checkCaseIsOpen(...)` | Helper: the case must exist and not be Closed |
| 395 | `checkJudgeCanTakeCase(...)` | Helper: the judge must be Active and belong to the chosen court |

**`ReportDao.java`** handles reports and PL/SQL

| Line | What it does |
|---|---|
| 25-145 | `QUERIES`: the 12 analytical queries copied from `Judiciary.sql` Section 3 (Q1 at line 28 … Q12 at line 133) |
| 149 | `runQuery(sql)` runs any SELECT. Uses `ResultSetMetaData` to read column names, so one method serves the 12 queries, the Directory lists and the Dashboard / Analytics charts |
| 175 | `callGetTotalDelay(caseId)` calls the **PL/SQL function** with a `CallableStatement` |
| 192 | `callProcedure(call, arg)` calls a **PL/SQL procedure**. It turns on `DBMS_OUTPUT` (line 194), runs the procedure (197), then reads each printed line with `DBMS_OUTPUT.GET_LINE` (204) |

### `service` (rules, no SQL, no JavaFX)

| File : line | What it does |
|---|---|
| `CaseService.java:26` | `register(...)` validates the form: case-number format, type, filing date not in the future, court/judge chosen, different litigants and lawyers on each side. Upper-cases the case number, then calls `CaseDao.registerCase` |
| `PriorityService.java:24` | `score(...)` gives points for age (10/25/40), delay days (0/20/35) and adjournments (0/10/25), for a maximum of 100 |
| `PriorityService.java:57` | `level(score)`: 70+ High, 40-69 Medium, otherwise Low |
| `PriorityService.java:71` | `rank(...)` puts open cases in a `PriorityQueue` (highest score, then oldest filing date, then case number) and removes them in order |

With the sample data the queue comes out exactly as in the project report:
DHC/2019/0112 (100), MSC/2020/0347 (85), CHC/2021/0561 (85), PHC/2022/0203 (85), MSC/2023/0712 (70).

### `model` (data classes)

| File | What it is |
|---|---|
| `Person.java` | Abstract parent: `id`, `name`, abstract `getRole()` |
| `Judge.java`, `Lawyer.java`, `Litigant.java` | Subclasses of `Person` (inheritance + method overriding) |
| `CaseRecord.java` | One case as shown on screen (record). `isOpen()` = Pending or Active |
| `CaseRegistration.java` | The values typed into the "Register case" form |
| `Court.java`, `Hearing.java`, `DelayReason.java` | One row of the matching table |
| `PriorityResult.java` | Case + score + level |
| `QueryResult.java` | Column names + rows of any SELECT (used by Analytics, Directory and the Dashboard) |

### `exception`

| File | What it does |
|---|---|
| `InvalidCaseException.java` | Checked exception for mistakes the user can fix. Caught in every page and shown with `Ui.error()` (or inside the Register form) |

### `ui` (JavaFX pages, built in Java code with no FXML)

**Building blocks**

| File : line | What it does |
|---|---|
| `View.java` | Interface: `getView()` returns the page, `refresh()` reloads its data |
| `Navigator.java` | Interface: what a page may ask the window to do: `show(page)`, `openCase(id)`, `showCasesOfType(type)`, `registerCase()` |
| `Ui.java:42-111` | Text styles (`pageTitle`, `eyebrow`...), `card()`, `field()` (caption above an input) and `pill()` (the coloured status badges) |
| `Ui.java:69` | `spaced()`: JavaFX CSS has no letter-spacing, so the small capitals ("JUDICIAL CASE REGISTRY") get thin spaces between letters |
| `Ui.java:177` / `:187` | `column(...)` makes a text `TableColumn` from a lambda; `nodeColumn(...)` puts a badge or link in a cell |
| `Ui.java:203` | `autoHeight()` makes a table exactly as tall as its rows, so the page scrolls instead of the table |
| `Ui.java:228` | `fillTable(...)` fills a table from any `QueryResult`, with readable headers (`prettify`, line 245) |
| `Ui.java:253` / `:258` | `info()` / `error()`: green or red message in the bottom-right corner, the same on every page |
| `Dialogs.java:65` | `form(...)`: the pop-up form (used for **Register a new case**). If saving fails, the reason appears inside the form and it stays open |
| `Dialogs.java:113` | `toast(...)`: the corner messages; they fade out by themselves |
| `Charts.java:29` | `donut(...)`: the ring chart, drawn with JavaFX `Arc` shapes (no chart library) |
| `Charts.java:75` | `bar(...)`: name + value with a bar underneath (Dashboard delay reasons, Analytics charts) |
| `ScalesArt.java:26` | The gold scales of justice on the Dashboard, drawn with lines, ellipses and arcs |
| `Icons.java:68` | Small line icons (arrows, plus, scales) drawn from SVG paths |

**Pages**

| File : line | Page / what it does |
|---|---|
| `DashboardView.java:92` | **Dashboard** top: "The case register." heading, the scales, and the **review queue** (open cases by priority; arrows at line 141) |
| `DashboardView.java:170` | **Registry overview**: the cream panel with registered cases, cases per type (click a type to see those cases, line 215), open cases, high priority, recorded delay days |
| `DashboardView.java:238` / `:259` | **Case status** ring and **Common delay reasons** bars (their SQL is at line 40) |
| `DashboardView.java:274` | **Priority queue** table; a case number opens its hearings |
| `DashboardView.java:314` | `refresh()`: loads cases, ranks them with `PriorityService` (317), counts cases per type in a `LinkedHashMap` (322) |
| `CasesView.java:74` | **Case register**: filters (case number / court / judge search, type, status, court) above the table of all cases |
| `CasesView.java:143` | `applyFilter()` combines the filters on a `FilteredList` |
| `CasesView.java:172` | `openRegisterForm()`: the **Register a new case** pop-up. Choosing a court reloads the Judge list (line 205); saving goes through `CaseService` (line 247) |
| `HearingsView.java:55` | **Hearing management**: choose a case, see its hearings, then three cards: **Schedule hearing**, **Adjourn or complete**, **Record verdict** |
| `HearingsView.java:162` / `:176` / `:187` / `:201` | Schedule / mark completed / adjourn (calls `CaseDao.adjournHearing`, line 193) / record verdict (closes the case) |
| `DirectoryView.java:25` | **Court and people directory**: SQL for the Courts, Judges (with open-case count), Lawyers and Litigants lists |
| `AnalyticsView.java:61` | **Judicial analytics**: the SQL behind the 6 chart tabs (Court delays, Delay reasons, Judge workload, Case age, High delays, Case status) |
| `AnalyticsView.java:253` / `:280` | `drawBars()` draws the chosen tab; click a bar and `showDetail()` lists the cases behind it |
| `AnalyticsView.java:323` | **Course queries**: drop-down of the 12 queries, the SQL text and the result table |
| `AnalyticsView.java:341` | **PL/SQL function and procedures**: an ID box and one button per function / procedure (they run at lines 380 / 389) |
| `AnalyticsView.java:398` | `exportCsv()` saves the chart data or the query result as a UTF-8 CSV |

### `src/test/java` (JUnit tests)

| Folder | What it tests |
|---|---|
| `testsupport/` | Helpers: `TestDb` (reloads the test database; refuses to touch anything but port 1522), `Fx` (runs code on the JavaFX thread), `Find` (finds buttons and labels by their text) |
| `ui/` | Each page, clicked through against the test database: Dashboard totals, filters, the Register form, hearings, all 6 Analytics tabs, the 12 queries, the PL/SQL calls |
| `dao/` | What is really stored: case, parties, lawyers, hearings, delays, verdicts, and that refused or failed saves leave nothing behind |
| `AppTest.java` | The whole window: top-bar links, moving between pages, registering from the top bar |

---

## 5. Try it (demo script)

1. **Dashboard**: the review queue starts at **DHC/2019/0112 (100/100 priority)**; use the arrows to step through
   the 5 open cases. The **Registry overview** shows 8 registered cases (Civil 3, Criminal 3, Family 1,
   Constitutional 1), 5 open, 5 high priority and 1,867 recorded delay days. Click **Family** to jump to that case.
2. **Register case** (top bar): `DHC/2026/0901`, Civil, Delhi High Court, Justice R.K. Sharma, petitioner
   Ramesh Gupta, respondent State of Delhi. It appears in the Case register as **Pending**.
   Try the same litigant on both sides, or an existing number, to see the error inside the form.
3. Click the new case number to open it in **Hearings**. Schedule a hearing, select it in the table, pick a later
   date and a delay reason, then click **Adjourn hearing**. The delay is saved, a new hearing is scheduled, and the
   trigger turns the case **Active**.
4. Still in **Hearings**: choose a verdict date and type and click **Save verdict and close case**. The case becomes
   **Closed** and can't get new hearings.
5. **Analytics**: switch between the 6 chart tabs and click a bar to see the cases behind it. Under
   **Course queries**, pick any of the 12 queries or export it to CSV; under **PL/SQL**, click
   `backlog_audit_report` to see the procedure's output.
6. **Cases → Court and people directory**: the courts, judges (with open cases), lawyers and litigants.

To reset the sample data, run `bash db/setup-db.sh` (or `db\setup-db.bat`) again. It drops and recreates the tables.

---

## 6. Simple on purpose

* Database calls run on the JavaFX thread. The database is local and the data is small, so this keeps the code
  easy to follow. A bigger app would use a background `Task`.
* The UI is written in Java code instead of FXML, so every page can be read top-to-bottom in one file.
* The charts and the scales drawing use plain JavaFX shapes and layout boxes, not a chart library.
* The pop-up form and the messages are drawn inside the main window (`Dialogs.java`), so they match the theme
  instead of opening plain system dialog windows.
* No connection pool: each DAO method opens and closes its own connection.

---

## 7. Licence

The code is released under the [MIT License](LICENSE). The sample data in `db/Judiciary.sql` is made up for the
course project; the case numbers, judges and parties are illustrative and do not describe real cases.
