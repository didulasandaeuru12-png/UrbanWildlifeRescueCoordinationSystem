# Urban Wildlife Rescue Coordination System

A Java console application for recording urban wildlife rescue reports, assessing
their urgency, and coordinating available rescue teams.

## 1. Project overview

The system provides a command-line workflow for registering incidents, tracking
their status and priority, finding compatible rescue teams, assigning teams,
and generating operational reports. Incident and team records are stored in
CSV files under the `data` directory.

## 2. Problem statement

Wildlife rescue reports can arrive with different levels of urgency, animal
needs, locations, and equipment requirements. Without a shared process, reports
can be difficult to validate, prioritize, match to capable teams, and track
through completion. This application provides a small coordination system for
those tasks using validated records, priority scoring, team capability matching,
and file-based persistence.

## 3. Main features

- Report incidents involving birds, reptiles, and mammals.
- Validate animal details, location, count, danger indication, requirements,
  and reporter contact information.
- Verify reporter phone numbers with a six-digit console demo OTP before saving.
- Assign a unique incident ID and calculate priority automatically.
- Filter and view incidents by priority or pending status.
- Register rescue teams with supported animal categories, skills, equipment,
  and simultaneous-incident capacity.
- Search for suitable teams and rank matches by workload and capacity.
- List all currently available rescue teams.
- Assign a selected team and track team workload and incident status.
- Save and reload incident and team CSV data.
- Generate completed, pending, assigned/in-progress, and priority-summary
  report files in `data/reports`, optionally filtered to one report date and
  displayed in the console.
- Confirm status changes and record a reason when rejecting a task.
- Process reports, priority calculations, and team searches using an
  `ExecutorService`; the console application shuts it down on exit.
- Report validation, matching, and file errors with meaningful exceptions and
  console messages.

Priority scoring is configurable. The default score gives Injured and Trapped
conditions 4 points, Displaced 2, and Abandoned 1; immediate danger adds 4,
2–4 animals add 1, and 5 or more add 2. Thresholds are Critical at 8, High at
5, Medium at 2, and Low below 2. No environmental risk is inferred from a
location unless location-risk points are explicitly configured.

## 4. Technologies used

- Java 25
- Apache Maven
- JUnit 5.10.2 for tests
- Java standard library: collections, concurrency utilities, NIO file
  operations, and console I/O
- UTF-8 CSV and text files for persistence and reports

There are no third-party runtime dependencies. JUnit is a test-scope dependency.

## 5. Project structure

The source roots use Maven's standard `src/main/java` and `src/test/java`
directories.

```text
UrbanWildlifeRescueCoordinationSystem/
├── pom.xml
├── README.md
├── data/
│   ├── incidents.csv       # Sample incidents; updated by the app
│   ├── teams.csv           # Sample teams; updated by the app
│   ├── users.csv           # Login accounts (salted password hashes)
│   └── reports/            # Generated text reports
├── docs/
│   └── TEST_REPORT.md
└── src/
    ├── main/
    │   │   └── java/main/
    │   │       ├── Main.java
    │   │       ├── cli/          # Console application, role menus, input and output
    │   │       ├── concurrent/   # ExecutorService-based incident processing
    │   │       ├── exception/    # Domain, validation, CSV and file exceptions
    │   │       ├── io/           # FileManager and CSV persistence
    │   │       ├── model/        # Animal hierarchy, incidents, teams and enums
    │   │       ├── service/      # Validation, managers, matching, scoring, reports
    │   │       └── user/         # User accounts and role types
    │   └── test/
    │       └── java/test/        # JUnit 5 tests
```

At startup, choose public incident reporting to continue without logging in,
or choose staff/rescue login. `AuthService` checks salted PBKDF2 password
hashes in `data/users.csv` and identifies the account role. Authenticated users
receive role-specific menus: staff can report and review incidents and generate
reports; coordinators can review incidents, register teams, make assignments,
and generate reports; rescue team members can
use the shared `member` account to view and update active assignments across
all teams. Only rescue team members can update rescue status. All rescue team members use the same username and password, so the
application does not distinguish individual members or restrict the shared
account to one team's assignments. Public reporters can submit an incident
without an account.

## 6. Prerequisites

- JDK 25 (the project compiles with Java release 25).
- Apache Maven installed and available as `mvn` on `PATH`.
- A terminal opened in the project root when building or running from source.

The packaged runnable JAR requires Java 25 to run. Building from source or
running tests additionally requires JDK 25 and Apache Maven. The incident and
team CSV files include sample records so you can explore the menus and team
matching immediately. Back up or clear these examples before using the files
for real rescue records. The user CSV stores usernames, Base64-encoded salts,
PBKDF2-HMAC-SHA256 password hashes and roles. The included demo accounts are:

| Username | Password | Role |
| --- | --- | --- |
| `staff` | `Staff123!` | Organization staff |
| `coordinator` | `Coordinator123!` | Rescue coordinator |
| `member` | `Member123!` | Rescue team member |

Replace these demo accounts before using the application with real users. The
console currently reads the password as visible text.

## 7. Maven setup

The Maven configuration defines:

- Java release 25.
- `src/main/java` as the main source directory.
- `src/test/java` as the test source directory.
- JUnit Jupiter 5.10.2.
- Maven Compiler Plugin 3.15.0 and Surefire Plugin 3.5.2.

