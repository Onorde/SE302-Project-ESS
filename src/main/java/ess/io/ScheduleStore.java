package ess.io;

import ess.domain.Dataset;
import ess.domain.Diagnostic;
import ess.domain.ExamSession;
import ess.domain.PeriodSettings;
import ess.domain.Slot;
import ess.se.SchedulingEngine.OccupiedClassroom;
import ess.se.SchedulingEngine.OccupiedSlot;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ScheduleStore {

    private static final byte[] MAGIC = {'E', 'S', 'S', '1'};
    private static final int FORMAT_VERSION = 2;
    private static final DateTimeFormatter CSV_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public record SavedSchedule(
            Dataset dataset,
            PeriodSettings periodSettings,
            List<ExamSession> sessions,
            List<Diagnostic> diagnostics,
            boolean scheduleGenerated,
            Map<String, Integer> examMinutes
    ) {
        public SavedSchedule(Dataset dataset, PeriodSettings periodSettings, List<ExamSession> sessions,
                             List<Diagnostic> diagnostics, boolean scheduleGenerated) {
            this(dataset, periodSettings, sessions, diagnostics, scheduleGenerated, Map.of());
        }

        public SavedSchedule {
            examMinutes = Map.copyOf(examMinutes);
        }

        public boolean isComplete() {
            if (!scheduleGenerated) return false;
            List<Diagnostic> errors = diagnostics.stream()
                    .filter(d -> d.getSeverity() == Diagnostic.Severity.ERROR)
                    .toList();
            return errors.isEmpty() && sessions.size() == dataset.getCourses().size();
        }
    }

    public void saveEss(Path target, SavedSchedule schedule) throws IOException {
        ByteArrayOutputStream payloadOut = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(payloadOut)) {
            out.writeInt(FORMAT_VERSION);

            // PeriodSettings
            PeriodSettings p = schedule.periodSettings();
            out.writeUTF(p.getFirstDayFormatted());
            out.writeInt(p.getNumberOfDays());
            out.writeInt(p.getSlotsPerDay());
            out.writeUTF(p.getFirstSlotFormatted());
            out.writeInt(p.getSlotLengthMinutes());
            out.writeInt(p.getBreakMinutes());
            out.writeBoolean(p.isSpreadEvenly());
            out.writeBoolean(p.isFinishEarly());

            // Dataset - Classrooms
            Dataset ds = schedule.dataset();
            out.writeInt(ds.getClassrooms().size());
            for (var entry : ds.getClassrooms().entrySet()) {
                out.writeUTF(entry.getKey());
                out.writeInt(entry.getValue().getCapacity());
            }

            // Dataset - Courses & Attendance
            out.writeInt(ds.getCourses().size());
            for (var entry : ds.getCourses().entrySet()) {
                out.writeUTF(entry.getKey());
                var stds = entry.getValue().getStudentIds();
                out.writeInt(stds.size());
                for (String s : stds) out.writeUTF(s);
            }

            // Declared IDs
            out.writeInt(ds.getDeclaredCourseIds().size());
            for (String id : ds.getDeclaredCourseIds()) out.writeUTF(id);
            out.writeInt(ds.getDeclaredStudentIds().size());
            for (String id : ds.getDeclaredStudentIds()) out.writeUTF(id);

            // Schedule flag & Sessions
            out.writeBoolean(schedule.scheduleGenerated());
            out.writeInt(schedule.sessions().size());
            for (ExamSession session : schedule.sessions()) {
                out.writeUTF(session.getCourseCode());
                out.writeInt(session.getTotalStudents());
                Slot s = session.getSlot();
                out.writeInt(s.getDayIndex());
                out.writeInt(s.getSlotIndex());
                out.writeUTF(s.getDate().format(CSV_DATE));
                out.writeUTF(s.getStartTime().toString());
                out.writeUTF(s.getEndTime().toString());
                out.writeInt(session.getClassroomAllocations().size());
                for (var room : session.getClassroomAllocations().entrySet()) {
                    out.writeUTF(room.getKey());
                    out.writeInt(room.getValue());
                }
            }

            // Diagnostics
            out.writeInt(schedule.diagnostics().size());
            for (Diagnostic d : schedule.diagnostics()) {
                out.writeUTF(d.getSeverity().name());
                out.writeUTF(d.getCode());
                out.writeUTF(d.getMessage());
                out.writeUTF(d.getCourseCode() == null ? "" : d.getCourseCode());
            }
            out.writeInt(schedule.examMinutes().size());
            for (var duration : schedule.examMinutes().entrySet()) {
                out.writeUTF(duration.getKey());
                out.writeInt(duration.getValue());
            }
        }

        byte[] payload = payloadOut.toByteArray();
        byte[] digest = sha256(payload);

        ByteArrayOutputStream fileOut = new ByteArrayOutputStream();
        fileOut.write(MAGIC);
        fileOut.write(payload);
        fileOut.write(digest);

        Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.write(target, fileOut.toByteArray());
    }

    public SavedSchedule loadEss(Path source) throws IOException {
        byte[] raw = Files.readAllBytes(source);
        if (raw.length < MAGIC.length + 32 + 4) {
            throw new IOException("Damaged or truncated .ess file.");
        }
        for (int i = 0; i < MAGIC.length; i++) {
            if (raw[i] != MAGIC[i]) {
                throw new IOException("Unknown .ess file header.");
            }
        }
        byte[] payload = Arrays.copyOfRange(raw, MAGIC.length, raw.length - 32);
        byte[] storedDigest = Arrays.copyOfRange(raw, raw.length - 32, raw.length);
        if (!Arrays.equals(sha256(payload), storedDigest)) {
            throw new IOException("Corrupted .ess file (checksum mismatch).");
        }

        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload))) {
            int version = in.readInt();
            if (version != 1 && version != FORMAT_VERSION) {
                throw new IOException("Unsupported .ess version: " + version);
            }

            PeriodSettings period = new PeriodSettings(
                    in.readUTF(), in.readInt(), in.readInt(),
                    in.readUTF(), in.readInt(), in.readInt(),
                    in.readBoolean(), in.readBoolean()
            );

            Map<String, Integer> rooms = new LinkedHashMap<>();
            int roomCount = in.readInt();
            for (int i = 0; i < roomCount; i++) rooms.put(in.readUTF(), in.readInt());

            Map<String, List<String>> attendance = new LinkedHashMap<>();
            int courseCount = in.readInt();
            for (int i = 0; i < courseCount; i++) {
                String code = in.readUTF();
                int count = in.readInt();
                List<String> stds = new ArrayList<>(count);
                for (int j = 0; j < count; j++) stds.add(in.readUTF());
                attendance.put(code, stds);
            }

            List<String> courseIds = new ArrayList<>();
            int cIdCount = in.readInt();
            for (int i = 0; i < cIdCount; i++) courseIds.add(in.readUTF());

            List<String> studentIds = new ArrayList<>();
            int sIdCount = in.readInt();
            for (int i = 0; i < sIdCount; i++) studentIds.add(in.readUTF());

            Dataset dataset = Dataset.fromMaps(rooms, attendance, courseIds, studentIds);

            boolean generated = in.readBoolean();
            int sessionCount = in.readInt();
            List<ExamSession> sessions = new ArrayList<>(sessionCount);
            for (int i = 0; i < sessionCount; i++) {
                String courseCode = in.readUTF();
                int totalStudents = in.readInt();
                Slot slot = new Slot(
                        in.readInt(),
                        in.readInt(),
                        java.time.LocalDate.parse(in.readUTF(), CSV_DATE),
                        java.time.LocalTime.parse(in.readUTF()),
                        java.time.LocalTime.parse(in.readUTF())
                );
                int allocCount = in.readInt();
                Map<String, Integer> allocs = new LinkedHashMap<>();
                for (int j = 0; j < allocCount; j++) allocs.put(in.readUTF(), in.readInt());
                sessions.add(new ExamSession(courseCode, slot, allocs, totalStudents));
            }

            int diagCount = in.readInt();
            List<Diagnostic> diagnostics = new ArrayList<>(diagCount);
            for (int i = 0; i < diagCount; i++) {
                Diagnostic.Severity sev = Diagnostic.Severity.valueOf(in.readUTF());
                String code = in.readUTF();
                String msg = in.readUTF();
                String course = in.readUTF();
                diagnostics.add(new Diagnostic(sev, code, msg, course.isBlank() ? null : course));
            }

            var durations = new LinkedHashMap<String, Integer>();
            if (version >= 2) {
                int count = in.readInt();
                if (count < 0 || count > attendance.size()) throw new IOException("Invalid exam duration count.");
                for (int i = 0; i < count; i++) {
                    String course = in.readUTF();
                    int minutes = in.readInt();
                    if (!attendance.containsKey(course) || minutes < 1 || minutes > 1439
                            || durations.putIfAbsent(course, minutes) != null)
                        throw new IOException("Invalid saved exam duration.");
                }
            }
            return new SavedSchedule(dataset, period, sessions, diagnostics, generated, durations);
        }
    }

    public List<ExamSession> extractSessions(OccupiedSlot[][] slots, PeriodSettings period, Map<String, List<String>> attendance) {
        return extractSessions(slots, period, attendance, Map.of());
    }

    public List<ExamSession> extractSessions(OccupiedSlot[][] slots, PeriodSettings period,
                                            Map<String, List<String>> attendance, Map<String, Integer> examMinutes) {
        Map<String, ExamSession> byCourse = new LinkedHashMap<>();
        if (slots == null) return List.of();

        for (int d = 0; d < slots.length; d++) {
            if (slots[d] == null) continue;
            for (int s = 0; s < slots[d].length; s++) {
                OccupiedSlot occ = slots[d][s];
                if (occ == null || occ.occupiedClassrooms() == null) continue;
                Slot slot = period.slotAt(d, s);

                Map<String, Map<String, Integer>> roomsByCourse = new LinkedHashMap<>();
                for (OccupiedClassroom room : occ.occupiedClassrooms()) {
                    roomsByCourse
                            .computeIfAbsent(room.courseCode(), k -> new LinkedHashMap<>())
                            .merge(room.classroomID(), room.roomSize(), Integer::sum);
                }

                roomsByCourse.forEach((courseCode, allocs) -> {
                    int stdCount = attendance.containsKey(courseCode) ? attendance.get(courseCode).size() : 0;
                    int minutes = examMinutes.getOrDefault(courseCode, period.getSlotLengthMinutes());
                    var interval = new Slot(slot.getDayIndex(), slot.getSlotIndex(), slot.getDate(),
                            slot.getStartTime(), slot.getStartTime().plusMinutes(minutes));
                    byCourse.putIfAbsent(courseCode, new ExamSession(courseCode, interval, allocs, stdCount));
                });
            }
        }
        return new ArrayList<>(byCourse.values());
    }

    public void exportScheduleCsv(Path scheduleCsv,
                                  List<ExamSession> sessions,
                                  Map<String, List<String>> attendance,
                                  Path unscheduledCsvOrNull) throws IOException {
        exportScheduleCsv(scheduleCsv, sessions, attendance, unscheduledCsvOrNull, Map.of());
    }

    public void exportScheduleCsv(Path scheduleCsv, List<ExamSession> sessions,
                                  Map<String, List<String>> attendance, Path unscheduledCsvOrNull,
                                  Map<String, String> unplacedReasons) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("Course;Students;Date;Day;Time;Classrooms");

        Map<String, ExamSession> placedMap = new LinkedHashMap<>();
        for (ExamSession session : sessions) {
            placedMap.put(session.getCourseCode(), session);
            Slot slot = session.getSlot();
            String dayShort = slot.getDate().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            String roomsText = session.getClassroomAllocations().entrySet().stream()
                    .map(e -> session.isSplitAcrossRooms()
                            ? e.getKey() + " (" + e.getValue() + ")"
                            : e.getKey())
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
            lines.add(String.join(";",
                    escapeCsv(session.getCourseCode()),
                    String.valueOf(session.getTotalStudents()),
                    escapeCsv(slot.getDate().format(CSV_DATE)),
                    escapeCsv(dayShort),
                    escapeCsv(slot.formatTimeRange()),
                    escapeCsv(roomsText)
            ));
        }

        Path parent = scheduleCsv.getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.write(scheduleCsv, lines, StandardCharsets.UTF_8);

        if (unscheduledCsvOrNull != null) {
            List<String> unschedLines = new ArrayList<>();
            unschedLines.add("Course;Students;Reason");
            attendance.forEach((course, stds) -> {
                if (!placedMap.containsKey(course)) {
                    unschedLines.add(escapeCsv(course) + ";" + stds.size() + ";" + escapeCsv(unplacedReasons.getOrDefault(course, "No placement recorded")));
                }
            });
            Path uParent = unscheduledCsvOrNull.getParent();
            if (uParent != null) Files.createDirectories(uParent);
            Files.write(unscheduledCsvOrNull, unschedLines, StandardCharsets.UTF_8);
        }
    }

    private static String escapeCsv(String value) {
        if (!value.isEmpty() && "=+-@".indexOf(value.charAt(0)) >= 0) value = "'" + value;
        if (value.contains("\r") || value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static byte[] sha256(byte[] input) throws IOException {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input);
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 unavailable", e);
        }
    }
}
