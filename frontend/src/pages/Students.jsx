import { useState } from 'react';
import { api } from '../api.js';
import { useDebounced, useLoad } from '../hooks.js';
import { useToast } from '../toast.jsx';
import { ConfirmDialog, Empty, ErrorNote, Field, Loading, Modal, PageHeader } from '../components.jsx';

const BLANK = { name: '', rollNo: '', branch: '', year: '1', phone: '' };

function StudentForm({ student, onClose, onSaved }) {
  const toast = useToast();
  const [form, setForm] = useState(student ? { ...student, year: String(student.year), phone: student.phone ?? '' } : BLANK);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    if (!form.name.trim() || !form.rollNo.trim() || !form.branch.trim()) return setError('Name, roll number and branch are required');
    setSaving(true);
    setError('');
    const body = { name: form.name, rollNo: form.rollNo, branch: form.branch, year: Number(form.year), phone: form.phone };
    try {
      if (student) await api.put(`/students/${student.id}`, body);
      else await api.post('/students', body);
      toast.success(student ? 'Student updated' : 'Student added');
      onSaved();
    } catch (err) { setError(err.message); }
    finally { setSaving(false); }
  }

  return (
    <Modal title={student ? 'Edit student' : 'Add student'} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <Field label="Full name"><input value={form.name} onChange={set('name')} maxLength={80} /></Field>
        <div className="row">
          <Field label="Roll number"><input value={form.rollNo} onChange={set('rollNo')} maxLength={30} /></Field>
          <Field label="Year">
            <select value={form.year} onChange={set('year')}>
              {[1, 2, 3, 4].map((y) => <option key={y} value={y}>Year {y}</option>)}
            </select>
          </Field>
        </div>
        <Field label="Branch"><input value={form.branch} onChange={set('branch')} maxLength={40} /></Field>
        <Field label="Phone" hint="Optional"><input value={form.phone} onChange={set('phone')} inputMode="tel" maxLength={15} /></Field>
        {error && <div className="note error" role="alert">{error}</div>}
        <div className="actions">
          <button type="button" className="btn" onClick={onClose}>Cancel</button>
          <button className="btn primary" disabled={saving}>{saving ? 'Saving…' : student ? 'Save changes' : 'Add student'}</button>
        </div>
      </form>
    </Modal>
  );
}

export default function Students() {
  const toast = useToast();
  const [search, setSearch] = useState('');
  const q = useDebounced(search);
  const { data, error, loading, reload } = useLoad(() => api.get('/students' + (q ? `?q=${encodeURIComponent(q)}` : '')), [q]);
  const [editing, setEditing] = useState(null); // null | 'new' | student
  const [deleting, setDeleting] = useState(null);
  const [busy, setBusy] = useState(false);

  async function remove() {
    setBusy(true);
    try {
      await api.del(`/students/${deleting.id}`);
      toast.success(`${deleting.name} deleted`);
      setDeleting(null);
      reload();
    } catch (e) { toast.error(e.message); setDeleting(null); }
    finally { setBusy(false); }
  }

  return (
    <>
      <PageHeader title="Students" subtitle="Everyone who can be given a bed."
        action={<button className="btn primary" onClick={() => setEditing('new')}>Add student</button>} />
      <input className="search" type="search" placeholder="Search by name or roll number" aria-label="Search students"
        value={search} onChange={(e) => setSearch(e.target.value)} />

      {error ? <ErrorNote message={error} onRetry={reload} /> : !data && loading ? <Loading /> : data.length === 0 ? (
        <Empty title={q ? 'No students match your search' : 'No students yet'}>
          {q ? 'Try a different name or roll number.' : 'Add your first student to get started.'}
        </Empty>
      ) : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Roll no</th><th>Name</th><th>Branch</th><th>Year</th><th>Phone</th><th>Room</th><th><span className="sr">Actions</span></th></tr></thead>
            <tbody>
              {data.map((s) => (
                <tr key={s.id}>
                  <td>{s.rollNo}</td>
                  <td>{s.name}</td>
                  <td>{s.branch}</td>
                  <td>{s.year}</td>
                  <td>{s.phone || <span className="muted">None</span>}</td>
                  <td>{s.roomNo ? <strong>{s.roomNo}</strong> : <span className="muted">Not allotted</span>}</td>
                  <td className="row-actions">
                    <button className="btn small" onClick={() => setEditing(s)}>Edit</button>
                    <button className="btn small danger-text" onClick={() => setDeleting(s)}>Delete</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {editing && <StudentForm student={editing === 'new' ? null : editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload(); }} />}
      {deleting && <ConfirmDialog title="Delete student" confirmLabel="Delete student" busy={busy} onConfirm={remove} onCancel={() => setDeleting(null)}
        message={`Delete ${deleting.name} (${deleting.rollNo})? Their allotment history is deleted too.`} />}
    </>
  );
}
