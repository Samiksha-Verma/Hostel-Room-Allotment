package hostel;

import java.sql.*;
import java.util.*;

/** SQLite connection, schema and small JDBC helpers. All queries use PreparedStatement. */
final class Db {
    private Db() {}

    static final String URL = "jdbc:sqlite:" + System.getProperty("hostel.db", "hostel.db");

    private static final String[] SCHEMA = {
        """
        CREATE TABLE IF NOT EXISTS students(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          name TEXT NOT NULL,
          roll_no TEXT NOT NULL UNIQUE,
          branch TEXT NOT NULL,
          year INTEGER NOT NULL CHECK(year BETWEEN 1 AND 4),
          phone TEXT)""",
        """
        CREATE TABLE IF NOT EXISTS rooms(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          room_no TEXT NOT NULL UNIQUE,
          floor INTEGER NOT NULL CHECK(floor >= 0),
          capacity INTEGER NOT NULL CHECK(capacity BETWEEN 1 AND 10),
          occupied_count INTEGER NOT NULL DEFAULT 0 CHECK(occupied_count >= 0))""",
        """
        CREATE TABLE IF NOT EXISTS allotments(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          student_id INTEGER NOT NULL REFERENCES students(id) ON DELETE CASCADE,
          room_id INTEGER NOT NULL REFERENCES rooms(id) ON DELETE CASCADE,
          allot_date TEXT NOT NULL,
          vacate_date TEXT,
          status TEXT NOT NULL DEFAULT 'Active' CHECK(status IN ('Active','Vacated')))""",
        // Database-level guarantee: one student can hold only one active room.
        "CREATE UNIQUE INDEX IF NOT EXISTS one_active_per_student ON allotments(student_id) WHERE status = 'Active'"
    };

    static Connection open() throws SQLException {
        Connection c = DriverManager.getConnection(URL);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON");
            s.execute("PRAGMA busy_timeout = 5000");
        }
        return c;
    }

    static void init() throws SQLException {
        try (Connection c = open(); Statement s = c.createStatement()) {
            for (String ddl : SCHEMA) s.execute(ddl);
        }
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
    }

    static List<Map<String, Object>> query(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                List<Map<String, Object>> rows = new ArrayList<>();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= md.getColumnCount(); i++) row.put(md.getColumnLabel(i), rs.getObject(i));
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    static Map<String, Object> one(Connection c, String sql, Object... params) throws SQLException {
        List<Map<String, Object>> rows = query(c, sql, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    static int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    static long insert(Connection c, String sql, Object... params) throws SQLException {
        update(c, sql, params);
        Map<String, Object> r = one(c, "SELECT last_insert_rowid() AS id");
        return ((Number) r.get("id")).longValue();
    }

    /** Turns low-level constraint errors into friendly API errors. */
    static RuntimeException translate(SQLException e) {
        String m = String.valueOf(e.getMessage());
        if (m.contains("students.roll_no")) return ApiException.conflict("A student with this roll number already exists");
        if (m.contains("rooms.room_no")) return ApiException.conflict("A room with this number already exists");
        if (m.contains("allotments.student_id")) return ApiException.conflict("This student already has an active room");
        return new RuntimeException(e);
    }
}
