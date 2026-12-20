# Student Affairs Exam Scheduler — Wiki

## Paket Yapısı
- `ess`: `Main` giriş noktası
- `ess.domain`: `Course`, `Student`, `Classroom`, `Dataset`, `ExamSession`, `Slot`, `PeriodSettings`, `Diagnostic`
- `ess.io`: `DatasetImporter`, `ImportProblem`, `ImportResult`, `ScheduleStore`
- `ess.se`: `SchedulingEngine`
- `ess.ui`: `MainWindow`, `PeriodDialog`, `HelpWindow`, `help.html`

## Girdi Dosyaları (UTF-8)
- **Classrooms:** `Classroom_ID;Capacity` (pozitif tam sayı)
- **Attendance Lists:** Ders kodu satırı, altında `['Std_ID_001', 'Std_ID_002']` biçiminde öğrenci listesi
- **Optional IDs:** `sampleData_AllCourses.csv`, `sampleData_AllStudents.csv`

## Çevrimdışı Kurulum ve Çalıştırma
1. `mvn clean package` ile `target/ExamScheduler-1.0.0.jar` üretin.
2. Yalnızca JRE 17+ kurulu hedef bilgisayarda JAR ve `run-exam-scheduler.bat` dosyasını aynı klasöre koyun.
3. `run-exam-scheduler.bat` (veya `java -jar ExamScheduler-1.0.0.jar`) ile başlatın.

## Kabul Kontrolleri
- 10 gün × 4 slot: örnek veri seti **COMPLETE** (0 unscheduled).
- 5 gün × 4 slot: örnek veri seti **INFEASIBLE** (unscheduled dersler listelenir).
- Bozuk/hatalı `.ess` dosyası açılmaz; mevcut çalışma korunur.
