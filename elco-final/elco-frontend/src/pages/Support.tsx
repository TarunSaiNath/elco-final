import React, { useCallback, useEffect, useState } from 'react';
import { supportApi } from '../api/supportApi';
import { SupportCase, Priority, CaseStatus } from '../types';
import { useAuth } from '../context/AuthContext';

const priorityBadge: Record<Priority, string> = {
  LOW: 'badge-secondary',
  MEDIUM: 'badge-info',
  HIGH: 'badge-warning',
  CRITICAL: 'badge-danger',
};

const statusBadge: Record<CaseStatus, string> = {
  OPEN: 'badge-danger',
  IN_PROGRESS: 'badge-warning',
  RESOLVED: 'badge-success',
  CLOSED: 'badge-secondary',
};

const Support: React.FC = () => {
  const { user } = useAuth();
  const [cases, setCases] = useState<SupportCase[]>([]);
  const [selected, setSelected] = useState<SupportCase | null>(null);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({ title: '', description: '', priority: 'MEDIUM' as Priority, category: '' });
  const [message, setMessage] = useState<{ type: string; text: string } | null>(null);
  const isAdmin = user?.roles.includes('ROLE_ADMIN') ?? false;
  const isManager = user?.roles.includes('ROLE_MANAGER') ?? false;

  const loadCases = useCallback(() => {
    setLoading(true);
    const request = isAdmin || isManager
      ? supportApi.getAll()
      : supportApi.getMyCases();

    request
      .then(res => { if (res.success) setCases(res.data.content); })
      .finally(() => setLoading(false));
  }, [isAdmin, isManager]);

  useEffect(() => { loadCases(); }, [loadCases]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const res = await supportApi.createCase(form);
      if (res.success) {
        setCases(prev => [res.data, ...prev]);
        setShowForm(false);
        setForm({ title: '', description: '', priority: 'MEDIUM', category: '' });
        setMessage({ type: 'success', text: `Case ${res.data.caseNumber} created successfully!` });
      }
    } catch (err: any) {
      setMessage({ type: 'danger', text: err.response?.data?.error || 'Failed to create case' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleComment = async () => {
    if (!selected || !comment.trim()) return;
    setSubmitting(true);
    try {
      const res = await supportApi.addComment(selected.id, comment.trim());
      if (res.success) {
        setSelected(res.data);
        setComment('');
        setCases(prev => prev.map(c => c.id === res.data.id ? res.data : c));
      }
    } catch { } finally {
      setSubmitting(false);
    }
  };

  const formatDate = (d: string) => new Date(d).toLocaleDateString('en-US', {
    month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit'
  });

  if (loading) return <div className="loading-container"><div className="spinner"></div></div>;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Support Cases</h1>
          <p className="page-subtitle">{cases.length} case{cases.length !== 1 ? 's' : ''}</p>
        </div>
        <button className="btn btn-primary" onClick={() => { setShowForm(!showForm); setSelected(null); }}>
          {showForm ? '✕ Cancel' : '+ New Case'}
        </button>
      </div>

      {message && (
        <div className={`alert alert-${message.type}`}>
          {message.text}
          <button style={{ float: 'right', background: 'none', border: 'none', cursor: 'pointer', fontSize: 16 }}
                  onClick={() => setMessage(null)}>✕</button>
        </div>
      )}

      {showForm && (
        <div className="card" style={{ marginBottom: 24 }}>
          <h3 style={{ marginBottom: 16, fontSize: 15 }}>Create New Support Case</h3>
          <form onSubmit={handleCreate}>
            <div className="form-group">
              <label className="form-label">Title *</label>
              <input className="form-control" placeholder="Brief description of the issue"
                     value={form.title} onChange={e => setForm(f => ({ ...f, title: e.target.value }))} required />
            </div>
            <div className="form-group">
              <label className="form-label">Description *</label>
              <textarea className="form-control" rows={4} placeholder="Provide detailed information..."
                        value={form.description} onChange={e => setForm(f => ({ ...f, description: e.target.value }))} required />
            </div>
            <div className="form-row">
              <div className="form-group">
                <label className="form-label">Priority</label>
                <select className="form-control" value={form.priority}
                        onChange={e => setForm(f => ({ ...f, priority: e.target.value as Priority }))}>
                  {['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map(p => (
                    <option key={p} value={p}>{p}</option>
                  ))}
                </select>
              </div>
              <div className="form-group">
                <label className="form-label">Category</label>
                <input className="form-control" placeholder="e.g. Technical Issue, Enrollment, Billing"
                       value={form.category} onChange={e => setForm(f => ({ ...f, category: e.target.value }))} />
              </div>
            </div>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Creating...' : 'Create Case'}
            </button>
          </form>
        </div>
      )}

      <div style={{ display: 'grid', gridTemplateColumns: selected ? '1fr 1.5fr' : '1fr', gap: 20 }}>
        {/* Cases List */}
        <div>
          {cases.length === 0 ? (
            <div className="empty-state">
              <div className="empty-icon">🎫</div>
              <div className="empty-title">No support cases</div>
              <div className="empty-desc">Click "New Case" to get help</div>
            </div>
          ) : (
            cases.map(sc => (
              <div key={sc.id}
                   className="card"
                   style={{
                     marginBottom: 12, cursor: 'pointer',
                     borderColor: selected?.id === sc.id ? 'var(--primary)' : 'var(--gray-200)',
                     borderWidth: selected?.id === sc.id ? 2 : 1
                   }}
                   onClick={() => setSelected(selected?.id === sc.id ? null : sc)}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                  <div style={{ flex: 1 }}>
                    <div style={{ fontWeight: 600, fontSize: 14 }}>{sc.title}</div>
                    <div style={{ fontSize: 11, color: 'var(--gray-400)', marginTop: 2 }}>
                      {sc.caseNumber} • {formatDate(sc.createdAt)}
                    </div>
                    {(isAdmin || isManager) && (
                      <div style={{ fontSize: 11, color: 'var(--gray-500)', marginTop: 4 }}>
                        Raised by: {sc.userName}
                      </div>
                    )}
                  </div>
                  <div style={{ display: 'flex', gap: 6, flexShrink: 0, marginLeft: 8 }}>
                    <span className={`badge ${priorityBadge[sc.priority]}`}>{sc.priority}</span>
                    <span className={`badge ${statusBadge[sc.status]}`}>{sc.status}</span>
                  </div>
                </div>
                {sc.category && (
                  <div style={{ fontSize: 11, color: 'var(--gray-500)', marginTop: 8 }}>
                    📁 {sc.category}
                  </div>
                )}
                {sc.comments.length > 0 && (
                  <div style={{ fontSize: 11, color: 'var(--gray-400)', marginTop: 6 }}>
                    💬 {sc.comments.length} comment{sc.comments.length !== 1 ? 's' : ''}
                  </div>
                )}
              </div>
            ))
          )}
        </div>

        {/* Case Detail */}
        {selected && (
          <div className="card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 16 }}>
              <div>
                <h3 style={{ fontSize: 16 }}>{selected.title}</h3>
                <div style={{ fontSize: 11, color: 'var(--gray-400)', marginTop: 4 }}>{selected.caseNumber}</div>
              </div>
              <button className="btn btn-secondary btn-sm" onClick={() => setSelected(null)}>✕ Close</button>
            </div>

            <div style={{ display: 'flex', gap: 8, marginBottom: 16 }}>
              <span className={`badge ${statusBadge[selected.status]}`}>{selected.status}</span>
              <span className={`badge ${priorityBadge[selected.priority]}`}>{selected.priority}</span>
              {selected.category && <span className="badge badge-secondary">{selected.category}</span>}
            </div>

            <div className="alert alert-info" style={{ fontSize: 13 }}>
              {selected.description}
            </div>

            {selected.assignedToName && (
              <div style={{ fontSize: 12, color: 'var(--gray-500)', marginBottom: 16 }}>
                👤 Assigned to: <strong>{selected.assignedToName}</strong>
              </div>
            )}

            {/* Comments */}
            <div style={{ marginBottom: 16 }}>
              <h4 style={{ fontSize: 13, marginBottom: 10 }}>Comments ({selected.comments.length})</h4>
              {selected.comments.length === 0 ? (
                <div style={{ fontSize: 12, color: 'var(--gray-400)', padding: '8px 0' }}>
                  No comments yet
                </div>
              ) : (
                selected.comments.map(c => (
                  <div key={c.id} style={{
                    background: 'var(--gray-50)', borderRadius: 8,
                    padding: '10px 14px', marginBottom: 8,
                    border: '1px solid var(--gray-200)'
                  }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 4 }}>
                      <span style={{ fontWeight: 600, fontSize: 12 }}>{c.authorName}</span>
                      <span style={{ fontSize: 11, color: 'var(--gray-400)' }}>
                        {formatDate(c.createdAt)}
                      </span>
                    </div>
                    <p style={{ fontSize: 13, margin: 0 }}>{c.content}</p>
                  </div>
                ))
              )}
            </div>

            {/* Add Comment */}
            {selected.status !== 'CLOSED' && selected.status !== 'RESOLVED' && (
              <div>
                <textarea
                  className="form-control"
                  rows={3}
                  placeholder="Add a comment or provide additional information..."
                  value={comment}
                  onChange={e => setComment(e.target.value)}
                />
                <button
                  className="btn btn-primary btn-sm"
                  style={{ marginTop: 8 }}
                  onClick={handleComment}
                  disabled={submitting || !comment.trim()}
                >
                  {submitting ? 'Posting...' : 'Post Comment'}
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
};

export default Support;
