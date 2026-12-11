# Hostel Desk: Hostel Room Allotment System

A full-stack CRUD project. Add students and rooms, allot beds, vacate them, and see reports.

- **Backend:** Java 17, built-in `HttpServer`, plain JDBC with SQLite (no Spring, no Maven)
- **Database:** SQLite (`backend/hostel.db`, created automatically)
- **Frontend:** React 19 + Vite + React Router

## Run it (only a JDK 17+ is needed)

```
# Linux / macOS
./run.sh

# Windows
run.bat
```

Open **http://localhost:8080**. The React app is already built in `frontend/dist` and the Java server serves it.
On the Dashboard, click **Load sample data** to try it out.

## Run in development mode (hot reload for the frontend)

Terminal 1: `./run.sh` (backend on port 8080)
Terminal 2:
```
cd frontend
npm install
npm run dev
```
Open http://localhost:5173. Vite forwards `/api` calls to the backend.
After changing the frontend, run `npm run build` to refresh `frontend/dist`.

## Features

- Students: add, edit, delete, search by name or roll number, see current room
- Rooms: add, edit, delete, floor and bed capacity, live occupancy
- Allot a room: capacity check, one active room per student
- Vacate a room: frees the bed and keeps history
- Dashboard: filled and vacant beds, and a bed map by floor
- Reports: available rooms, room-wise students, unallotted students, per-student allotment history

## Database tables

| Table | Columns |
|---|---|
| `students` | id, name, roll_no (unique), branch, year, phone |
| `rooms` | id, room_no (unique), floor, capacity, occupied_count |
| `allotments` | id, student_id (FK), room_id (FK), allot_date, vacate_date, status (Active / Vacated) |

A partial unique index (`one_active_per_student`) makes sure a student can hold only one active room.

## Concepts shown

JDBC with `PreparedStatement`, JOINs and aggregates, foreign keys with `ON DELETE CASCADE`, transactions (`commit` / `rollback`) for allot and vacate, REST API design with proper status codes (201, 400, 404, 409), layered classes, React hooks, controlled forms and client plus server validation.

## API

| Method | Path | Purpose |
|---|---|---|
| GET, POST | `/api/students` | List (`?q=` search) or add |
| GET, PUT, DELETE | `/api/students/{id}` | Read, update, delete |
| GET, POST | `/api/rooms` | List (`?q=` search) or add |
| GET, PUT, DELETE | `/api/rooms/{id}` | Read, update, delete |
| GET | `/api/allotments` | Current (active) allotments |
| POST | `/api/allotments` | Allot: `{ "studentId": 1, "roomId": 2 }` |
| PUT | `/api/allotments/vacate/{studentId}` | Vacate the student's room |
| GET | `/api/allotments/history/{rollNo}` | One student's allotment history |
| GET | `/api/reports/summary` | Totals for the dashboard |
| GET | `/api/reports/available-rooms` | Rooms with free beds |
| GET | `/api/reports/room-students` | Every room with its students |
| GET | `/api/reports/unallotted-students` | Students without a room |
| POST | `/api/seed` | Load sample data into an empty database |

## Project structure

```
hostel-allotment/
  backend/
    lib/sqlite-jdbc.jar
    src/hostel/   Main, Server, Db, Json, Req, StudentApi, RoomApi,
                  AllotmentApi, ReportApi, SeedApi
  frontend/
    src/          App, api.js, hooks.js, components.jsx, toast.jsx, pages/
    dist/         production build served by the backend
  run.sh, run.bat
```

Change the port with the `PORT` environment variable, for example `PORT=9000 ./run.sh`.
