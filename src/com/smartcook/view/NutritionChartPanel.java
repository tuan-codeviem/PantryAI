package com.smartcook.view;

import org.json.JSONObject;

import javax.swing.*;
import java.awt.*;

public class NutritionChartPanel extends JPanel {
    private int calories = 0;
    private int protein = 0;
    private int fat = 0;
    
    public NutritionChartPanel() {
        setOpaque(false); // Xuyên thấu nền
        setPreferredSize(new Dimension(350, 150));
    }
    
    /**
     * Cập nhật dữ liệu từ chuỗi JSON
     * Mẫu: {"calories": 300, "protein": 20, "fat": 15}
     */
    public void setNutritionData(JSONObject nutritionJson) {
        if (nutritionJson != null) {
            this.calories = nutritionJson.optInt("calories", 0);
            this.protein = nutritionJson.optInt("protein", 0);
            this.fat = nutritionJson.optInt("fat", 0);
        } else {
            this.calories = 0;
            this.protein = 0;
            this.fat = 0;
        }
        repaint(); // Yêu cầu Swing vẽ lại (gọi paintComponent)
    }
    
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (calories == 0 && protein == 0 && fat == 0) return;
        
        Graphics2D g2 = (Graphics2D) g;
        // Bật chống răng cưa (Antialiasing) cho hình ảnh mịn màng
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        
        int w = getWidth() - 40; // Trừ viền trái phải
        int maxVal = Math.max(calories, Math.max(protein * 15, fat * 15)); // Scale tương đối để thanh không bị quá ngắn
        if (maxVal == 0) maxVal = 1;
        
        Font font = new Font("Segoe UI", Font.BOLD, 13);
        g2.setFont(font);
        
        // --- 1. Vẽ Calories (Màu Cam) ---
        int calWidth = (int)((calories / (float)maxVal) * w);
        if (calWidth < 50) calWidth = 50; // Chiều rộng tối thiểu
        g2.setColor(new Color(255, 140, 0)); // Orange
        g2.fillRoundRect(20, 20, calWidth, 25, 12, 12);
        g2.setColor(Color.WHITE);
        g2.drawString("Calories: " + calories + " kcal", 30, 37);
        
        // --- 2. Vẽ Protein (Màu Xanh lá) ---
        int proWidth = (int)(((protein * 15) / (float)maxVal) * w);
        if (proWidth < 50) proWidth = 50;
        g2.setColor(new Color(0, 200, 100)); // Green
        g2.fillRoundRect(20, 60, proWidth, 25, 12, 12);
        g2.setColor(Color.WHITE);
        g2.drawString("Protein: " + protein + " g", 30, 77);
        
        // --- 3. Vẽ Fat (Màu Đỏ) ---
        int fatWidth = (int)(((fat * 15) / (float)maxVal) * w);
        if (fatWidth < 50) fatWidth = 50;
        g2.setColor(new Color(220, 50, 50)); // Red
        g2.fillRoundRect(20, 100, fatWidth, 25, 12, 12);
        g2.setColor(Color.WHITE);
        g2.drawString("Fat: " + fat + " g", 30, 117);
    }
}
