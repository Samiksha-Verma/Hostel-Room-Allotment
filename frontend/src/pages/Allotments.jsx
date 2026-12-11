import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api } from '../api.js';
import { useLoad } from '../hooks.js';
import { useToast } from '../toast.jsx';
import { ConfirmDialog, Empty, ErrorNote, Field, Loading, PageHeader, fmtDate } from '../components.jsx';

export default function Allotments() {
  const toast = useToast();
  const [params] = useSearchParams();
  const students = useLoad(() => api.get('/reports/unallotted-students'));
  const rooms = useLoad(() => api.get('/reports/available-rooms'));
  const active = useLoad(() => api.get('/allotments'));

  const [studentId, setStudentId] = useState('');
  const [roomId, setRoomId] = useState(params.get('room') || '');
  const [saving, setSaving] = useState(false);
  const [vacating, setVacating] = useState(null);

  const reload = () => { students.reload(); rooms.reload(); active.reload(); };

  async function allot(e) {
    e.preventDefault();
    if (!studentId || !roomId) return toast.error('Choose a student and a room first');
    setSaving(true);
    try {
      const r = await api.post('/allotments', { studentId: Number(studentId), roomId: Number(roomId) });
      toast.success(r.message);
      setStudentId('');
      setRoomId('');
      reload();
    } catch (err) { toast.error(err.message); reload(); }
    finally { setSaving(false); }
  }

  async function vacate() {
    setSaving(true);
    try {
      const r = await api.put(`/allotments/vacate/${vacating.studentId}`);
      toast.success(r.message);
      setVacating(null);
      reload();
    } catch (err) { toast.error(err.message); setVacating(null); }
    finally { setSaving(false); }
  }

  const error = students.error || rooms.error || active.error;
  if (error) return <ErrorNote message={error} onRetry={reload} />;
  if (!students.data || !rooms.data || !active.data) return <Loading />;

  return (
    <>
      <PageHeader title="Allotments" subtitle="Give a student a bed, or free one up." />
      <div className="split">
        <form className="panel" onSubmit={allot}>
          <h2>Allot a room</h2>
          <Field label="Student">
            <select value={studentId} onChange={(e) => setStudentId(e.target.value)}>
              <option value="">Choose a student</option>
              {students.data.map((s) => <option key={s.id} value={s.id}>{s.name} ({s.rollNo})</option>)}
            </select>
          </Field>
          <Field label="Room">
            <select value={roomId} onChange={(e) => setRoomId(e.target.value)}>
              <option value="">Choose a room</option>
              {rooms.data.map((r) => <option key={r.id} value={r.id}>{r.roomNo} ({r.free} {r.free === 1 ? 'bed' : 'beds'} free)</option>)}
            </select>
          </Field>
          {students.data.length === 0 && <p className="muted">Every student already has a room.</p>}
          {rooms.data.length === 0 && <p className="muted">No room has a free bed. Add a room or vacate one.</p>}
          <button className="btn primary" disabled={saving || !students.data.length || !rooms.data.length}>{saving ? 'Allotting…' : 'Allot room'}</button>
        </form>

        <section>
          <h2>Current allotments</h2>
          {active.data.length === 0 ? (
            <Empty title="No one has a room yet">Allotted students show up here.</Empty>
          ) : (
            <div className="table-wrap">
              <table>
                <thead><tr><th>Room</th><th>Student</th><th>Roll no</th><th>Since</th><th><span className="sr">Actions</span></th></tr></thead>
                <tbody>
                  {active.data.map((a) => (
                    <tr key={a.id}>
                      <td><strong>{a.roomNo}</strong></td>
                      <td>{a.name}</td>
                      <td>{a.rollNo}</td>
                      <td>{fmtDate(a.allotDate)}</td>
                      <td className="row-actions"><button className="btn small danger-text" onClick={() => setVacating(a)}>Vacate</button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>

      {vacating && <ConfirmDialog title="Vacate room" confirmLabel="Vacate room" busy={saving} onConfirm={vacate} onCancel={() => setVacating(null)}
        message={`Remove ${vacating.name} from room ${vacating.roomNo}? The bed becomes free again.`} />}
    </>
  );
}
