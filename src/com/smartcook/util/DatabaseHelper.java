package com.smartcook.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseHelper {
    // THAY ĐỔI CÁC THÔNG SỐ NÀY CHO PHÙ HỢP VỚI MÁY CỦA BẠN
    private static final String URL = "jdbc:mysql://localhost:3306/smartcook"; // Tên database là smartcook
    private static final String USER = "root";
    private static final String PASSWORD = ""; // Mật khẩu XAMPP mặc định thường là rỗng

    private static Connection connection = null;

    private DatabaseHelper() {} // Private constructor (Singleton)

    /**
     * Lấy kết nối duy nhất (Singleton Pattern)
     */
    public static Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            try {
                // Đăng ký Driver MySQL (Tùy chọn ở các bản Java mới, nhưng nên có cho chắc chắn)
                Class.forName("com.mysql.cj.jdbc.Driver");
                connection = DriverManager.getConnection(URL, USER, PASSWORD);
                System.out.println("✅ Kết nối Database thành công!");
            } catch (ClassNotFoundException e) {
                System.err.println("❌ Lỗi: Không tìm thấy thư viện MySQL JDBC (mysql-connector-j)!");
                e.printStackTrace();
            }
        }
        return connection;
    }
}
