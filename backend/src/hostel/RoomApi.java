package hostel;

import java.sql.Connection;
import java.util.*;

/** CRUD for /api/rooms. */
final class RoomApi implements Resource {
    static final String SELECT = """
        SELECT id, room_no AS roomNo, floor, capacity, occupied_count AS occupied,
               capacity - occupied_count AS free
        FROM rooms""";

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
        if (q == null || q.isBlank()) return Db.query(c, SELECT + " ORDER BY floor, room_no");
        return Db.query(c, SELECT + " WHERE room_no LIKE ? ORDER BY floor, room_no", "%" + q.trim() + "%");
    }

    static Map<String, Object> get(Connection c, long id) throws Exception {
        Map<String, Object> room = Db.one(c, SELECT + " WHERE id = ?", id);
        if (room == null) throw ApiException.notFound("Room not found");
        return room;
    }

    private Object create(Connection c, Req r) throws Exception {
        try {
            long id = Db.insert(c, "INSERT INTO rooms(room_no, floor, capacity) VALUES (?,?,?)",
                r.text("roomNo", "Room number", true, 20).toUpperCase(),
                r.integer("floor", "Floor", 0, 50),
                r.integer("capacity", "Capacity", 1, 10));
            return get(c, id);
        } catch (java.sql.SQLException e) { throw Db.translate(e); }
    }

    private Object update(Connection c, long id, Req r) throws Exception {
        Map<String, Object> room = get(c, id);
        long capacity = r.integer("capacity", "Capacity", 1, 10);
        long occupied = ((Number) room.get("occupied")).longValue();
        if (capacity < occupied)
            throw ApiException.conflict("Room " + room.get("roomNo") + " has " + occupied + " students. Capacity cannot be less than that");
        try {
            Db.update(c, "UPDATE rooms SET room_no=?, floor=?, capacity=? WHERE id=?",
                r.text("roomNo", "Room number", true, 20).toUpperCase(),
                r.integer("floor", "Floor", 0, 50), capacity, id);
        } catch (java.sql.SQLException e) { throw Db.translate(e); }
        return get(c, id);
    }

    private Object delete(Connection c, long id) throws Exception {
        Map<String, Object> room = get(c, id);
        if (((Number) room.get("occupied")).longValue() > 0)
            throw ApiException.conflict("Room " + room.get("roomNo") + " still has students. Vacate them before deleting the room");
        Db.update(c, "DELETE FROM rooms WHERE id = ?", id);
        return Map.of("deleted", true);
    }
}
