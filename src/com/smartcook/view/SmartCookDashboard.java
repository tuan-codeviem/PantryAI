package com.smartcook.view;

import com.smartcook.service.GeminiClient;
import com.smartcook.util.DatabaseHelper;
import com.smartcook.util.ImageUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.*;
import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import com.smartcook.util.IconUtils;

public class SmartCookDashboard extends JFrame {

    private JPanel leftInventoryPanel;
    private JPanel middleDropzonePanel;
    private JPanel rightRecipePanel;
    private JLabel dropzoneLabel;
    private JEditorPane recipeArea;
    private GeminiClient apiService;
    private JTextField searchField;
    private JButton generateBtn;
    
    // UI Table Components
    private JTable inventoryTable;
    private DefaultTableModel tableModel;
    
    // Component đồ họa 2D mới
    private NutritionChartPanel nutritionChart;

    // Lưu trữ nguyên liệu
    private List<String> currentIngredients;
    private List<String> expiringIngredients; // Dùng cho Rescue Mode

    public SmartCookDashboard() {
        apiService = new GeminiClient();
        currentIngredients = new ArrayList<>();
        expiringIngredients = new ArrayList<>();

        setTitle("SmartCook AI Dashboard ✨ - Senior Edition");
        setSize(1400, 850);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null); 
        setLayout(new BorderLayout()); 
        
