# v1.0.0 — Milestone 3 Release

## İçerik
- `ess.domain` paketi (`Course`, `Student`, `Classroom`, `Dataset`, `ExamSession`, `Slot`, `PeriodSettings`, `Diagnostic`)
- `ScheduleStore`: SHA-256 bütünlük kontrollü `.ess` kaydetme/yükleme ve CSV / unscheduled CSV dışa aktarma
- `ExamScheduler-1.0.0.jar` ve `run-exam-scheduler.bat`

## Yayın Öncesi Kontrol Listesi
- [ ] `MainWindow` içindeki `Save Schedule` / `Export Schedule` aksiyonlarını `ScheduleStore` metodlarına bağla.
- [ ] `sampleData_AllClassroomsAndTheirCapacities.csv` ve `sampleData_AllAttendanceLists.csv` ile 10×4 ve 5×4 senaryolarını doğrula.
- [ ] Sadece JRE 17 kurulu temiz bir ortamda `run-exam-scheduler.bat` testini al ve ekran görüntüsünü Release ekine koy.
