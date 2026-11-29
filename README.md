# ⚖ Courtroom Management System

A desktop application built with **Java 21, JavaFX and MySQL (JDBC)** that runs the everyday work of a district court: lawyers file cases online, the Registrar checks and registers them, hearings are scheduled without clashes, judges record orders from the cause list, and every case keeps its full history until judgment.

Mini-project for **UCS553 – Enterprise Web Application**.

![Registrar dashboard](docs/screenshots/registrar-dashboard.png)

---

## Contents

- [Who uses it](#who-uses-it)
- [How a case moves through the system](#how-a-case-moves-through-the-system)
- [Screenshots](#screenshots)
- [Features](#features)
- [Syllabus coverage](#syllabus-coverage)
- [Tech stack](#tech-stack)
- [Project structure](#project-structure)
- [Database design](#database-design)
- [How to run](#how-to-run)
- [Sample logins and data](#sample-logins-and-data)
- [Tests](#tests)
- [Limitations and future scope](#limitations-and-future-scope)

---

## Who uses it

| Role | What they do |
|---|---|
| **Registrar** | Runs the court office: manages judges, lawyers and courtrooms, checks new filings, registers cases, schedules hearings, publishes the cause list, views reports and backs up decided cases |
| **Judge** | Hears the cases on the cause list, records orders and next dates, reserves and delivers judgments |
| **Lawyer** | Files cases with parties and documents, corrects returned filings, follows hearing dates and reads orders |
| **Public** | Anyone can check the status of a case by its number from the login screen, without an account |

## How a case moves through the system

```mermaid
flowchart LR
    A[Lawyer files case] --> B{Registrar scrutiny}
    B -- defects --> C[Returned to lawyer]
    C -- corrected --> B
    B -- in order --> D[Registered<br/>case number + judge + first hearing]
    D --> E[Hearing on cause list]
    E -- adjourned / next date --> E
    E -- arguments complete --> F[Judgment reserved]
    E -- decided --> G[Disposed]
    F -- judgment delivered --> G
```

## Screenshots

**Login screen with the public case look-up:** anyone can check a case's stage, next hearing and courtroom without an account.

![Login and public case status](docs/screenshots/login-case-status.png)

**Registrar dashboard:** pending cases, today's hearings, the scrutiny queue and who is sitting in each courtroom.

![Registrar dashboard](docs/screenshots/registrar-dashboard.png)

**Allot courtrooms:** the Registrar chooses which judge presides in each courtroom, one judge per courtroom. Judges without a courtroom are listed on the right.

![Allot courtrooms](docs/screenshots/allot-courtrooms.png)

**Judge dashboard:** today's cause list, hearings in the coming week and judgments still to be delivered.

![Judge dashboard](docs/screenshots/judge-dashboard.png)

**Record order:** from the cause list the judge writes the order, picks the outcome and chooses the next date. Only slots where the judge, courtroom and lawyer are all free are offered.

![Record order](docs/screenshots/judge-record-order.png)

## Features

**Login**
- Full-window court design with live figures, court-in-session status and the next hearings on today's cause list
- Role tabs (Registrar, Judge, Lawyer), salted SHA-256 passwords, "remember me" stored with object serialization
- Public case-status look-up without signing in

**Registrar**
- Dashboard: pending cases, today's hearings, scrutiny queue, courtroom use, cases by type
- **Judges / Lawyers**: live search, filters, add/edit with validation, reset password, activate/deactivate, CSV import of lawyers
- **Courtrooms**: add, edit, close/reopen, presiding judge, today's load
- **Allot courtrooms**: choose which judge presides in each courtroom (one judge per courtroom at a time, any number of judges in the pool). Choosing a judge who already has a room moves them; the courtroom keeps its cases, so pending cases and upcoming hearings move to the new judge in one transaction. A courtroom with pending work cannot be left without a judge
- **Scrutiny**: review a filing with its parties and documents, then register it (automatic case number such as `CS/101/2026`, judge, first hearing in a free slot) or return it with the defects
- **Hearings**: diary with filters; list, move or cancel hearings. Every booking is checked so that no judge, courtroom or lawyer is double-booked, and Sundays, holidays and full courtrooms are refused
- **Cause list**: any day and courtroom, exported as a printable text file or CSV
- **Reports**: bar and pie charts, judge workload, audit log, CSV export, backup of decided cases to a `.ser` archive and a viewer to open it again

**Judge**
- Dashboard: today's hearings, the coming week, judgments to write
- **Cause list** for any day with **Record order**: order text (with ready-made templates), outcome, and the next date picked from free slots
- **My cases**, **Reserved judgments** (deliver judgment) and a three-week **Calendar**

**Lawyer**
- Dashboard: active cases, hearings this week, returned filings with the reasons
- **File a new case**: type, details, urgent flag, any number of petitioners and respondents, documents by drag and drop
- **Returned filings**: correct and refile using the same form
- **My cases**, **Hearings** (30-day diary) and a searchable **Orders** feed

**Everywhere**: a case file window with overview, parties, hearings, orders and documents; background loading so the window never freezes; toast notifications; activity logged to `logs/court.log`.

## Syllabus coverage

| Unit | Topic | Where it is used |
|---|---|---|
| **1** | Packages, project structure | `com.court.model`, `dao`, `dao.impl`, `service`, `controller`, `ui`, `util`, `exception`, `dto` |
| | Classes and objects, encapsulation | `CourtCase` (status only changes through `moveTo()`), `Courtroom`, `Party` |
| | **Abstract class, inheritance** | `User` → `Registrar`, `Judge`, `Lawyer`; `DashboardController` → three dashboards; `JdbcSupport` → all DAOs |
| | **Polymorphism** | `user.getDashboardFxml()` opens a different screen per role |
| | **Interfaces** | `GenericDao<T, ID>`, `UserDao`, `CaseDao`, `HearingDao` … and their `impl` classes; functional interfaces `SqlWork`, `RowMapper`, `SaveAction` |
| | static vs instance | `SessionManager`, `AppConfig`, `SceneManager` (static); services and DAOs (instance) |
| | Access modifiers | private fields, protected members in `User`, `DashboardController`, `JdbcSupport` |
| | Build tool | Maven (`pom.xml`) with JavaFX, Ikonli, MySQL driver and JUnit |
| **2** | Exception hierarchy, custom exceptions | `ValidationException` ← `ScheduleConflictException`, `InvalidStatusTransitionException`; `AuthenticationException` (checked); `DataAccessException` (unchecked, wraps `SQLException`) |
| | ArrayList / LinkedHashMap / TreeMap / EnumMap | DAO results; cause list grouped by room; hearings per day; counts per status |
| | **HashSet** | `ScheduleRules` – clash detection with keys like `J2@10:30`; `AllocationRules` – a judge chosen for two courtrooms |
| | **HashMap** | judge per courtroom, case counts per type |
| | **Iterator** | `UserService.importLawyers()` removes blank and header lines while looping |
| | **Comparator** | `CauseListService.BY_ROOM_THEN_TIME`, `DashboardDaoImpl` hearing order, sorting users by name |
| | **Generics** | `GenericDao<T, ID>`, `TableFilter<T>`, `BackgroundTask.run(Callable<T> …)`, `UiFactory.textColumn(TableColumn<T,String> …)` |
| | Objects, Optional, Math | `Objects.requireNonNull/equals/hash`; `Optional` from `findById/findByUsername`; `Math.round` for rates and averages |
| | LocalDate / LocalTime | hearing dates and slots, `ChronoUnit.DAYS.between`, `CourtClock`, holidays |
| **3** | **Byte streams** | `DocumentService.copyBytes()` – uploaded PDFs/images copied with `FileInputStream`/`FileOutputStream` |
| | **Character streams** | `CauseListService` and `ReportService` write with `BufferedWriter`; CSV import reads with `BufferedReader` |
| | **Serialization** | `BackupService` archives decided cases (`ObjectOutputStream`) and reads them back; `RememberMeStore` |
| | Logging | `java.util.logging` configured by `logging.properties` → `logs/court.log` |
| | Properties files | `db.properties`, `app.properties`, optional `db.local.properties` read by `AppConfig` |
| **4** | JDBC architecture | `DBConnection` → `DriverManager` → MySQL Connector/J |
| | INSERT / UPDATE / DELETE / SELECT | all DAO classes, always with `PreparedStatement` and `ResultSet` |
| | **Transactions** | `DBConnection.inTransaction()`: registering a case (case + first hearing), recording an order (order + hearing + case + next hearing), filing (case + parties + documents), saving a judge (users + judges), re-allotting courtrooms (judges + cases + hearings) |
| | **DAO pattern** | interfaces in `dao`, JDBC code in `dao.impl`; controllers never contain SQL |
| **5** | Application lifecycle | `Main.init()` (config, database check), `start()`, `stop()` |
| | Stage, Scene, Scene Graph | `SceneManager` switches scenes in one stage; `CourthouseGraphic` draws with shapes |
| | Layouts | BorderPane (dashboards), HBox/VBox everywhere, GridPane (forms, `FormDialog`), StackPane (login layers, badges), FlowPane (calendar) |
| | Controls | Label, TextField, PasswordField, TextArea, CheckBox, ComboBox, DatePicker, ToggleButton, Button, ProgressBar, TabPane |
| | Tables and lists | TableView on every list screen, ListView for orders and activity, custom cell factories |
| | Events and listeners | button handlers, live search, selection listeners, drag and drop, double-click to open |
| | Validation and feedback | red fields and messages, dialogs that stay open on errors, confirmations, toasts |

## Tech stack

| Part | Technology | Version |
|---|---|---|
| Language | Java (JDK) | 21 |
| User interface | JavaFX (OpenJFX), FXML, CSS | 21.0.5 |
| Icons | Ikonli – Feather and Material Design packs | 12.3.1 |
| Database | MySQL | 8 |
| Database access | JDBC with MySQL Connector/J, DAO pattern | 8.4.0 |
| Build | Maven, javafx-maven-plugin | 3.9+, 0.0.8 |
| Logging | java.util.logging | built into Java |
| Tests | JUnit | 5.10.2 |
| Fonts | Inter (text), Source Serif 4 (headings) | optional, see below |

## Project structure

```
src/main/java/com/court/
 ├── Main.java, Launcher.java   application start
 ├── model/        User, Registrar, Judge, Lawyer, CourtCase, Party, Hearing, CourtOrder, CaseDocument, enums
 ├── dto/          records that carry screen data (HearingRow, CaseSummary, DashboardStats ...)
 ├── dao/          DAO interfaces (GenericDao<T, ID> ...)
 │   └── impl/     JDBC implementations on top of JdbcSupport
 ├── service/      business rules: CaseService, HearingService, ScheduleRules, UserService, BackupService ...
 ├── controller/   JavaFX controllers, one per screen
 ├── ui/           reusable UI: FormDialog, TableFilter, SlotPicker, CaseDetailsDialog, CourthouseGraphic ...
 ├── exception/    custom exceptions
 └── util/         DBConnection, AppConfig, PasswordUtil, Validators, SceneManager, UiFactory ...
src/main/resources/
 ├── view/         FXML screens
 ├── css/style.css theme
 └── *.properties  database, app and logging settings
src/test/java/     JUnit tests
database/
 ├── schema.sql, seed.sql
 ├── sample-documents/sample-petition.pdf
 └── sample-lawyers-import.csv
```

## Database design

```mermaid
erDiagram
    USERS ||--o| JUDGES : "is a"
    USERS ||--o| LAWYERS : "is a"
    COURTROOMS ||--o| JUDGES : "presided by"
    USERS ||--o{ CASES : "files (lawyer)"
    USERS ||--o{ CASES : "hears (judge)"
    COURTROOMS ||--o{ CASES : "assigned"
    CASES ||--|{ PARTIES : has
    CASES ||--o{ HEARINGS : "listed for"
    COURTROOMS ||--o{ HEARINGS : "held in"
    CASES ||--o{ ORDERS : has
    HEARINGS ||--o| ORDERS : "results in"
    CASES ||--o{ DOCUMENTS : has
    USERS ||--o{ AUDIT_LOG : performs
```

Tables: `users`, `judges`, `lawyers`, `courtrooms`, `cases`, `parties`, `hearings`, `orders`, `documents`, `holidays`, `notifications`, `audit_log` (see `database/schema.sql`).

## How to run

**Requirements:** JDK 21 or newer, MySQL 8, Maven (IntelliJ IDEA includes Maven).

1. **Create the database** (from the project folder):
   ```bash
   mysql -u root -p < database/schema.sql
   mysql -u root -p courtroom_db < database/seed.sql
   ```
   On a Mac with the MySQL installer, use `/usr/local/mysql/bin/mysql` instead of `mysql`.
2. **Database password**: `db.properties` uses user `root`, password `root`. If yours is different, create `db.local.properties` in the project folder (it is ignored by Git):
   ```properties
   db.password=your_password
   ```
3. **Run**:
   ```bash
   mvn clean javafx:run
   ```
   In IntelliJ: Maven panel → Plugins → javafx → **javafx:run**.

The sample data uses dates relative to the day you load it, so re-run both SQL scripts whenever you want fresh "today" hearings.

**Fonts (optional):** the theme uses **Inter** and **Source Serif 4**, both free from [Google Fonts](https://fonts.google.com). Install them on your computer for the intended look; without them the app falls back to the system font and Georgia, and works the same.

## Sample logins and data

| Role | Username | Password |
|---|---|---|
| Registrar | `registrar` | `admin123` |
| Judge | `judge1` … `judge4` (one per courtroom), `judge5` (no courtroom yet) | `judge123` |
| Lawyer | `lawyer1` … `lawyer8` | `lawyer123` |

- 56 cases at every stage and about 125 hearings with orders: hearings listed for today in all four courtrooms, and more spread over the next three weeks (never on a Sunday), so every judge's calendar has work in it
- Try **Allot courtrooms**: give `judge5` (Justice Harjeet Brar) a courtroom, or swap two judges, and see the cases move
- Try the public look-up with case number `CS/101/2026`
- Try **Lawyers → Import from CSV** with `database/sample-lawyers-import.csv` (the last line is deliberately invalid, to show the error report)
- Sample documents open `database/sample-documents/sample-petition.pdf`

Files the app creates while running (all ignored by Git): `logs/court.log`, `documents/` (uploads), `reports/` (exports), `backups/` (archives).

## Tests

```bash
mvn test
```

36 JUnit tests cover clash detection and scheduling rules, courtroom allocation rules, case status transitions, case numbering, input validation, password hashing, the court clock, byte-stream copying, CSV quoting and the serialization round trip of the case archive.

## Limitations and future scope

The project models the core workflow of a single district court. A production court system (such as India's eCourts Case Information System) would also need:

| Area | Current project | Real-world system |
|---|---|---|
| Cause list | Fixed 30-minute time slots, up to 12 cases per courtroom per day | 40–100+ cases per court listed by item number, called in turn, with the purpose of each hearing |
| Advocates | One lawyer per case (the one who filed it) | Advocates for both sides, several per party, change of advocate, party in person |
| Judges and courtrooms | One judge per courtroom at a time; the Registrar re-allots courtrooms and cases follow the courtroom | Division and full benches, link judges during leave, dated transfer orders, vacation benches, shared rooms |
| Case structure | One sequence of hearings per case | Interim applications (bail, stay, injunction) with their own orders; connected cases heard together |
| Notices and attendance | Not tracked | Service of notice and summons, attendance at each hearing, ex parte proceedings |
| Deployment | Desktop app for one computer at a time | Web-based, central server, many users at once, database-level locking |
| Legal validity and security | Plain orders, salted SHA-256 passwords | Digitally signed orders, certified copies, bcrypt/Argon2, two-factor login, court staff roles |
| Court hierarchy | Single court | Appeals, transfers between courts, links to the High Court |
| Integrations | None | Unique CNR case number, National Judicial Data Grid, e-payment of court fees, SMS alerts, police and prison systems, video-conference hearings |
| Other | English only; holidays from sample data; search by case number | Regional languages, court vacations, search by party, advocate or FIR, courtroom display boards, pendency-by-age reports |

**Next improvements that fit the current design:** a database-level guard against double-booking, an advocate for the respondent, the purpose of each hearing on the cause list, link judges for judges on leave, and letting lawyers withdraw a filing before it is registered.
