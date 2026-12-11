package hostel;

import java.sql.Connection;

/** POST /api/seed loads sample data into an empty database. */
final class SeedApi implements Resource {
    private static final String[][] STUDENTS = {
        {"Samiksha Verma", "21IT001", "Information Technology", "4", "9800000001"},
        {"Ananya Das", "21IT014", "Information Technology", "4", "9800000002"},
        {"Riya Sen", "21CS007", "Computer Science", "4", "9800000003"},
        {"Priya Mukherjee", "22CS021", "Computer Science", "3", "9800000004"},
        {"Sneha Roy", "22EC010", "Electronics", "3", "9800000005"},
        {"Tanvi Ghosh", "22ME004", "Mechanical", "3", "9800000006"},
        {"Pooja Banerjee", "23IT030", "Information Technology", "2", "9800000007"},
        {"Nisha Kumari", "23EE012", "Electrical", "2", "9800000008"},
        {"Aarohi Singh", "24CS045", "Computer Science", "1", "9800000009"},
        {"Meera Paul", "24CE003", "Civil", "1", "9800000010"}
    };
    private static final String[][] ROOMS = {
        {"A-101", "1", "3"}, {"A-102", "1", "2"}, {"A-201", "2", "3"}, {"A-202", "2", "4"}, {"A-301", "3", "2"}
    };

    @Override
    public Object handle(Req r) throws Exception {
        if (!r.method.equals("POST")) throw new ApiException(405, "Method not allowed");
        try (Connection c = Db.open()) {
            long existing = ((Number) Db.one(c, "SELECT (SELECT COUNT(*) FROM students) + (SELECT COUNT(*) FROM rooms) AS n").get("n")).longValue();
            if (existing > 0) throw ApiException.conflict("Sample data can only be loaded into an empty database");

            long[] sid = new long[STUDENTS.length];
            for (int i = 0; i < STUDENTS.length; i++) {
                String[] s = STUDENTS[i];
                sid[i] = Db.insert(c, "INSERT INTO students(name, roll_no, branch, year, phone) VALUES (?,?,?,?,?)",
                    s[0], s[1], s[2], Integer.parseInt(s[3]), s[4]);
            }
            long[] rid = new long[ROOMS.length];
            for (int i = 0; i < ROOMS.length; i++) {
                String[] x = ROOMS[i];
                rid[i] = Db.insert(c, "INSERT INTO rooms(room_no, floor, capacity) VALUES (?,?,?)",
                    x[0], Integer.parseInt(x[1]), Integer.parseInt(x[2]));
            }
            // A-101 full (3), A-102 one student, A-201 two students
            int[][] plan = {{0, 0}, {1, 0}, {2, 0}, {3, 1}, {4, 2}, {5, 2}};
            for (int[] p : plan) AllotmentApi.allot(c, sid[p[0]], rid[p[1]]);
            r.status = 201;
            return java.util.Map.of("message", "Loaded 10 students, 5 rooms and 6 allotments");
        }
    }
}
