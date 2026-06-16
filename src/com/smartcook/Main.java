package com.smartcook;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.smartcook.view.SmartCookDashboard;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                // Apply sleek FlatMacDarkLaf design
                UIManager.setLookAndFeel(new FlatMacDarkLaf());
                
                // Customize some global UI properties for a more modern look
                UIManager.put("Button.arc", 15);
                UIManager.put("Component.arc", 15);
                UIManager.put("TextComponent.arc", 15);
                UIManager.put("Panel.background", new Color(18, 18, 18)); // Darker background
                UIManager.put("ScrollBar.thumbArc", 10);
                UIManager.put("ScrollBar.thumbInsets", new java.awt.Insets(2, 2, 2, 2));
                UIManager.put("Button.font", new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 14));
            } catch (Exception e) {
                e.printStackTrace();
            }
            SmartCookDashboard dashboard = new SmartCookDashboard();
            dashboard.setVisible(true);
        });
    }
}
