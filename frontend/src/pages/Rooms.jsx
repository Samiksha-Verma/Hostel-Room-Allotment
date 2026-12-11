import { useState } from 'react';
import { api } from '../api.js';
import { useDebounced, useLoad } from '../hooks.js';
import { useToast } from '../toast.jsx';
import { Beds, ConfirmDialog, Empty, ErrorNote, Field, Loading, Modal, PageHeader } from '../components.jsx';

const BLANK = { roomNo: '', floor: '1', capacity: '3' };

function RoomForm({ room, onClose, onSaved }) {
  const toast = useToast();
  const [form, setForm] = useState(room ? { roomNo: room.roomNo, floor: String(room.floor), capacity: String(room.capacity) } : BLANK);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    const floor = Number(form.floor), capacity = Number(form.capacity);
    if (!form.roomNo.trim()) return setError('Room number is required');
    if (!Number.isInteger(floor) || floor < 0) return setError('Floor must be 0 or higher');
    if (!Number.isInteger(capacity) || capacity < 1 || capacity > 10) return setError('Capacity must be between 1 and 10 beds');
    setSaving(true);
    setError('');
    const body = { roomNo: form.roomNo, floor, capacity };
    try {
      if (room) await api.put(`/rooms/${room.id}`, body);
      else await api.post('/rooms', body);
      toast.success(room ? 'Room updated' : 'Room added');
      onSaved();
    } catch (err) { setError(err.message); }
    finally { setSaving(false); }
  }

  return (
    <Modal title={room ? 'Edit room' : 'Add room'} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <Field label="Room number"><input value={form.roomNo} onChange={set('roomNo')} maxLength={20} /></Field>
        <div className="row">
          <Field label="Floor" hint="0 is the ground floor"><input type="number" min="0" value={form.floor} onChange={set('floor')} /></Field>
          <Field label="Beds"><input type="number" min="1" max="10" value={form.capacity} onChange={set('capacity')} /></Field>
        </div>
        {error && <div className="note error" role="alert">{error}</div>}
        <div className="actions">
          <button type="button" className="btn" onClick={onClose}>Cancel</button>
          <button className="btn primary" disabled={saving}>{saving ? 'Saving…' : room ? 'Save changes' : 'Add room'}</button>
        </div>
      </form>
    </Modal>
  );
}

export default function Rooms() {
  const toast = useToast();
  const [search, setSearch] = useState('');
  const q = useDebounced(search);
  const { data, error, loading, reload } = useLoad(() => api.get('/rooms' + (q ? `?q=${encodeURIComponent(q)}` : '')), [q]);
  const [editing, setEditing] = useState(null);
  const [deleting, setDeleting] = useState(null);
  const [busy, setBusy] = useState(false);

  async function remove() {
    setBusy(true);
    try {
      await api.del(`/rooms/${deleting.id}`);
      toast.success(`Room ${deleting.roomNo} deleted`);
      setDeleting(null);
      reload();
    } catch (e) { toast.error(e.message); setDeleting(null); }
    finally { setBusy(false); }
  }

  return (
    <>
      <PageHeader title="Rooms" subtitle="Rooms, floors and how many beds each one has."
        action={<button className="btn primary" onClick={() => setEditing('new')}>Add room</button>} />
      <input className="search" type="search" placeholder="Search by room number" aria-label="Search rooms"
        value={search} onChange={(e) => setSearch(e.target.value)} />

      {error ? <ErrorNote message={error} onRetry={reload} /> : !data && loading ? <Loading /> : data.length === 0 ? (
        <Empty title={q ? 'No rooms match your search' : 'No rooms yet'}>
          {q ? 'Try a different room number.' : 'Add a room to start allotting beds.'}
        </Empty>
      ) : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Room</th><th>Floor</th><th>Beds</th><th>Status</th><th><span className="sr">Actions</span></th></tr></thead>
            <tbody>
              {data.map((r) => (
                <tr key={r.id}>
                  <td><strong>{r.roomNo}</strong></td>
                  <td>{r.floor === 0 ? 'Ground' : r.floor}</td>
                  <td><Beds capacity={r.capacity} occupied={r.occupied} /> <span className="muted">{r.occupied} of {r.capacity}</span></td>
                  <td><span className={r.free === 0 ? 'chip full' : 'chip open'}>{r.free === 0 ? 'Full' : `${r.free} free`}</span></td>
                  <td className="row-actions">
                    <button className="btn small" onClick={() => setEditing(r)}>Edit</button>
                    <button className="btn small danger-text" onClick={() => setDeleting(r)}>Delete</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {editing && <RoomForm room={editing === 'new' ? null : editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload(); }} />}
      {deleting && <ConfirmDialog title="Delete room" confirmLabel="Delete room" busy={busy} onConfirm={remove} onCancel={() => setDeleting(null)}
        message={`Delete room ${deleting.roomNo}? This cannot be undone.`} />}
    </>
  );
}
