
package ess;

import ess.ui.MainWindow;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;
import java.util.Collections;

public class Main {

    // 1.0 = normal size, 1.25 = a bit larger, 1.5 = large, 2.0 = double
    private static final float FONT_SCALE = 1.25f;

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            System.out.println("Could not set look and feel");
        }

        scaleFonts(FONT_SCALE);

        SwingUtilities.invokeLater(() -> {
            MainWindow window = new MainWindow();
            window.setVisible(true);
        });
    }

    private static void scaleFonts(float factor) {
        for (Object key : Collections.list(UIManager.getDefaults().keys())) {
            Object value = UIManager.get(key);
            if (value instanceof FontUIResource font) {
                UIManager.put(key, new FontUIResource(font.deriveFont(font.getSize2D() * factor)));
            }
        }
        float tableFont = UIManager.getFont("Table.font").getSize2D();
        UIManager.put("Table.rowHeight", Math.round(tableFont * 1.6f));
    }
}
