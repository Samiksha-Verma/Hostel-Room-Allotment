import { useState } from 'react';
import { api } from '../api.js';
import { useLoad } from '../hooks.js';
import { Beds, Empty, ErrorNote, Field, Loading, PageHeader, fmtDate } from '../components.jsx';

const TABS = ['Available rooms', 'Room-wise students', 'Unallotted students', 'Student history'];

function Available() {
  const { data, error, reload } = useLoad(() => api.get('/reports/available-rooms'));
  if (error) return <ErrorNote message={error} onRetry={reload} />;
  if (!data) return <Loading />;
  if (!data.length) return <Empty title="No free beds">Every room is full.</Empty>;
  return (
    <div className="table-wrap"><table>
      <thead><tr><th>Room</th><th>Floor</th><th>Beds</th><th>Free</th></tr></thead>
      <tbody>{data.map((r) => (
        <tr key={r.id}><td><strong>{r.roomNo}</strong></td><td>{r.floor === 0 ? 'Ground' : r.floor}</td>
          <td><Beds capacity={r.capacity} occupied={r.occupied} /></td><td>{r.free}</td></tr>
      ))}</tbody>
    </table></div>
  );
}

function RoomWise() {
  const { data, error, reload } = useLoad(() => api.get('/reports/room-students'));
  if (error) return <ErrorNote message={error} onRetry={reload} />;
  if (!data) return <Loading />;
  if (!data.length) return <Empty title="No rooms yet">Add rooms to see who lives where.</Empty>;
  return (
    <div className="room-list">
      {data.map((r) => (
        <section key={r.id} className="room-block">
          <h3>{r.roomNo} <Beds capacity={r.capacity} occupied={r.occupied} /></h3>
          {r.students.length === 0 ? <p className="muted">Empty room</p> : (
            <ul>{r.students.map((s) => <li key={s.id}>{s.name} <span className="muted">{s.rollNo}, {s.branch}</span></li>)}</ul>
          )}
        </section>
      ))}
    </div>
  );
}

function Unallotted() {
  const { data, error, reload } = useLoad(() => api.get('/reports/unallotted-students'));
  if (error) return <ErrorNote message={error} onRetry={reload} />;
  if (!data) return <Loading />;
  if (!data.length) return <Empty title="Everyone has a room">No student is waiting for a bed.</Empty>;
  return (
    <div className="table-wrap"><table>
      <thead><tr><th>Roll no</th><th>Name</th><th>Branch</th><th>Year</th><th>Phone</th></tr></thead>
      <tbody>{data.map((s) => (
        <tr key={s.id}><td>{s.rollNo}</td><td>{s.name}</td><td>{s.branch}</td><td>{s.year}</td><td>{s.phone || <span className="muted">None</span>}</td></tr>
      ))}</tbody>
    </table></div>
  );
}

function History() {
  const [roll, setRoll] = useState('');
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function search(e) {
    e.preventDefault();
    if (!roll.trim()) return setError('Enter a roll number');
    setBusy(true); setError(''); setResult(null);
    try { setResult(await api.get(`/allotments/history/${encodeURIComponent(roll.trim())}`)); }
    catch (err) { setError(err.message); }
    finally { setBusy(false); }
  }

  return (
    <>
      <form className="inline-form" onSubmit={search}>
        <Field label="Roll number"><input value={roll} onChange={(e) => setRoll(e.target.value)} /></Field>
        <button className="btn primary" disabled={busy}>{busy ? 'Searching…' : 'Show history'}</button>
      </form>
      {error && <div className="note error" role="alert">{error}</div>}
      {result && (
        <>
          <p><strong>{result.student.name}</strong> <span className="muted">{result.student.rollNo}, {result.student.branch}</span></p>
          {result.history.length === 0 ? <Empty title="No allotments yet">This student has never had a room.</Empty> : (
            <div className="table-wrap"><table>
              <thead><tr><th>Room</th><th>From</th><th>Until</th><th>Status</th></tr></thead>
              <tbody>{result.history.map((h) => (
                <tr key={h.id}><td><strong>{h.roomNo}</strong></td><td>{fmtDate(h.allotDate)}</td>
                  <td>{h.vacateDate ? fmtDate(h.vacateDate) : <span className="muted">Present</span>}</td>
                  <td><span className={h.status === 'Active' ? 'chip open' : 'chip'}>{h.status}</span></td></tr>
              ))}</tbody>
            </table></div>
          )}
        </>
      )}
    </>
  );
}

export default function Reports() {
  const [tab, setTab] = useState(TABS[0]);
  return (
    <>
      <PageHeader title="Reports" subtitle="Quick answers from the allotment records." />
      <div className="tabs" role="tablist">
        {TABS.map((t) => (
          <button key={t} role="tab" aria-selected={tab === t} className={tab === t ? 'tab active' : 'tab'} onClick={() => setTab(t)}>{t}</button>
        ))}
      </div>
      {tab === TABS[0] && <Available />}
      {tab === TABS[1] && <RoomWise />}
      {tab === TABS[2] && <Unallotted />}
      {tab === TABS[3] && <History />}
    </>
  );
}
