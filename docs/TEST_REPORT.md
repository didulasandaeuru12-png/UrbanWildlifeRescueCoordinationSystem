# Urban Wildlife Rescue Coordination System — Test Report

**Test results recorded:** 2026-11-28 (based on the saved Surefire XML report timestamps)
**Command listed in the original report:** `mvn clean verify` (not rerun during this review; Maven is unavailable in the current environment)
**Verified test result:** 101 tests; 0 failures, 0 errors, 0 skipped, according to the saved Surefire XML reports.
**Build status:** Not independently verified during this review. The saved Surefire reports confirm the test results, but do not by themselves confirm the full Maven `verify` lifecycle completed successfully.

| Test ID | Test description | Input | Expected result | Actual result | Status |
|---|---|---|---|---|---|
| SYS-01 | Incident reporting | Bird/Hornbill, age 0, injured, Colombo, 1 animal, immediate danger Yes, valid contact | Validate and store a new incident with a generated ID | `INC-000001` was created, classified Critical, and saved | PASS |
| SYS-02 | Input validation | Empty/short location, count 0, invalid animal type, invalid contact | Reject invalid values and do not store an invalid incident | Expected validation exceptions were raised; manager count remained 0 for rejected creation | PASS |
| SYS-03 | Priority calculation | Injured animal, one animal, immediate danger Yes, unknown location | Score 8; priority Critical; update incident priority | Score was 8 and both returned and stored priority were Critical | PASS |
| SYS-04 | Priority sorting | Insert High-1, Low, Critical, High-2, Medium | Critical, High-1, High-2, Medium, Low; stable order for equal priorities | Returned order matched; equal-priority incidents retained insertion order | PASS |
| SYS-05 | Team matching | Bird incident requiring climbing and carrier; test suitable, wrong-category, and missing-equipment teams | Return only suitable teams, ranked by workload; empty result when none match | Only the compatible team was returned; unsuitable and unavailable teams were excluded | PASS |
| SYS-06 | Team assignment | Pending Bird incident and available Bird team with matching capability | Assign team once, set Assigned status, increment workload; release workload on completion | Incident and team state updated; duplicate/invalid assignments did not mutate state; completion released capacity | PASS |
| SYS-07 | CSV loading and saving | Valid/invalid incident and team CSVs; save incident, team, assignment, and status | Validate headers/records, preserve existing data, reject duplicates, reload saved state | Valid records round-tripped; malformed and duplicate data produced expected exceptions | PASS |
| SYS-08 | Report generation | Completed, pending, assigned, in-progress incidents, and empty datasets | Generate readable status and priority reports; handle empty data and write failures | Report contents and counts matched; empty and file-error cases were handled | PASS |
| SYS-09 | Exception handling | Duplicate IDs, unavailable/incompatible teams, missing equipment, malformed CSV, invalid report values | Throw the relevant custom/domain exception with a useful message | Expected exceptions were asserted across incident, matcher, validator, and file tests | PASS |
| SYS-10 | Concurrent processing and persistence | Multiple reports, simultaneous assignments, priority calculations, team searches, and concurrent CSV readers/writers | Tasks overlap; workload stays within capacity; task failures are observable; CSV rows are preserved and remain parseable | Barrier-based tests confirmed overlap; competing assignments stayed within capacity; concurrent reports were saved and displayed after restart; separate FileManager instances preserved all incident/team rows during concurrent reads | PASS |
| SYS-11 | Restart and persistence | Save an incident and team, restart the default app with the same temporary data directory | Reload and display saved incidents and teams, including assigned status/workload | Restarted application displayed saved records; assigned incident and team workload reloaded correctly | PASS |
| SYS-12 | Complete end-to-end workflow | Report Bird incident → validate → calculate priority → search → assign → update status → save → reload | Persisted incident has expected priority, assigned team, status, and workload | Critical incident was assigned, moved to In Progress, and reloaded with team workload 1 | PASS |
| SYS-13 | Pending Assignment workflow | Report a Bird incident requiring climbing with no registered teams; search and view pending incidents | No match; incident stays unassigned and Pending Assignment in memory and CSV | Search reported no suitable teams; incident remained pending after CSV reload | PASS |
| SYS-14 | Console navigation and input recovery | Exercise all 11 menu options; submit non-numeric, out-of-range, blank, and malformed values; repeat actions; end input or simulate a read error | Workflows continue after recoverable input errors; invalid values do not create partial records; EOF and read errors exit without looping | Scripted CLI tests covered all options, prompt retries, repeated views, invalid assignment, EOF, and read failure; all assertions passed | PASS |
| SYS-15 | Persistence failure rollback | Simulate team CSV update failures during assignment and completion | Keep in-memory and persisted incident/team state consistent; report the failure and continue the CLI | Assignment and status were restored in memory and incidents CSV; unchanged atomic team CSV records reloaded with their prior workload | PASS |
| SYS-16 | Locale-independent restart | Load incidents and teams with Turkish as the default JVM locale | Animal types, conditions, priorities, statuses, and roles parse consistently | CSV records and enum values loaded with the expected types and states | PASS |
| SYS-17 | Priority recalculation and rollback | Change an incident's animal condition; simulate a priority-calculation failure | Recalculate priority after a valid change; restore the original condition and priority if recalculation fails | Priority reflected the new condition; failed recalculation left the incident unchanged | PASS |
| SYS-18 | Temporary CSV cleanup | Cause CSV serialization to fail after creating its temporary output file | Do not leave a partial destination or temporary CSV behind | Destination and temporary file were absent after failure | PASS |
| SYS-19 | Stable incident and team IDs | Attempt to change IDs after registering the objects with their managers | Preserve map keys and reject identity mutation | Both ID changes were rejected; each manager still retrieved its registered object | PASS |
| SYS-20 | Terminal incident status | Complete an assigned incident and reject a pending incident; attempt to reopen either | Keep completed/rejected incidents terminal and preserve released team capacity | Reopening was rejected; terminal statuses and team workload remained unchanged | PASS |
| SYS-21 | Application startup and shutdown | Launch `main.Main` with menu choice 11 | Display the main menu, exit normally, and close the incident processor | Menu displayed, `Goodbye.` printed, and Java exited with code 0 | PASS |

## JUnit suite results

| Test class | Tests | Failures | Errors |
|---|---:|---:|---:|
| `CliAppTest` | 15 | 0 | 0 |
| `ConcurrencyTest` | 11 | 0 | 0 |
| `FileManagerTest` | 18 | 0 | 0 |
| `IncidentManagerTest` | 18 | 0 | 0 |
| `IncidentValidatorTest` | 7 | 0 | 0 |
| `ModelTest` | 9 | 0 | 0 |
| `PriorityCalculatorTest` | 11 | 0 | 0 |
| `ReportGeneratorTest` | 5 | 0 | 0 |
| `TeamMatcherTest` | 7 | 0 | 0 |
| **Total** | **101** | **0** | **0** |

Tests use JUnit 5, temporary directories for file operations, and scripted console
input for application workflows. No test writes to the project's real `data`
directory. Runtime type checks prevent unsupported `Animal` subclasses from being
copied into supported model types. Test IDs are deterministic, and the CSV failure
test verifies temporary-file cleanup.