Compile the project and run the complete test suite:

```powershell
mvn clean test
```

## 8. How to run the application

Build the executable JAR from the project root:

```powershell
mvn clean package
```

Run the packaged application from the project root so its relative `data`
directory is found:

```powershell
java -jar target\urban-wildlife-rescue-coordination-system-1.0-SNAPSHOT.jar
```

The application has no third-party runtime dependencies. A Java 25 runtime is
enough to run the packaged JAR; Maven and a JDK are needed to build or test it.

The coordinator menu provides incident reporting and review, team registration
and search, assignment, report generation, and logout/exit. Staff also cannot
update rescue status. Only the rescue team menu provides the status update
action; its shared account can update active assignments across teams. Public
reporting offers incident submission and exit.

Follow the prompts for each operation. Blank required fields, numeric bounds,
animal types, category lists, equipment syntax, and enum values are validated
and reprompted. Invalid main-menu selections and domain or persistence errors
are reported without terminating the application. An unrecoverable console
read error is reported and exits cleanly. Report, priority, and team-search
tasks are submitted to the incident processor.

The processor uses a fixed worker count and a bounded pending queue (256 tasks
by default; configurable through its constructor). If the queue is full, the
submitting thread runs that task as back-pressure rather than silently dropping
work. Incident and animal state access is synchronized; coordination changes
follow a consistent manager → incident → team lock order. Team matching takes
an incident snapshot before locking teams, and assignment rechecks capability
and capacity while holding the team lock.

## 9. CSV file information

The application uses UTF-8 CSV files. The header names and order must match
exactly.

### `data/incidents.csv`

Current header (older 14-column and pre-reservation 16-column files are also accepted):

```text
incidentId,animalId,animalType,species,animalAge,animalCondition,location,animalCount,immediateDanger,specialRequirements,reporterContact,priority,status,assignedTeamId,reportedDate,rejectionReason,reservedEquipmentIds
```

Example:

```csv
INC-1001,A-000001,Bird,Hornbill,2,Injured,"Colombo, 07",1,true,skill:climbing,+94771234567,CRITICAL,PENDING_ASSIGNMENT,,2026-11-27,
```

`animalType` is `Bird`, `Reptile`, or `Mammal`. `immediateDanger` is `true` or
`false`. Priority and status values may be stored as enum names or recognized
display values. Leave `assignedTeamId` empty while the incident is unassigned;
otherwise it must reference a team in `teams.csv`.
`reportedDate` uses `YYYY-MM-DD` and supports date-filtered reports. `rejectionReason`
stores the explanation entered when an assigned task is rejected. `reservedEquipmentIds`
stores semicolon-separated equipment IDs reserved for an active assignment. The
team CSV equipment quantity is reduced while an item is reserved and restored
when the incident is unassigned, completed, or rejected. Older 14-column and
16-column incident files remain readable. The OTP shown
in the console is for coursework demonstration and does not send an SMS.

### `data/teams.csv`

Header:

```text
teamId,teamName,supportedAnimalCategories,rescueSkills,equipment,maxSimultaneousIncidents,currentWorkload,status,members
```

Example:

```csv
T-001,Urban Bird Team,Bird,climbing,"T-001-E1|Carrier|Safe animal transport|1",3,0,AVAILABLE,
```

Supported categories and skills are separated by semicolons. Equipment entries
are semicolon-separated and use `equipmentId|name|usage|quantity`. Member entries
are semicolon-separated and use `memberId|name|position|phone`. Because these
inner formats use `;` and `|` as delimiters, those characters and line breaks
are not allowed inside the corresponding team values. Commas and quotation
marks are escaped using standard CSV quoting.

Load teams before incidents because assigned incidents refer to team IDs. The
application does this during startup. `FileManager` writes CSV updates through
temporary files and atomic replacement where the file system supports it. A
shared normalized-path lock serializes CSV reads and read-modify-write operations
across `FileManager` instances in this JVM, preventing concurrent writers from
overwriting one another's records. This does not make an operation spanning both
CSV files transactional: a failure between incident and team file replacements
can still leave assignment and workload data inconsistent. The path locks are
also process-local and do not coordinate separate application processes.

## 10. Testing instructions

Run all unit and integration tests:

```powershell
mvn clean test
```

Tests use JUnit 5 and temporary directories for file operations. They cover
models, input validation, priority calculation and sorting, team matching and
assignment, CSV loading/saving, reports, exception handling, concurrent
processing, application restart, and console workflows. The latest documented
test run is in [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md).

## 11. Main OOP concepts demonstrated

- **Abstraction:** `Animal` defines shared animal data and an abstract animal
  type.
- **Inheritance:** `Bird`, `Reptile`, and `Mammal` extend `Animal`.
- **Polymorphism:** Services and incidents use the shared `Animal` type while
  concrete subclasses provide their animal type.
- **Encapsulation:** Model fields are private and accessed through validated
  methods.
- **Composition/association:** An incident refers to an animal and may refer to
  an assigned rescue team; teams contain members and equipment.
- **Enums:** Animal conditions, priorities, incident statuses, team statuses,
  and roles are represented with enum types.
- **Separation of concerns:** The CLI handles prompts and display; services
  handle validation, priority calculation, matching, coordination, and report
  generation; `FileManager` handles CSV persistence.
