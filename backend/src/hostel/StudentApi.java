package hostel;

import java.sql.Connection;
import java.util.*;

/** CRUD for /api/students. */
final class StudentApi implements Resource {
    private static final String SELECT = """
        SELECT s.id, s.name, s.roll_no AS rollNo, s.branch, s.year, s.phone, r.room_no AS roomNo
        FROM students s
        LEFT JOIN allotments a ON a.student_id = s.id AND a.status = 'Active'
        LEFT JOIN rooms r ON r.id = a.room_id""";

    @Override
    public Object handle(Req r) throws Exception {
        try (Connection c = Db.open()) {
            boolean collection = r.path.isEmpty();
            switch (r.method) {
                case "GET": return collection ? list(c, r.query.get("q")) : get(c, r.idAt(0));
                case "POST": if (!collection) break; r.status = 201; return create(c, r);
                case "PUT": if (collection) break; return update(c, r.idAt(0), r);
                case "DELETE": if (collection) break; return delete(c, r.idAt(0));
                default: break;
            }
            throw new ApiException(405, "Method not allowed");
        }
    }

    private Object list(Connection c, String q) throws Exception {
        if (q == null || q.isBlank()) return Db.query(c, SELECT + " ORDER BY s.roll_no");
        String like = "%" + q.trim() + "%";
        return Db.query(c, SELECT + " WHERE s.name LIKE ? OR s.roll_no LIKE ? ORDER BY s.roll_no", like, like);
    }

    private Map<String, Object> get(Connection c, long id) throws Exception {
        Map<String, Object> s = Db.one(c, SELECT + " WHERE s.id = ?", id);
        if (s == null) throw ApiException.notFound("Student not found");
        return s;
    }

    private static Object[] fields(Req r) {
        String phone = r.text("phone", "Phone", false, 15);
        if (phone != null && !phone.matches("[0-9+\\- ]{7,15}")) throw ApiException.badRequest("Phone must contain 7 to 15 digits");
        return new Object[] {
            r.text("name", "Name", true, 80),
            r.text("rollNo", "Roll number", true, 30).toUpperCase(),
            r.text("branch", "Branch", true, 40),
            r.integer("year", "Year", 1, 4),
            phone
        };
    }

    private Object create(Connection c, Req r) throws Exception {
        try {
            long id = Db.insert(c, "INSERT INTO students(name, roll_no, branch, year, phone) VALUES (?,?,?,?,?)", fields(r));
            return get(c, id);
        } catch (java.sql.SQLException e) { throw Db.translate(e); }
    }

    private Object update(Connection c, long id, Req r) throws Exception {
        get(c, id);
        Object[] f = fields(r);
        try {
            Db.update(c, "UPDATE students SET name=?, roll_no=?, branch=?, year=?, phone=? WHERE id=?",
                f[0], f[1], f[2], f[3], f[4], id);
        } catch (java.sql.SQLException e) { throw Db.translate(e); }
        return get(c, id);
    }

    private Object delete(Connection c, long id) throws Exception {
        Map<String, Object> s = get(c, id);
        if (s.get("roomNo") != null)
            throw ApiException.conflict(s.get("name") + " is in room " + s.get("roomNo") + ". Vacate the room before deleting the student");
        Db.update(c, "DELETE FROM students WHERE id = ?", id);
        return Map.of("deleted", true);
    }
}