        initUI();
        loadInventoryFromDB(); // Tải dữ liệu từ DB ngay khi khởi động
    }

    private void initUI() {
        JPanel mainWrapper = new JPanel(new BorderLayout());
        mainWrapper.setBorder(new EmptyBorder(20, 20, 20, 20));

        JPanel mainPanel = new JPanel(new GridLayout(1, 3, 20, 0));

        // ============================================
        // LEFT COLUMN: Inventory (JTable + CRUD)
        // ============================================
        leftInventoryPanel = createStyledPanel("Inventory (MySQL)", "inventory.png");
        
        // Setup Table
        String[] columns = {"ID", "Ingredient", "Qty", "Expiry Date"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        inventoryTable = new JTable(tableModel);
        inventoryTable.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        inventoryTable.setRowHeight(35);
        inventoryTable.putClientProperty("JTable.showHorizontalLines", true);
        inventoryTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 14));
        
        // Renderer cho Expiry Rescue (Đổi màu đỏ nếu sắp hết hạn <= 3 ngày)
        inventoryTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                String dateStr = (String) table.getModel().getValueAt(row, 3);
                try {
                    if (dateStr != null && !dateStr.isEmpty() && !dateStr.equals("N/A")) {
                        LocalDate expiry = LocalDate.parse(dateStr);
                        long daysBetween = ChronoUnit.DAYS.between(LocalDate.now(), expiry);
                        if (daysBetween <= 3) {
                            c.setBackground(new Color(150, 40, 40)); // Đỏ cảnh báo
                            c.setForeground(Color.WHITE);
                            if (!expiringIngredients.contains(table.getModel().getValueAt(row, 1).toString())) {
                                expiringIngredients.add(table.getModel().getValueAt(row, 1).toString());
                            }
                        } else {
                            c.setBackground(isSelected ? table.getSelectionBackground() : table.getBackground());
                            c.setForeground(isSelected ? table.getSelectionForeground() : table.getForeground());
                        }
                    }
                } catch (Exception e) {}
                return c;
            }
        });

        JScrollPane tableScroll = new JScrollPane(inventoryTable);
        leftInventoryPanel.add(tableScroll, BorderLayout.CENTER);
        
        // Action Panel dưới cùng (CRUD)
        JPanel actionPanel = new JPanel(new GridLayout(2, 2, 5, 5));
        actionPanel.setOpaque(false);
        actionPanel.setBorder(new EmptyBorder(10, 0, 0, 0));
        
        JButton btnAdd = new JButton("Add", IconUtils.loadIcon("add.png", 16, 16));
        JButton btnEdit = new JButton("Edit", IconUtils.loadIcon("edit.png", 16, 16));
        JButton btnDel = new JButton("Delete", IconUtils.loadIcon("delete.png", 16, 16));
        JButton btnRescue = new JButton("Rescue Mode", IconUtils.loadIcon("rescue.png", 16, 16));
        btnRescue.setBackground(new Color(220, 50, 50));
        btnRescue.setForeground(Color.WHITE);
        
        btnAdd.addActionListener(e -> addIngredientManual());
        btnDel.addActionListener(e -> deleteSelectedIngredient());
        btnRescue.addActionListener(e -> activateRescueMode());
        
        actionPanel.add(btnAdd);
        actionPanel.add(btnEdit);
        actionPanel.add(btnDel);
        actionPanel.add(btnRescue);
        leftInventoryPanel.add(actionPanel, BorderLayout.SOUTH);

        // ============================================
        // MIDDLE COLUMN: Smart Dropzone & Search
        // ============================================
        middleDropzonePanel = createStyledPanel("AI Dropzone & Generator", "ai.png");
        
        JPanel searchWrapper = new JPanel(new BorderLayout(10, 0));
        searchWrapper.setBorder(new EmptyBorder(0, 0, 15, 0));
        searchWrapper.setOpaque(false);
        
        searchField = new JTextField();
        searchField.putClientProperty("JTextField.placeholderText", "Desired recipe (e.g. Beef Steak)");
        searchField.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        searchField.setPreferredSize(new Dimension(0, 45));
        
        generateBtn = new JButton("Generate", IconUtils.loadIcon("generate.png", 20, 20));
        generateBtn.setBackground(new Color(0, 210, 255));
        generateBtn.setForeground(Color.BLACK);
        generateBtn.addActionListener(e -> handleGenerateRecipe(searchField.getText().trim()));
        
        searchWrapper.add(searchField, BorderLayout.CENTER);
        searchWrapper.add(generateBtn, BorderLayout.EAST);
        middleDropzonePanel.add(searchWrapper, BorderLayout.NORTH);

        dropzoneLabel = new JLabel("<html><div style='text-align: center;'>Drag & Drop Image Here<br><span style='font-size: 11px; color: gray;'>AI will extract ingredients</span></div></html>", SwingConstants.CENTER);
        dropzoneLabel.setIcon(IconUtils.loadIcon("ai.png", 48, 48));
        dropzoneLabel.setVerticalTextPosition(SwingConstants.BOTTOM);
        dropzoneLabel.setHorizontalTextPosition(SwingConstants.CENTER);
        dropzoneLabel.setIconTextGap(15);
        dropzoneLabel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createEmptyBorder(10, 10, 10, 10),
            BorderFactory.createDashedBorder(new Color(120, 120, 120), 4, 15, 8, true)
        ));
        dropzoneLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        dropzoneLabel.setForeground(new Color(200, 200, 200));
        dropzoneLabel.setBackground(new Color(35, 35, 35));
        setupDropzone(dropzoneLabel); 
        middleDropzonePanel.add(dropzoneLabel, BorderLayout.CENTER);

        // ============================================
        // RIGHT COLUMN: Recipe & Nutrition Chart
        // ============================================
        rightRecipePanel = createStyledPanel("Recipe & Nutrition", "recipe.png");
        
        recipeArea = new JEditorPane();
        recipeArea.setContentType("text/html");
        recipeArea.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        recipeArea.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        recipeArea.setEditable(false);
        recipeArea.setOpaque(false);
        setHtmlRecipe("<h3 style='color: #888888; text-align: center;'><br><br>Waiting for AI Recipe...</h3>");
        
        JScrollPane recipeScroll = new JScrollPane(recipeArea);
        recipeScroll.setBorder(BorderFactory.createEmptyBorder());
        recipeScroll.setOpaque(false);
        recipeScroll.getViewport().setOpaque(false);
        rightRecipePanel.add(recipeScroll, BorderLayout.CENTER);
        
        // Thêm Biểu đồ Dinh dưỡng (Nutrition Visualizer)
        nutritionChart = new NutritionChartPanel();
        rightRecipePanel.add(nutritionChart, BorderLayout.SOUTH);

        // Add columns
        mainPanel.add(leftInventoryPanel);
        mainPanel.add(middleDropzonePanel);
        mainPanel.add(rightRecipePanel);

        mainWrapper.add(mainPanel, BorderLayout.CENTER);
        
        JLabel headerLabel = new JLabel("SmartCook AI Dashboard", IconUtils.loadIcon("recipe.png", 32, 32), SwingConstants.CENTER);
        headerLabel.setFont(new Font("Segoe UI", Font.BOLD, 32));
        headerLabel.setBorder(new EmptyBorder(0, 0, 25, 0));
        headerLabel.setForeground(new Color(255, 255, 255));
        mainWrapper.add(headerLabel, BorderLayout.NORTH);

        add(mainWrapper, BorderLayout.CENTER);
    }

    private JPanel createStyledPanel(String title, String iconName) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(30, 30, 30));
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(60, 60, 60), 1, true),
            new EmptyBorder(20, 20, 20, 20)
        ));
        
        JLabel titleLabel = new JLabel(title);
        titleLabel.setIcon(IconUtils.loadIcon(iconName, 24, 24));
        titleLabel.setIconTextGap(10);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        titleLabel.setForeground(new Color(0, 210, 255));
        titleLabel.setBorder(new EmptyBorder(0, 0, 20, 0));
        panel.add(titleLabel, BorderLayout.NORTH);
        return panel;
    }

    // ============================================
    // DATABASE & CRUD LOGIC
    // ============================================
    private void loadInventoryFromDB() {
        tableModel.setRowCount(0);
        currentIngredients.clear();
        expiringIngredients.clear();
        
        try (Connection conn = DatabaseHelper.getConnection()) {
            if (conn != null) {
                String sql = "SELECT u.inventory_id, i.name, u.quantity, u.expiry_date " +
                             "FROM user_inventory u JOIN ingredients i ON u.ingredient_id = i.ingredient_id";
                PreparedStatement stmt = conn.prepareStatement(sql);
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    String id = rs.getString("inventory_id");
                    String name = rs.getString("name");
                    String qty = rs.getString("quantity");
                    String expiry = rs.getString("expiry_date");
                    tableModel.addRow(new Object[]{id, name, qty, expiry});
                    currentIngredients.add(name);
                }
            } else {
                loadMockData();
            }
        } catch (Exception e) {
            System.err.println("Database load failed. Loading mock data...");
            loadMockData();
        }
    }

    private void loadMockData() {
        tableModel.addRow(new Object[]{"1", "Tomato", "500", "2026-06-30"});
        tableModel.addRow(new Object[]{"2", "Milk", "1", LocalDate.now().plusDays(2).toString()}); // Expiring soon!
        tableModel.addRow(new Object[]{"3", "Beef", "300", "2026-06-25"});
        currentIngredients.addAll(List.of("Tomato", "Milk", "Beef"));
    }

    private void addIngredientManual() {
        String name = JOptionPane.showInputDialog(this, "Enter ingredient name:");
        if (name != null && !name.trim().isEmpty()) {
            tableModel.addRow(new Object[]{"NEW", name, "1", LocalDate.now().plusDays(7).toString()});
            currentIngredients.add(name);
            // Thực tế sẽ gọi DatabaseHelper để INSERT vào DB
            JOptionPane.showMessageDialog(this, "Added locally. (DB Insert logic pending)");
        }
    }

    private void deleteSelectedIngredient() {
        int row = inventoryTable.getSelectedRow();
        if (row >= 0) {
            String id = (String) tableModel.getValueAt(row, 0);
            String name = (String) tableModel.getValueAt(row, 1);
            tableModel.removeRow(row);
            currentIngredients.remove(name);
            // Thực tế sẽ gọi DatabaseHelper để DELETE
        }
    }

    // ============================================
    // RESCUE MODE
    // ============================================
    private void activateRescueMode() {
        if (expiringIngredients.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Tủ lạnh của bạn an toàn! Không có đồ nào sắp hết hạn.");
            return;
        }
        String promptMsg = "Rescue Mode! Use: " + String.join(", ", expiringIngredients);
        searchField.setText(promptMsg);
        handleGenerateRecipe(promptMsg);
    }

    // ============================================
    // AI LOGIC
    // ============================================
    private void setupDropzone(JLabel dropzone) {
        new DropTarget(dropzone, new DropTargetListener() {
            public void dragEnter(DropTargetDragEvent dtde) { dropzone.setBackground(new Color(60, 60, 60)); dropzone.setOpaque(true); dropzone.repaint(); }
            public void dragExit(DropTargetEvent dte) { dropzone.setBackground(new Color(35, 35, 35)); dropzone.repaint(); }
            public void dragOver(DropTargetDragEvent dtde) {}
            public void dropActionChanged(DropTargetDragEvent dtde) {}

            public void drop(DropTargetDropEvent dtde) {
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY);
                    List<File> droppedFiles = (List<File>) dtde.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    if (!droppedFiles.isEmpty()) {
                        File file = droppedFiles.get(0); 
                        dropzoneLabel.setText("<html><div style='text-align: center;'><span style='color: #00E676;'>⏳ Processing: " + file.getName() + "</span></div></html>");
                        setHtmlRecipe("<h3 style='color: #00D2FF;'>🔄 Calling Google Gemini Vision API...</h3>");
                        executeVisionExtraction(file);
                    }
                } catch (Exception ex) {
                    setHtmlRecipe("<h3 style='color: #FF5252;'>❌ Drop Error: " + ex.getMessage() + "</h3>");
                }
                dropzone.setBackground(new Color(35, 35, 35));
                dropzone.repaint();
            }
        });
    }

    private void executeVisionExtraction(File imageFile) {
        SwingWorker<List<String>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<String> doInBackground() throws Exception {
                String base64Image = ImageUtils.convertToBase64(imageFile);
                return apiService.extractIngredientsFromImage(base64Image);
            }

            @Override
            protected void done() {
                try {
                    List<String> ingredients = get(); 
                    if (ingredients != null && !ingredients.isEmpty()) {
                        currentIngredients.addAll(ingredients); 
                        
                        // Cập nhật lên Table Tạm thời
                        for (String item : ingredients) {
                            tableModel.addRow(new Object[]{"AI", item, "1", "N/A"});
                        }
                        
                        StringBuilder html = new StringBuilder();
                        html.append("<h3 style='color: #00E676;'>✅ Found & Added to Inventory:</h3><ul>");
                        for (String item : ingredients) {
                            html.append("<li>").append(item).append("</li>");
                        }
                        html.append("</ul><p>Now, type a recipe name and click <b>Generate</b>!</p>");
                        setHtmlRecipe(html.toString());
                    }
                    dropzoneLabel.setText("<html><div style='text-align: center;'>📸<br><br>Drag & Drop Image Here</div></html>");
                } catch (Exception e) {
                    setHtmlRecipe("<h3 style='color: #FF5252;'>❌ API Error: " + e.getMessage() + "</h3>");
                    dropzoneLabel.setText("<html><div style='text-align: center;'>📸<br><br>Drag & Drop Image Here</div></html>");
                }
            }
        };
        worker.execute();
    }

    private void handleGenerateRecipe(String desired) {
        if (desired.isEmpty()) {
            setHtmlRecipe("<h3 style='color: #FF5252;'>⚠️ Please enter a recipe name first!</h3>");
            return;
        }

        setHtmlRecipe("<h3 style='color: #00D2FF;'>🔄 Generating Flex-Recipe for: " + desired + "</h3><p>Please wait...</p>");
        generateBtn.setEnabled(false);
        nutritionChart.setNutritionData(null); // Clear old chart

        SwingWorker<JSONObject, Void> worker = new SwingWorker<>() {
            @Override
            protected JSONObject doInBackground() throws Exception {
                return apiService.generateFlexRecipe(currentIngredients, desired);
            }

            @Override
            protected void done() {
                generateBtn.setEnabled(true);
                try {
                    JSONObject result = get();
                    if (result.has("error") && "404_RECIPE".equals(result.getString("error"))) {
                        JSONArray suggestions = result.getJSONArray("suggestions");
                        StringBuilder html = new StringBuilder();
                        html.append("<h2 style='color: #FF5252;'>❌ Missing Core Ingredients!</h2>");
                        html.append("<p>You don't have enough ingredients to make <b>").append(desired).append("</b>.</p>");
                        html.append("<h3 style='color: #00D2FF;'>💡 Why not try these instead:</h3><ul>");
                        for (int i = 0; i < suggestions.length(); i++) {
                            html.append("<li><b style='color: #DDDDDD;'>").append(suggestions.getString(i)).append("</b></li>");
                        }
                        html.append("</ul>");
                        setHtmlRecipe(html.toString());
                    } else {
                        StringBuilder html = new StringBuilder();
                        html.append("<h2 style='color: #00E676;'>✨ ").append(result.optString("name", desired)).append("</h2>");
                        
                        if (result.has("ingredients")) {
                            html.append("<h3 style='color: #00D2FF;'>🛒 Ingredients:</h3><ul>");
                            JSONArray arr = result.optJSONArray("ingredients");
                            if (arr != null) {
                                for(int i=0; i<arr.length(); i++) {
                                    Object item = arr.get(i);
                                    String text = (item instanceof JSONObject) ? item.toString() : item.toString();
                                    html.append("<li>").append(text).append("</li>");
                                }
                            }
                            html.append("</ul>");
                        }
                        
                        if (result.has("steps")) {
                            html.append("<h3 style='color: #00D2FF;'>👨‍🍳 Instructions:</h3><ol>");
                            JSONArray arr = result.optJSONArray("steps");
                            if (arr != null) {
                                for(int i=0; i<arr.length(); i++) {
                                    Object item = arr.get(i);
                                    String text = (item instanceof JSONObject) ? item.toString() : item.toString();
                                    html.append("<li>").append(text).append("</li>");
                                }
                            }
                            html.append("</ol>");
                        }
                        
                        setHtmlRecipe(html.toString());
                        
                        // Fake một JSON Nutrition để test biểu đồ đồ hoạ (Thực tế sẽ parse từ Gemini trả về)
                        JSONObject mockNutrition = new JSONObject();
                        mockNutrition.put("calories", 450);
                        mockNutrition.put("protein", 35);
                        mockNutrition.put("fat", 20);
                        nutritionChart.setNutritionData(mockNutrition);
                    }
                } catch (Exception e) {
                    setHtmlRecipe("<h3 style='color: #FF5252;'>❌ Generate Error: " + e.getMessage() + "</h3>");
                    e.printStackTrace();
                }
            }
        };
        worker.execute();
    }

    private void setHtmlRecipe(String bodyHtml) {
        recipeArea.setText("<html><body style='color: #DDDDDD; font-family: Segoe UI; font-size: 14px; padding: 10px;'>" + bodyHtml + "</body></html>");
    }
}
