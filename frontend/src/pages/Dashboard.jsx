import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { useLoad } from '../hooks.js';
import { useToast } from '../toast.jsx';
import { Beds, Empty, ErrorNote, Loading, PageHeader } from '../components.jsx';

export default function Dashboard() {
  const toast = useToast();
  const summary = useLoad(() => api.get('/reports/summary'));
  const rooms = useLoad(() => api.get('/rooms'));
  const [seeding, setSeeding] = useState(false);

  const reload = () => { summary.reload(); rooms.reload(); };

  async function loadSample() {
    setSeeding(true);
    try {
      const r = await api.post('/seed');
      toast.success(r.message);
      reload();
    } catch (e) { toast.error(e.message); }
    finally { setSeeding(false); }
  }

  if (summary.error || rooms.error) return <ErrorNote message={summary.error || rooms.error} onRetry={reload} />;
  if (!summary.data || !rooms.data) return <Loading />;

  const s = summary.data;
  if (s.totalStudents === 0 && s.totalRooms === 0) {
    return (
      <>
        <PageHeader title="Dashboard" />
        <Empty title="Nothing here yet">
          Add rooms and students to start allotting beds, or load a small set of sample data to look around.
        </Empty>
        <div className="actions left">
          <button className="btn primary" onClick={loadSample} disabled={seeding}>{seeding ? 'Loading…' : 'Load sample data'}</button>
          <Link className="btn" to="/rooms">Add rooms</Link>
          <Link className="btn" to="/students">Add students</Link>
        </div>
      </>
    );
  }

  const pct = s.totalBeds ? Math.round((s.occupiedBeds / s.totalBeds) * 100) : 0;
  const floors = [...new Set(rooms.data.map((r) => r.floor))].sort((a, b) => a - b);

  return (
    <>
      <PageHeader title="Dashboard" subtitle="Where every bed stands right now." />

      <section className="occupancy">
        <p className="occupancy-line">
          <strong>{s.occupiedBeds}</strong> of <strong>{s.totalBeds}</strong> beds are filled
        </p>
        <div className="bar" role="progressbar" aria-valuenow={pct} aria-valuemin={0} aria-valuemax={100} aria-label="Beds filled">
          <div className="bar-fill" style={{ width: pct + '%' }} />
        </div>
        <dl className="facts">
          <div><dt>Vacant beds</dt><dd>{s.vacantBeds}</dd></div>
          <div><dt>Students without a room</dt><dd>{s.unallottedStudents}</dd></div>
          <div><dt>Rooms</dt><dd>{s.totalRooms}</dd></div>
          <div><dt>Students</dt><dd>{s.totalStudents}</dd></div>
        </dl>
      </section>

      <section>
        <h2>Bed map</h2>
        <p className="muted">Each dot is a bed. Select a room with a free bed to allot it.</p>
        {floors.map((f) => (
          <div className="floor" key={f}>
            <h3>{f === 0 ? 'Ground floor' : `Floor ${f}`}</h3>
            <div className="tiles">
              {rooms.data.filter((r) => r.floor === f).map((r) => {
                const body = (
                  <>
                    <span className="tile-room">{r.roomNo}</span>
                    <Beds capacity={r.capacity} occupied={r.occupied} />
                    <span className="tile-status">{r.free === 0 ? 'Full' : r.free === 1 ? '1 bed free' : `${r.free} beds free`}</span>
                  </>
                );
                return r.free > 0 ? (
                  <Link key={r.id} to={`/allotments?room=${r.id}`} className="tile open">{body}</Link>
                ) : (
                  <div key={r.id} className="tile full">{body}</div>
                );
              })}
            </div>
          </div>
        ))}
      </section>
    </>
  );
}
