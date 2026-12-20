package ess.ui;

import ess.io.DatasetImporter;
import ess.io.ScheduleStore;
import ess.domain.Dataset;
import ess.domain.Diagnostic;
import ess.domain.PeriodSettings;
import ess.wc.ScheduleGenerator;
import ess.wc.ScheduleResult;
import ess.wc.ScheduleVerifier;
import ess.wc.Workspace;
import java.nio.file.Path;
import ess.io.ImportResult;
import ess.se.SchedulingEngine;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.File;

public class MainWindow extends JFrame {

    private final DatasetImporter importer = new DatasetImporter();
    private Map<String, Integer> rooms = Map.of();
    private Map<String, List<String>> attendance = Map.of();
    private List<String> courseIds = List.of();
    private List<String> studentIds = List.of();
    private File classroomFile;
    private File attendanceFile;

    private String firstDay = "04.01.2027";
    private int numberOfDays = 10;
    private int slotsPerDay = 4;
    private String firstSlot = "09:00";
    private int slotLength = 120;
    private int breakLength = 30;
    private boolean spreadEvenly = false;
    private boolean finishEarly = false;
    private Map<String, Integer> examMinutes = new LinkedHashMap<>();

    // Generated schedule: course -> {date, day, time, classrooms}; classroom -> rows {date, day, time, course, seats}
    private Map<String, String[]> placedCourses = new LinkedHashMap<>();
    private Map<String, List<Object[]>> classroomUse = new LinkedHashMap<>();
    private final ScheduleStore store = new ScheduleStore();
    private ScheduleResult result;
    private boolean scheduleGenerated = false;

    private JLabel statusLabel = new JLabel();
    private JTabbedPane tabs = new JTabbedPane();

    private DefaultTableModel courseTable = createTable("Course", "Students", "Date", "Day", "Time", "Classroom(s)");
    private DefaultTableModel studentTable = createTable("Date", "Day", "Time", "Course", "Classroom(s)");
    private DefaultTableModel classroomTable = createTable("Date", "Day", "Time", "Course", "Seats used");
    private DefaultTableModel unscheduledTable = createTable("Course", "Students", "Reason");

    private DefaultListModel<String> studentList = new DefaultListModel<>();
    private DefaultListModel<String> classroomList = new DefaultListModel<>();
    private JList<String> studentSelector;
    private JList<String> classroomSelector;

    public MainWindow() {
        setTitle("Student Affairs Exam Scheduler");
        setSize(1100, 680);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        setJMenuBar(createMenuBar());
        add(createToolBar(), BorderLayout.NORTH);

        tabs.addTab("By Course", createCoursePanel());
        tabs.addTab("By Student", createListPanel("Students", studentList, studentTable));
        tabs.addTab("By Classroom", createListPanel("Classrooms", classroomList, classroomTable));
        tabs.addTab("Unscheduled (0)", new JScrollPane(new JTable(unscheduledTable)));
        add(tabs, BorderLayout.CENTER);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        add(statusLabel, BorderLayout.SOUTH);
        updateStatus();
    }

    private JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        JMenuItem importClassrooms = new JMenuItem("Import Classrooms...");
        JMenuItem importAttendance = new JMenuItem("Import Attendance Lists...");
        JMenuItem importCourses = new JMenuItem("Import Course List (optional)...");
        JMenuItem importStudents = new JMenuItem("Import Student List (optional)...");
        JMenuItem open = new JMenuItem("Open Schedule...");
        JMenuItem save = new JMenuItem("Save Schedule...");
        JMenuItem export = new JMenuItem("Export Schedule...");
        JMenuItem exit = new JMenuItem("Exit");

