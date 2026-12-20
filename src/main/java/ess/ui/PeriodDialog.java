package ess.ui;

import javax.swing.*;
import java.awt.*;

public class PeriodDialog extends JDialog {

    private JTextField firstDayField = new JTextField(10);
    private JSpinner daysSpinner = new JSpinner(new SpinnerNumberModel(10, 1, 60, 1));
    private JSpinner slotsSpinner = new JSpinner(new SpinnerNumberModel(4, 1, 10, 1));
    private JTextField firstSlotField = new JTextField(5);
    private JSpinner lengthSpinner = new JSpinner(new SpinnerNumberModel(120, 30, 300, 15));
    private JSpinner breakSpinner = new JSpinner(new SpinnerNumberModel(30, 0, 120, 5));
    private JCheckBox spreadCheck = new JCheckBox("Spread exams evenly over the exam days");
    private JCheckBox earlyCheck = new JCheckBox("Finish the exams in as few days as possible");

    private boolean saved = false;

    public PeriodDialog(JFrame owner, String firstDay, int days, int slots, String firstSlot, int length, int breakTime) {
        this(owner, firstDay, days, slots, firstSlot, length, breakTime, false, false);
    }

    public PeriodDialog(JFrame owner, String firstDay, int days, int slots, String firstSlot, int length, int breakTime,
                        boolean spreadEvenly, boolean finishEarly) {
        super(owner, "Exam Period Settings", true);

        firstDayField.setText(firstDay);
        daysSpinner.setValue(days);
        slotsSpinner.setValue(slots);
        firstSlotField.setText(firstSlot);
        lengthSpinner.setValue(length);
        breakSpinner.setValue(breakTime);
        spreadCheck.setSelected(spreadEvenly);
        earlyCheck.setSelected(!spreadEvenly && finishEarly);

        spreadCheck.addActionListener(e -> {
            if (spreadCheck.isSelected()) earlyCheck.setSelected(false);
        });
        earlyCheck.addActionListener(e -> {
            if (earlyCheck.isSelected()) spreadCheck.setSelected(false);
        });

        JPanel periodPanel = new JPanel(new GridLayout(6, 2, 8, 8));
        periodPanel.setBorder(BorderFactory.createTitledBorder("Exam period"));
        periodPanel.add(new JLabel("First exam day (dd.mm.yyyy):"));
        periodPanel.add(firstDayField);
        periodPanel.add(new JLabel("Number of exam days:"));
        periodPanel.add(daysSpinner);
        periodPanel.add(new JLabel("Slots per day:"));
        periodPanel.add(slotsSpinner);
        periodPanel.add(new JLabel("First slot starts at (hh:mm):"));
        periodPanel.add(firstSlotField);
        periodPanel.add(new JLabel("Slot length (minutes):"));
        periodPanel.add(lengthSpinner);
        periodPanel.add(new JLabel("Break between slots (minutes):"));
        periodPanel.add(breakSpinner);

        JCheckBox rule1 = new JCheckBox("A student never has exams in two consecutive slots (required)", true);
        JCheckBox rule2 = new JCheckBox("A student has at most 2 exams in one day (required)", true);
        rule1.setEnabled(false);
        rule2.setEnabled(false);

        JPanel rulesPanel = new JPanel(new GridLayout(4, 1));
        rulesPanel.setBorder(BorderFactory.createTitledBorder("Scheduling rules"));
        rulesPanel.add(rule1);
        rulesPanel.add(rule2);
        rulesPanel.add(spreadCheck);
        rulesPanel.add(earlyCheck);

        JButton okButton = new JButton("OK");
        JButton cancelButton = new JButton("Cancel");
        okButton.addActionListener(e -> save());
        cancelButton.addActionListener(e -> dispose());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.add(okButton);
        buttonPanel.add(cancelButton);

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        content.add(periodPanel, BorderLayout.NORTH);
        content.add(rulesPanel, BorderLayout.CENTER);
        content.add(buttonPanel, BorderLayout.SOUTH);
        setContentPane(content);

        pack();
        setLocationRelativeTo(owner);
    }

    private void save() {
        if (!firstDayField.getText().matches("\\d{2}\\.\\d{2}\\.\\d{4}")) {
            JOptionPane.showMessageDialog(this, "Please write the date as dd.mm.yyyy");
            return;
        }
        if (!firstSlotField.getText().matches("\\d{2}:\\d{2}")) {
            JOptionPane.showMessageDialog(this, "Please write the time as hh:mm");
            return;
        }
        try {
            for (JSpinner field : new JSpinner[]{daysSpinner, slotsSpinner, lengthSpinner, breakSpinner}) {
                field.commitEdit();
            }
            var format = java.time.format.DateTimeFormatter.ofPattern("dd.MM.uuuu")
                    .withResolverStyle(java.time.format.ResolverStyle.STRICT);
            java.time.LocalDate.parse(getFirstDay(), format);
            int start = java.time.LocalTime.parse(getFirstSlot()).toSecondOfDay() / 60;
            int end = start + getSlotsPerDay() * getSlotLength() + (getSlotsPerDay() - 1) * getBreakLength();
            if (end >= 24 * 60) {
                JOptionPane.showMessageDialog(this, "The last exam must end before midnight.");
                return;
            }
        } catch (java.text.ParseException | java.time.DateTimeException e) {
            JOptionPane.showMessageDialog(this, "Check the date, start time and numeric values.");
            return;
        }
        saved = true;
        dispose();
    }

    public boolean isSaved() {
        return saved;
    }

    public String getFirstDay() {
        return firstDayField.getText();
    }

    public int getNumberOfDays() {
        return (Integer) daysSpinner.getValue();
    }

    public int getSlotsPerDay() {
        return (Integer) slotsSpinner.getValue();
    }

    public String getFirstSlot() {
        return firstSlotField.getText();
    }

    public int getSlotLength() {
        return (Integer) lengthSpinner.getValue();
    }

    public int getBreakLength() {
        return (Integer) breakSpinner.getValue();
    }

    public boolean isSpreadEvenly() {
        return spreadCheck.isSelected();
    }

    public boolean isFinishEarly() {
        return earlyCheck.isSelected();
    }
}
