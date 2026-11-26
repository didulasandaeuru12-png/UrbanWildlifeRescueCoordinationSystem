# Urban Wildlife Rescue Coordination System — Test Report

**Run date:** 2026-11-26
**Command:** `mvn clean test`
**Result:** 73 tests run; 0 failures, 0 errors, 0 skipped; **BUILD SUCCESS**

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
| SYS-10 | Concurrent processing | Multiple reports, incidents for priority calculation, and pending incidents for team search | Tasks overlap; shared state stays consistent; failures are observable through futures | Barrier-based tests confirmed concurrent execution; IDs remained unique and task failures surfaced | PASS |
| SYS-11 | Restart and persistence | Save an incident and team, restart the default app with the same temporary data directory | Reload and display saved incidents and teams, including assigned status/workload | Restarted application displayed saved records; assigned incident and team workload reloaded correctly | PASS |
| SYS-12 | Complete end-to-end workflow | Report Bird incident → validate → calculate priority → search → assign → update status → save → reload | Persisted incident has expected priority, assigned team, status, and workload | Critical incident was assigned, moved to In Progress, and reloaded with team workload 1 | PASS |
| SYS-13 | Pending Assignment workflow | Report a Bird incident requiring climbing with no registered teams; search and view pending incidents | No match; incident stays unassigned and Pending Assignment in memory and CSV | Search reported no suitable teams; incident remained pending after CSV reload | PASS |

## JUnit suite results

| Test class | Tests | Failures | Errors |
|---|---:|---:|---:|
| `CliAppTest` | 7 | 0 | 0 |
| `ConcurrencyTest` | 7 | 0 | 0 |
| `FileManagerTest` | 11 | 0 | 0 |
| `IncidentManagerTest` | 15 | 0 | 0 |
| `IncidentValidatorTest` | 7 | 0 | 0 |
| `ModelTest` | 9 | 0 | 0 |
| `PriorityCalculatorTest` | 7 | 0 | 0 |
| `ReportGeneratorTest` | 4 | 0 | 0 |
| `TeamMatcherTest` | 6 | 0 | 0 |
| **Total** | **73** | **0** | **0** |

Tests use JUnit 5, temporary directories for file operations, and scripted console
input for application workflows. No test writes to the project's real `data`
directory.