        open.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, KeyEvent.CTRL_DOWN_MASK));
        save.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, KeyEvent.CTRL_DOWN_MASK));
        export.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_E, KeyEvent.CTRL_DOWN_MASK));

        importClassrooms.addActionListener(e -> importClassrooms());
        importAttendance.addActionListener(e -> importAttendanceLists());
        importCourses.addActionListener(e -> importIds(true));
        importStudents.addActionListener(e -> importIds(false));
        open.addActionListener(e -> openSchedule());
        save.addActionListener(e -> saveSchedule());
        export.addActionListener(e -> exportSchedule());
        exit.addActionListener(e -> System.exit(0));

        fileMenu.add(importClassrooms);
        fileMenu.add(importAttendance);
        fileMenu.add(importCourses);
        fileMenu.add(importStudents);
        fileMenu.addSeparator();
        fileMenu.add(open);
        fileMenu.add(save);
        fileMenu.add(export);
        fileMenu.addSeparator();
        fileMenu.add(exit);

        JMenu scheduleMenu = new JMenu("Schedule");
        JMenuItem settings = new JMenuItem("Exam Period Settings...");
        JMenuItem generate = new JMenuItem("Generate Schedule");
        generate.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        settings.addActionListener(e -> openPeriodSettings());
        generate.addActionListener(e -> generateSchedule());
        scheduleMenu.add(settings);
        scheduleMenu.add(generate);

        JMenu helpMenu = new JMenu("Help");
        JMenuItem manual = new JMenuItem("User Manual");
        manual.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0));
        JMenuItem about = new JMenuItem("About");
        manual.addActionListener(e -> new HelpWindow().setVisible(true));
        about.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "Student Affairs Exam Scheduler\nSE302 - Section 1 / Team 2", "About", JOptionPane.INFORMATION_MESSAGE));
        helpMenu.add(manual);
        helpMenu.add(about);

        menuBar.add(fileMenu);
        menuBar.add(scheduleMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    private JToolBar createToolBar() {
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);

        JButton classroomsButton = new JButton("Import Classrooms");
        JButton attendanceButton = new JButton("Import Attendance Lists");
        JButton periodButton = new JButton("Exam Period");
        JButton generateButton = new JButton("Generate");
        JButton saveButton = new JButton("Save");
        JButton exportButton = new JButton("Export");
        JButton helpButton = new JButton("Help");

        classroomsButton.addActionListener(e -> importClassrooms());
        attendanceButton.addActionListener(e -> importAttendanceLists());
        periodButton.addActionListener(e -> openPeriodSettings());
        generateButton.addActionListener(e -> generateSchedule());
        saveButton.addActionListener(e -> saveSchedule());
        exportButton.addActionListener(e -> exportSchedule());
        helpButton.addActionListener(e -> new HelpWindow().setVisible(true));

        toolBar.add(classroomsButton);
        toolBar.add(attendanceButton);
        toolBar.addSeparator();
        toolBar.add(periodButton);
        toolBar.add(generateButton);
        toolBar.addSeparator();
        toolBar.add(saveButton);
        toolBar.add(exportButton);
        toolBar.addSeparator();
        toolBar.add(helpButton);
        return toolBar;
    }

    private JPanel createCoursePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        filterPanel.add(new JLabel("Filter by course code:"));
        JTextField filter = new JTextField(20);
        filterPanel.add(filter);
        JTable table = new JTable(courseTable);
        var sorter = new javax.swing.table.TableRowSorter<>(courseTable);
        table.setRowSorter(sorter);
        filter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void apply() {
                String text = java.util.regex.Pattern.quote(filter.getText().trim());
                sorter.setRowFilter(RowFilter.regexFilter("(?i)" + text, 0));
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) { apply(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { apply(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { apply(); }
        });
        JButton duration = new JButton("Exam Duration...");
        duration.addActionListener(e -> editExamDuration(table));
        filterPanel.add(duration);
        panel.add(filterPanel, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private void editExamDuration(JTable courses) {
        int row = courses.getSelectedRow();
        if (row < 0) {
            showError("Select a course first.");
            return;
        }
        String course = (String) courseTable.getValueAt(courses.convertRowIndexToModel(row), 0);
        String value = JOptionPane.showInputDialog(this,
                "Exam length in minutes for " + course + " (blank uses the slot length)",
                examMinutes.containsKey(course) ? examMinutes.get(course).toString() : "");
        if (value == null) return;
        try {
            if (value.isBlank()) examMinutes.remove(course);
            else {
                int minutes = Integer.parseInt(value.trim());
                if (minutes < 1 || minutes > 1439) throw new NumberFormatException();
                examMinutes.put(course, minutes);
            }
        } catch (NumberFormatException e) {
            showError("Enter a whole number between 1 and 1439 minutes.");
            return;
        }
        clearSchedule();
        statusLabel.setText(" " + course + " | Exam duration: " + examMinutes.getOrDefault(course, slotLength) + " min");
    }

    private JSplitPane createListPanel(String title, DefaultListModel<String> listModel, DefaultTableModel tableModel) {
        JList<String> list = new JList<>(listModel);
        if (listModel == studentList) studentSelector = list;
        else classroomSelector = list;
        list.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            refreshDetailTable(list, listModel, tableModel);
        });
        JPanel left = new JPanel(new BorderLayout());
        left.add(new JLabel(" " + title), BorderLayout.NORTH);
        left.add(new JScrollPane(list), BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, new JScrollPane(new JTable(tableModel)));
        splitPane.setDividerLocation(200);
        return splitPane;
    }

    private void refreshDetailTable(JList<String> list, DefaultListModel<String> listModel, DefaultTableModel tableModel) {
        if (list == null) return;
        tableModel.setRowCount(0);
        String id = list.getSelectedValue();
        if (id == null) return;
        if (listModel == studentList) {
            attendance.forEach((course, students) -> {
                if (!students.contains(id)) return;
                String[] p = placedCourses.get(course);
                if (p == null) tableModel.addRow(new Object[]{null, null, null, course, scheduleGenerated ? "Unscheduled" : null});
                else tableModel.addRow(new Object[]{p[0], p[1], p[2], course, p[3]});
            });
        } else {
            classroomUse.getOrDefault(id, List.of()).forEach(tableModel::addRow);
            statusLabel.setText(" " + id + " | Capacity: " + rooms.get(id));
        }
    }

    private DefaultTableModel createTable(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private File chooseCsvFile(String title) {
        JFileChooser chooser = new JFileChooser(new File("data/sample"));
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files (*.csv)", "csv"));
        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            return chooser.getSelectedFile();
        }
        return null;
    }

    private <T> T checked(ImportResult<T> result) throws IOException {
        if (result.hasProblems()) throw new IOException(messages(result.getProblems()));
        return result.getData();
    }

    private String messages(List<?> errors) {
        return String.join("\n", errors.stream().map(Object::toString).toList());
    }

    private void showError(String text) {
        JTextArea details = new JTextArea(text, 8, 55);
        details.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(details), "Check CSV data", JOptionPane.ERROR_MESSAGE);
    }

    private boolean referencesValid() {
        if (attendanceFile == null) return true;
        var errors = importer.checkReferences(attendance, attendanceFile.getName(), courseIds, studentIds);
        if (!errors.isEmpty()) showError(messages(errors));
        return errors.isEmpty();
    }

    private void clearSchedule() {
        result = null;
        scheduleGenerated = false;
        placedCourses.clear();
        classroomUse.clear();
        unscheduledTable.setRowCount(0);
        tabs.setTitleAt(3, "Unscheduled (0)");
        courseTable.setRowCount(0);
        attendance.forEach((course, ids) -> courseTable.addRow(new Object[]{course, ids.size()}));
        refreshDetailTable(studentSelector, studentList, studentTable);
        if (classroomSelector != null) classroomTable.setRowCount(0);
    }

    private void importClassrooms() {
        File file = chooseCsvFile("Import Classrooms");
        if (file == null) return;
        try {
            rooms = checked(importer.readClassrooms(file.toPath()));
            classroomFile = file;
            classroomList.clear();
            rooms.keySet().forEach(classroomList::addElement);
            clearSchedule();
            updateStatus();
        } catch (IOException e) {
            showError(e.getMessage());
        }
    }

    private void importAttendanceLists() {
        File file = chooseCsvFile("Import Attendance Lists");
        if (file == null) return;
        try {
            attendance = checked(importer.readAttendanceLists(file.toPath()));
            attendanceFile = file;
            examMinutes.keySet().retainAll(attendance.keySet());
            studentList.clear();
            attendance.values().stream().flatMap(List::stream).distinct().sorted().forEach(studentList::addElement);
            clearSchedule();
            updateStatus();
            referencesValid();
        } catch (IOException e) {
            showError(e.getMessage());
        }
    }

    private void importIds(boolean courses) {
        File file = chooseCsvFile(courses ? "Import Course List" : "Import Student List");
        if (file == null) return;
        try {
            var ids = checked(importer.readIdList(file.toPath()));
            if (courses) courseIds = ids;
            else studentIds = ids;
            clearSchedule();
            statusLabel.setText(" " + file.getName() + " | " + ids.size() + " IDs loaded");
            referencesValid();
        } catch (IOException e) {
            showError(e.getMessage());
        }
    }

    private void openPeriodSettings() {
        PeriodDialog dialog = new PeriodDialog(this, firstDay, numberOfDays, slotsPerDay, firstSlot, slotLength, breakLength,
                spreadEvenly, finishEarly);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            firstDay = dialog.getFirstDay();
            numberOfDays = dialog.getNumberOfDays();
            slotsPerDay = dialog.getSlotsPerDay();
            firstSlot = dialog.getFirstSlot();
            slotLength = dialog.getSlotLength();
            breakLength = dialog.getBreakLength();
            spreadEvenly = dialog.isSpreadEvenly();
            finishEarly = dialog.isFinishEarly();
            clearSchedule();
            updateStatus();
        }
    }

    private void generateSchedule() {
        if (classroomFile == null || attendanceFile == null) {
            JOptionPane.showMessageDialog(this, "Import the classrooms file and the attendance lists file first.",
                    "Data missing", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (!referencesValid()) return;

        var period = new ess.wc.PeriodSettings(firstDay, numberOfDays, slotsPerDay, firstSlot,
                slotLength, breakLength, spreadEvenly, finishEarly);
        var input = new Workspace(rooms, attendance, courseIds, studentIds, classroomFile.getName(),
                attendanceFile.getName(), period, result);
        var durations = Map.copyOf(examMinutes);
        var options = new Object[]{"Cancel"};
        var pane = new JOptionPane("Generating timetable...", JOptionPane.INFORMATION_MESSAGE,
                JOptionPane.DEFAULT_OPTION, null, options);
        var dialog = pane.createDialog(this, "Generate Schedule");
        var worker = new SwingWorker<ScheduleResult, Void>() {
            protected ScheduleResult doInBackground() {
                return new ScheduleGenerator().generate(input, input.result() != null, this::isCancelled, durations);
            }
            protected void done() { dialog.dispose(); }
        };
        worker.execute();
        dialog.setVisible(true);
        if (!worker.isDone()) {
            worker.cancel(true);
            return;
        }
        try {
            showSchedule(worker.get());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException e) {
            showError("Schedule generation failed: " + e.getCause().getMessage());
        }
    }

    // Fills the By Course, By Student, By Classroom and Unscheduled tabs from the engine's slots.
    private void showSchedule(ScheduleResult schedule) {
        result = schedule;
        var slots = schedule.slots();
        scheduleGenerated = true;
        placedCourses = new LinkedHashMap<>();
        classroomUse = new LinkedHashMap<>();
        for (var exam : store.extractSessions(slots, storagePeriod(), attendance, examMinutes)) {
            var slot = exam.getSlot();
            String date = slot.getDate().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
            String day = slot.getDate().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            String time = slot.formatTimeRange();
            String roomText = String.join(", ", exam.getClassroomAllocations().entrySet().stream()
                    .map(room -> exam.isSplitAcrossRooms() ? room.getKey() + " (" + room.getValue() + ")" : room.getKey())
                    .toList());
            placedCourses.put(exam.getCourseCode(), new String[]{date, day, time, roomText});
            exam.getClassroomAllocations().forEach((room, seats) -> classroomUse
                    .computeIfAbsent(room, key -> new ArrayList<>())
                    .add(new Object[]{date, day, time, exam.getCourseCode(), seats + " / " + rooms.get(room)}));
        }

        courseTable.setRowCount(0);
        unscheduledTable.setRowCount(0);
        attendance.forEach((course, ids) -> {
            String[] p = placedCourses.get(course);
            if (p == null) {
                courseTable.addRow(new Object[]{course, ids.size(), null, null, null, "Unscheduled"});
                unscheduledTable.addRow(new Object[]{course, ids.size(), schedule.unplaced().get(course)});
            } else {
                courseTable.addRow(new Object[]{course, ids.size(), p[0], p[1], p[2], p[3]});
            }
        });

        refreshDetailTable(studentSelector, studentList, studentTable);
        refreshDetailTable(classroomSelector, classroomList, classroomTable);

        int unscheduled = unscheduledTable.getRowCount();
        tabs.setTitleAt(3, "Unscheduled (" + unscheduled + ")");
        if (unscheduled == 0) {
            statusLabel.setText(" COMPLETE: all " + attendance.size() + " courses scheduled.");
        } else {
            statusLabel.setText(" " + schedule.status() + ": " + unscheduled + " of " + attendance.size() + " courses could not be scheduled.");
            JOptionPane.showMessageDialog(this,
                    unscheduled + " course(s) could not be scheduled.\n"
                            + "Add exam days or slots in Exam Period Settings and generate again.",
                    "No complete solution", JOptionPane.WARNING_MESSAGE);
        }
    }

    private PeriodSettings storagePeriod() {
        return new PeriodSettings(firstDay, numberOfDays, slotsPerDay, firstSlot, slotLength,
                breakLength, spreadEvenly, finishEarly);
    }

    private Path chooseScheduleFile(String title, String extension, boolean open) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter(extension.toUpperCase(Locale.ROOT), extension));
        if ((open ? chooser.showOpenDialog(this) : chooser.showSaveDialog(this)) != JFileChooser.APPROVE_OPTION)
            return null;
        Path path = chooser.getSelectedFile().toPath();
        if (!open && !path.toString().toLowerCase(Locale.ROOT).endsWith("." + extension))
            path = Path.of(path.toString() + "." + extension);
        return open || allowOverwrite(path) ? path : null;
    }

    private boolean allowOverwrite(Path path) {
        return !java.nio.file.Files.exists(path) || JOptionPane.showConfirmDialog(this,
                "Replace " + path.getFileName() + "?", "Confirm overwrite", JOptionPane.YES_NO_OPTION)
                == JOptionPane.YES_OPTION;
    }

    private void saveSchedule() {
        if (classroomFile == null || attendanceFile == null || !referencesValid()) return;
        Path path = chooseScheduleFile("Save Schedule", "ess", false);
        if (path == null) return;
        try {
            var period = storagePeriod();
            var dataset = Dataset.fromMaps(rooms, attendance, courseIds, studentIds);
            var sessions = result == null ? List.<ess.domain.ExamSession>of()
                    : store.extractSessions(result.slots(), period, attendance, examMinutes);
            var diagnostics = new ArrayList<Diagnostic>();
            if (result != null) result.unplaced().forEach((course, reason) ->
                    diagnostics.add(Diagnostic.error(result.status().name(), reason, course)));
            store.saveEss(path, new ScheduleStore.SavedSchedule(dataset, period, sessions, diagnostics, result != null, examMinutes));
            statusLabel.setText(" Saved " + path.getFileName());
        } catch (IOException | RuntimeException e) {
            showError(e.getMessage());
        }
    }

    private void openSchedule() {
        Path path = chooseScheduleFile("Open Schedule", "ess", true);
        if (path == null) return;
        try {
            var saved = store.loadEss(path);
            var period = saved.periodSettings();
            var newRooms = saved.dataset().toClassroomCapacitiesMap();
            var newAttendance = saved.dataset().toAttendanceMap();
            var newCourses = List.copyOf(saved.dataset().getDeclaredCourseIds());
            var newStudents = List.copyOf(saved.dataset().getDeclaredStudentIds());
            var settings = new ess.wc.PeriodSettings(period.getFirstDayFormatted(), period.getNumberOfDays(),
                    period.getSlotsPerDay(), period.getFirstSlotFormatted(), period.getSlotLengthMinutes(),
                    period.getBreakMinutes(), period.isSpreadEvenly(), period.isFinishEarly());
            var errors = settings.validate();
            if (!errors.isEmpty()) throw new IOException(String.join("\n", errors));
            var references = importer.checkReferences(newAttendance, path.getFileName().toString(),
                    newCourses, newStudents);
            if (!references.isEmpty()) throw new IOException(messages(references));

            ScheduleResult loaded = saved.scheduleGenerated() ? restoreResult(saved, newRooms, newAttendance) : null;
            examMinutes = new LinkedHashMap<>(saved.examMinutes());
            rooms = newRooms;
            attendance = newAttendance;
            courseIds = newCourses;
            studentIds = newStudents;
            classroomFile = path.toFile();
            attendanceFile = path.toFile();
            firstDay = settings.firstDay();
            firstSlot = settings.firstSlot();
            numberOfDays = settings.numberOfDays();
            slotsPerDay = settings.slotsPerDay();
            slotLength = settings.slotLength();
            breakLength = settings.breakLength();
            spreadEvenly = settings.spreadEvenly();
            finishEarly = settings.finishEarly();
            studentList.clear();
            attendance.values().stream().flatMap(List::stream).distinct().sorted().forEach(studentList::addElement);
            classroomList.clear();
            rooms.keySet().forEach(classroomList::addElement);
            clearSchedule();
            if (loaded != null) showSchedule(loaded);
            else updateStatus();
        } catch (IOException | RuntimeException e) {
            showError(e.getMessage());
        }
    }

    private ScheduleResult restoreResult(ScheduleStore.SavedSchedule saved,
                                         Map<String, Integer> capacities,
                                         Map<String, List<String>> enrolments) throws IOException {
        var period = saved.periodSettings();
        var slots = new SchedulingEngine.OccupiedSlot[period.getNumberOfDays()][period.getSlotsPerDay()];
        var placed = new java.util.HashSet<String>();
        for (var exam : saved.sessions()) {
            var slot = exam.getSlot();
            int day = slot.getDayIndex(), index = slot.getSlotIndex();
            if (day < 0 || day >= slots.length || index < 0 || index >= slots[day].length
                    || !placed.add(exam.getCourseCode())) throw new IOException("Invalid saved exam placement");
            int minutes = saved.examMinutes().getOrDefault(exam.getCourseCode(), period.getSlotLengthMinutes());
            int length = SchedulingEngine.slotsRequired(minutes, period.getSlotLengthMinutes());
            if (length > slots[day].length - index) throw new IOException("Exam block crosses the day boundary.");
            var expected = period.slotAt(day, index);
            if (!expected.getDate().equals(slot.getDate()) || !expected.getStartTime().equals(slot.getStartTime())
                    || !expected.getStartTime().plusMinutes(minutes).equals(slot.getEndTime())) throw new IOException("Invalid saved exam time");
            for (int cell = index; cell < index + length; cell++) {
                var allocations = new ArrayList<SchedulingEngine.OccupiedClassroom>();
                if (slots[day][cell] != null) allocations.addAll(slots[day][cell].occupiedClassrooms());
                exam.getClassroomAllocations().forEach((room, count) -> allocations.add(
                        new SchedulingEngine.OccupiedClassroom(room, count, exam.getCourseCode())));
                slots[day][cell] = new SchedulingEngine.OccupiedSlot(List.of(), day, cell, List.copyOf(allocations));
            }
        }
        var pending = new LinkedHashMap<String, String>();
        var reasons = new LinkedHashMap<String, String>();
        for (var diagnostic : saved.diagnostics()) reasons.put(diagnostic.getCourseCode(), diagnostic.getMessage());
        enrolments.keySet().stream().filter(course -> !placed.contains(course))
                .forEach(course -> pending.put(course, reasons.getOrDefault(course, "No placement recorded")));
        var errors = ScheduleVerifier.verify(capacities, enrolments, slots, pending, saved.examMinutes(), period.getSlotLengthMinutes());
        if (!errors.isEmpty()) throw new IOException(String.join("\n", errors));
        var status = pending.isEmpty() ? ScheduleResult.Status.COMPLETE
                : ScheduleResult.Status.SEARCH_LIMIT;
        if (!pending.isEmpty() && saved.diagnostics().stream().anyMatch(d -> d.getCode().equals("INFEASIBLE")))
            status = ScheduleResult.Status.INFEASIBLE;
        return new ScheduleResult(status, slots, pending, 0);
    }

    private void exportSchedule() {
        if (result == null) {
            showError("Generate a schedule first.");
            return;
        }
        if (!result.isComplete() && JOptionPane.showConfirmDialog(this, "Export the partial result?",
                "Export Schedule", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        Path path = chooseScheduleFile("Export Schedule", "csv", false);
        if (path == null) return;
        try {
            String name = path.getFileName().toString();
            Path missing = result.isComplete() ? null
                    : path.resolveSibling(name.substring(0, name.length() - 4) + "-unscheduled.csv");
            if (missing != null && !allowOverwrite(missing)) return;
            store.exportScheduleCsv(path, store.extractSessions(result.slots(), storagePeriod(), attendance, examMinutes),
                    attendance, missing, result.unplaced());
            statusLabel.setText(" Exported " + path.getFileName());
        } catch (IOException | RuntimeException e) {
            showError(e.getMessage());
        }
    }

    private void updateStatus() {
        String classrooms = classroomFile == null ? "-" : classroomFile.getName();
        String attendance = attendanceFile == null ? "-" : attendanceFile.getName();
        statusLabel.setText(" Classrooms: " + classrooms + "   |   Attendance lists: " + attendance
                + "   |   Period: " + numberOfDays + " days x " + slotsPerDay + " slots, starting " + firstDay);
    }
}
