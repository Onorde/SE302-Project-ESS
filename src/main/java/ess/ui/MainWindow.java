package ess.ui;

import ess.io.DatasetImporter;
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

    // Generated schedule: course -> {date, day, time, classrooms}; classroom -> rows {date, day, time, course, seats}
    private Map<String, String[]> placedCourses = new LinkedHashMap<>();
    private Map<String, List<Object[]>> classroomUse = new LinkedHashMap<>();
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
        open.addActionListener(e -> notReady("Open Schedule"));
        save.addActionListener(e -> notReady("Save Schedule"));
        export.addActionListener(e -> notReady("Export Schedule"));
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
        saveButton.addActionListener(e -> notReady("Save Schedule"));
        exportButton.addActionListener(e -> notReady("Export Schedule"));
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
        panel.add(filterPanel, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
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

        SchedulingEngine.OccupiedSlot[][] slots;
        try {
            slots = runScheduler();
        } catch (RuntimeException e) {
            showError("The scheduler stopped with an error:\n" + e);
            return;
        }
        showSchedule(slots);
    }

    // TEMPORARY: calls the engine directly. Replace the body with the WorkspaceController call when it is ready.
    private SchedulingEngine.OccupiedSlot[][] runScheduler() {
        Map<String, List<String>> coursesCopy = new LinkedHashMap<>();
        attendance.forEach((course, ids) -> coursesCopy.put(course, new ArrayList<>(ids)));
        SchedulingEngine engine = new SchedulingEngine(numberOfDays, breakLength, slotsPerDay,
                firstDay, firstSlot, new LinkedHashMap<>(rooms), coursesCopy);
        engine.setSpreadEvenly(spreadEvenly);

        if (scheduleGenerated) engine.GetNewSeed();

        SchedulingEngine.OccupiedSlot[][] bestSlots = null;
        int bestUnassigned = Integer.MAX_VALUE;
        for (int attempt = 0; attempt < 50; attempt++) {
            if (attempt > 0) engine.GetNewSeed();
            engine.RunEngine();
            int unassigned = engine.getUnassignedCourses().size();
            if (unassigned < bestUnassigned) {
                bestUnassigned = unassigned;
                bestSlots = engine.getSlots();
            }
            if (engine.isComplete()) break;
        }
        return bestSlots;
    }

    // Fills the By Course, By Student, By Classroom and Unscheduled tabs from the engine's slots.
    private void showSchedule(SchedulingEngine.OccupiedSlot[][] slots) {
        scheduleGenerated = true;
        placedCourses = new LinkedHashMap<>();
        classroomUse = new LinkedHashMap<>();
        LocalDate start = LocalDate.parse(firstDay, DateTimeFormatter.ofPattern("dd.MM.yyyy"));

        for (int d = 0; d < slots.length; d++) {
            for (int s = 0; s < slots[d].length; s++) {
                SchedulingEngine.OccupiedSlot slot = slots[d][s];
                if (slot == null || slot.occupiedClassrooms() == null) continue;
                LocalDate date = start.plusDays(d);
                String dateText = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
                String dayText = date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
                LocalTime begin = LocalTime.parse(firstSlot).plusMinutes((long) s * (slotLength + breakLength));
                String timeText = begin + " - " + begin.plusMinutes(slotLength);

                Map<String, List<SchedulingEngine.OccupiedClassroom>> byCourse = new LinkedHashMap<>();
                for (SchedulingEngine.OccupiedClassroom room : slot.occupiedClassrooms()) {
                    byCourse.computeIfAbsent(room.courseCode(), c -> new ArrayList<>()).add(room);
                    Integer cap = rooms.get(room.classroomID());
                    String seatsText = cap == null ? String.valueOf(room.roomSize()) : room.roomSize() + " / " + cap;
                    classroomUse.computeIfAbsent(room.classroomID(), r -> new ArrayList<>())
                            .add(new Object[]{dateText, dayText, timeText, room.courseCode(), seatsText});
                }

                byCourse.forEach((course, assignedRooms) -> {
                    boolean split = assignedRooms.size() > 1;
                    String roomText = String.join(", ", assignedRooms.stream()
                            .map(r -> split ? r.classroomID() + " (" + r.roomSize() + ")" : r.classroomID())
                            .toList());
                    placedCourses.put(course, new String[]{dateText, dayText, timeText, roomText});
                });
            }
        }

        courseTable.setRowCount(0);
        unscheduledTable.setRowCount(0);
        attendance.forEach((course, ids) -> {
            String[] p = placedCourses.get(course);
            if (p == null) {
                courseTable.addRow(new Object[]{course, ids.size(), null, null, null, "Unscheduled"});
                unscheduledTable.addRow(new Object[]{course, ids.size(), "No slot or classroom satisfies the rules"});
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
            statusLabel.setText(" INFEASIBLE: " + unscheduled + " of " + attendance.size() + " courses could not be scheduled.");
            JOptionPane.showMessageDialog(this,
                    unscheduled + " course(s) could not be scheduled.\n"
                            + "Add exam days or slots in Exam Period Settings and generate again.",
                    "No complete solution", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void notReady(String feature) {
        statusLabel.setText(" " + feature + " is not ready yet.");
    }

    private void updateStatus() {
        String classrooms = classroomFile == null ? "-" : classroomFile.getName();
        String attendance = attendanceFile == null ? "-" : attendanceFile.getName();
        statusLabel.setText(" Classrooms: " + classrooms + "   |   Attendance lists: " + attendance
                + "   |   Period: " + numberOfDays + " days x " + slotsPerDay + " slots, starting " + firstDay);
    }
}
