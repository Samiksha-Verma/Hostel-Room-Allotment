package hostel;

import java.sql.Connection;
import java.util.*;

/** Read-only reports built with SQL JOINs and aggregates. */
final class ReportApi implements Resource {
    @Override
    public Object handle(Req r) throws Exception {
        if (!r.method.equals("GET") || r.path.size() != 1) throw ApiException.notFound("Unknown report");
        try (Connection c = Db.open()) {
            switch (r.path.get(0)) {
                case "summary": return summary(c);
                case "available-rooms":
                    return Db.query(c, RoomApi.SELECT + " WHERE occupied_count < capacity ORDER BY floor, room_no");
                case "unallotted-students":
                    return Db.query(c, """
                        SELECT s.id, s.name, s.roll_no AS rollNo, s.branch, s.year, s.phone
                        FROM students s
                        WHERE NOT EXISTS (SELECT 1 FROM allotments a WHERE a.student_id = s.id AND a.status = 'Active')
                        ORDER BY s.roll_no""");
                case "room-students": return roomStudents(c);
                default: throw ApiException.notFound("Unknown report");
            }
        }
    }

    private Object summary(Connection c) throws Exception {
        Map<String, Object> s = Db.one(c, """
            SELECT (SELECT COUNT(*) FROM students) AS totalStudents,
                   (SELECT COUNT(*) FROM rooms) AS totalRooms,
                   (SELECT COALESCE(SUM(capacity), 0) FROM rooms) AS totalBeds,
                   (SELECT COALESCE(SUM(occupied_count), 0) FROM rooms) AS occupiedBeds""");
        long total = ((Number) s.get("totalBeds")).longValue();
        long used = ((Number) s.get("occupiedBeds")).longValue();
        long students = ((Number) s.get("totalStudents")).longValue();
        s.put("vacantBeds", total - used);
        s.put("unallottedStudents", students - used);
        return s;
    }

    /** Every room with the students currently living in it. */
    private Object roomStudents(Connection c) throws Exception {
        List<Map<String, Object>> rooms = Db.query(c, RoomApi.SELECT + " ORDER BY floor, room_no");
        List<Map<String, Object>> rows = Db.query(c, """
            SELECT a.room_id AS roomId, s.id, s.name, s.roll_no AS rollNo, s.branch
            FROM allotments a JOIN students s ON s.id = a.student_id
            WHERE a.status = 'Active' ORDER BY s.name""");
        Map<Object, List<Map<String, Object>>> byRoom = new HashMap<>();
        for (Map<String, Object> row : rows)
            byRoom.computeIfAbsent(row.get("roomId"), k -> new ArrayList<>()).add(row);
        for (Map<String, Object> room : rooms)
            room.put("students", byRoom.getOrDefault(room.get("id"), List.of()));
        return rooms;
    }
}
