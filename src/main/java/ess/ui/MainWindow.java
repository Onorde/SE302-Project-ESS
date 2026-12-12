package ess.ui;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.File;

public class MainWindow extends JFrame {

    private File classroomFile;
    private File attendanceFile;

    private String firstDay = "04.01.2027";
    private int numberOfDays = 10;
    private int slotsPerDay = 4;
    private String firstSlot = "09:00";
    private int slotLength = 120;
    private int breakLength = 30;

    private JLabel statusLabel = new JLabel();
    private JTabbedPane tabs = new JTabbedPane();

    private DefaultTableModel courseTable = createTable("Course", "Students", "Date", "Day", "Time", "Classroom(s)");
    private DefaultTableModel studentTable = createTable("Date", "Day", "Time", "Course", "Classroom(s)");
    private DefaultTableModel classroomTable = createTable("Date", "Day", "Time", "Course", "Seats used");
    private DefaultTableModel unscheduledTable = createTable("Course", "Students", "Reason");

    private DefaultListModel<String> studentList = new DefaultListModel<>();
    private DefaultListModel<String> classroomList = new DefaultListModel<>();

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
        importCourses.addActionListener(e -> notReady("Import Course List"));
        importStudents.addActionListener(e -> notReady("Import Student List"));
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
        filterPanel.add(new JTextField(20));
        panel.add(filterPanel, BorderLayout.NORTH);
        panel.add(new JScrollPane(new JTable(courseTable)), BorderLayout.CENTER);
        return panel;
    }

    private JSplitPane createListPanel(String title, DefaultListModel<String> listModel, DefaultTableModel tableModel) {
        JList<String> list = new JList<>(listModel);
        JPanel left = new JPanel(new BorderLayout());
        left.add(new JLabel(" " + title), BorderLayout.NORTH);
        left.add(new JScrollPane(list), BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, new JScrollPane(new JTable(tableModel)));
        splitPane.setDividerLocation(200);
        return splitPane;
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

    private void importClassrooms() {
        File file = chooseCsvFile("Import Classrooms");
        if (file != null) {
            classroomFile = file;
            updateStatus();
        }
    }

    private void importAttendanceLists() {
        File file = chooseCsvFile("Import Attendance Lists");
        if (file != null) {
            attendanceFile = file;
            updateStatus();
        }
    }

    private void openPeriodSettings() {
        PeriodDialog dialog = new PeriodDialog(this, firstDay, numberOfDays, slotsPerDay, firstSlot, slotLength, breakLength);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            firstDay = dialog.getFirstDay();
            numberOfDays = dialog.getNumberOfDays();
            slotsPerDay = dialog.getSlotsPerDay();
            firstSlot = dialog.getFirstSlot();
            slotLength = dialog.getSlotLength();
            breakLength = dialog.getBreakLength();
            updateStatus();
        }
    }

    private void generateSchedule() {
        if (classroomFile == null || attendanceFile == null) {
            JOptionPane.showMessageDialog(this, "Import the classrooms file and the attendance lists file first.",
                    "Data missing", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        notReady("Generate Schedule");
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
