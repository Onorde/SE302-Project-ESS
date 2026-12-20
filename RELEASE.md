# v1.0.0 — Milestone 3 Release

## Contents
- **Domain & Persistence (`ess.domain`, `ess.io`):** `Course`, `Student`, `Classroom`, `Dataset`, `ExamSession`, `Slot`, `PeriodSettings`, and `Diagnostic` classes, plus `ScheduleStore` for SHA-256 integrity-checked `.ess` saving/loading and CSV / unscheduled CSV export.
- **Scheduling & Controller (`ess.se`, `ess.app`):** `SchedulingEngine` / `ScheduleEngine`, `ConstraintChecker`, workspace controller, and acceptance check workflows.
- **Import, Validation & UI (`ess.io`, `ess.ui`):** `DatasetImporter`, `ImportProblem`, `ImportResult`, `MainWindow`, `PeriodDialog`, `HelpWindow`, and the `help.html` user manual.
- **Packaging & Documentation:** `ExamScheduler-1.0.0.jar`, `run-exam-scheduler.bat`, and the GitHub Wiki page.

## Pre-Release Checklist
- [ ] Verify integration between `MainWindow` actions (`Save Schedule`, `Export Schedule`, and scheduling calls) and the controller / `ScheduleStore`.
- [ ] Run the 10×4 (`COMPLETE`) and 5×4 (`INFEASIBLE`) scenarios using `sampleData_AllClassroomsAndTheirCapacities.csv` and `sampleData_AllAttendanceLists.csv`.
- [ ] Test `run-exam-scheduler.bat` on a clean machine with only JRE 17+ installed and attach a screenshot to the release.
