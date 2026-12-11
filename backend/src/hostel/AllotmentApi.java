package hostel;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.*;

/** Allot and vacate rooms. Both run inside one JDBC transaction (commit / rollback). */
final class AllotmentApi implements Resource {
    private static final String ACTIVE = """
        SELECT a.id, s.id AS studentId, s.name, s.roll_no AS rollNo, s.branch,
               r.id AS roomId, r.room_no AS roomNo, r.floor, a.allot_date AS allotDate
        FROM allotments a
        JOIN students s ON s.id = a.student_id
        JOIN rooms r ON r.id = a.room_id
        WHERE a.status = 'Active'
        ORDER BY r.floor, r.room_no, s.name""";

    @Override
    public Object handle(Req r) throws Exception {
        try (Connection c = Db.open()) {
            boolean collection = r.path.isEmpty();
            switch (r.method) {
                case "GET":
                    if (collection) return Db.query(c, ACTIVE);
                    if (r.path.size() == 2 && r.path.get(0).equals("history")) return history(c, r.path.get(1));
                    break;
                case "POST":
                    if (!collection) break;
                    r.status = 201;
                    return allot(c, r.integer("studentId", "Student", 1, Long.MAX_VALUE), r.integer("roomId", "Room", 1, Long.MAX_VALUE));
                case "PUT":
                    if (r.path.size() == 2 && r.path.get(0).equals("vacate")) return vacate(c, r.idAt(1));
                    break;
                default: break;
            }
            throw new ApiException(405, "Method not allowed");
        }
    }

    static Map<String, Object> allot(Connection c, long studentId, long roomId) throws Exception {
        c.setAutoCommit(false);
        try {
            Map<String, Object> student = Db.one(c, "SELECT id, name FROM students WHERE id = ?", studentId);
            if (student == null) throw ApiException.notFound("Student not found");
            Map<String, Object> room = RoomApi.get(c, roomId);

            if (((Number) room.get("free")).longValue() <= 0)
                throw ApiException.conflict("Room " + room.get("roomNo") + " is full");
            Map<String, Object> current = Db.one(c, """
                SELECT r.room_no AS roomNo FROM allotments a JOIN rooms r ON r.id = a.room_id
                WHERE a.student_id = ? AND a.status = 'Active'""", studentId);
            if (current != null)
                throw ApiException.conflict(student.get("name") + " already has room " + current.get("roomNo"));

            long id = Db.insert(c, "INSERT INTO allotments(student_id, room_id, allot_date, status) VALUES (?,?,?, 'Active')",
                studentId, roomId, LocalDate.now().toString());
            Db.update(c, "UPDATE rooms SET occupied_count = occupied_count + 1 WHERE id = ?", roomId);
            c.commit();
            return Map.of("id", id, "studentId", studentId, "roomId", roomId,
                "message", student.get("name") + " is now in room " + room.get("roomNo"));
        } catch (Exception e) {
            c.rollback();
            if (e instanceof java.sql.SQLException se) throw Db.translate(se);
            throw e;
        } finally {
            c.setAutoCommit(true);
        }
    }

    static Map<String, Object> vacate(Connection c, long studentId) throws Exception {
        c.setAutoCommit(false);
        try {
            Map<String, Object> a = Db.one(c, """
                SELECT a.id, a.room_id AS roomId, s.name, r.room_no AS roomNo
                FROM allotments a JOIN students s ON s.id = a.student_id JOIN rooms r ON r.id = a.room_id
                WHERE a.student_id = ? AND a.status = 'Active'""", studentId);
            if (a == null) throw ApiException.conflict("This student does not have an active room");

            Db.update(c, "UPDATE allotments SET status = 'Vacated', vacate_date = ? WHERE id = ?",
                LocalDate.now().toString(), a.get("id"));
            Db.update(c, "UPDATE rooms SET occupied_count = occupied_count - 1 WHERE id = ?", a.get("roomId"));
            c.commit();
            return Map.of("message", a.get("name") + " has vacated room " + a.get("roomNo"));
        } catch (Exception e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(true);
        }
    }

    private Object history(Connection c, String rollNo) throws Exception {
        Map<String, Object> s = Db.one(c, "SELECT id, name, roll_no AS rollNo, branch, year FROM students WHERE roll_no = ?",
            rollNo.trim().toUpperCase());
        if (s == null) throw ApiException.notFound("No student found with roll number " + rollNo.trim());
        List<Map<String, Object>> rows = Db.query(c, """
            SELECT a.id, r.room_no AS roomNo, r.floor, a.allot_date AS allotDate, a.vacate_date AS vacateDate, a.status
            FROM allotments a JOIN rooms r ON r.id = a.room_id
            WHERE a.student_id = ? ORDER BY a.id DESC""", s.get("id"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("student", s);
        out.put("history", rows);
        return out;
    }
}
