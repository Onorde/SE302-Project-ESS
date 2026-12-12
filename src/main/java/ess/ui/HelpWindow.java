package ess.ui;

import javax.swing.*;
import java.net.URL;

public class HelpWindow extends JFrame {

    public HelpWindow() {
        setTitle("User Manual");
        setSize(720, 620);
        setLocationRelativeTo(null);

        JEditorPane page = new JEditorPane();
        page.setEditable(false);

        try {
            URL helpFile = getClass().getResource("/help.html");
            page.setPage(helpFile);
        } catch (Exception e) {
            page.setContentType("text/html");
            page.setText("<html><body><h2>The user manual could not be opened.</h2></body></html>");
        }

        add(new JScrollPane(page));
    }
}
