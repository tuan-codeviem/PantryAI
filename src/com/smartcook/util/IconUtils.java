package com.smartcook.util;

import javax.swing.*;
import java.awt.*;
import java.net.URL;

public class IconUtils {
    /**
     * Tải Icon một cách an toàn từ thư mục src/icons/
     * Tránh lỗi NullPointerException khi build ra file JAR
     */
    public static ImageIcon loadIcon(String filename, int width, int height) {
        try {
            // Dấu "/" báo hiệu bắt đầu từ thư mục root của classpath (tức là src/)
            URL imgUrl = IconUtils.class.getResource("/icons/" + filename);
            if (imgUrl != null) {
                ImageIcon icon = new ImageIcon(imgUrl);
                Image img = icon.getImage().getScaledInstance(width, height, Image.SCALE_SMOOTH);
                return new ImageIcon(img);
            } else {
                System.err.println("❌ Không tìm thấy file icon: /icons/" + filename);
                return null;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
