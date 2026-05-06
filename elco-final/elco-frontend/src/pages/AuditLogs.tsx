import React, { useEffect, useState } from 'react';
import axiosInstance from '../api/axiosConfig';

interface AuditLog {
  id: number;
  userId: number;
  username: string;
  action: string;
  entityType: string;
  entityId: string;
  details: string;
  success: boolean;
  timestamp: string;
}

const AuditLogs: React.FC = () => {
  const [logs, setLogs] = useState<AuditLog[]>([]);
  const [loading, setLoading] = useState(true);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [actionFilter, setActionFilter] = useState('');

  const load = (pg: number) => {
    axiosInstance.get('/audit', { params: { page: pg, size: 50, action: actionFilter || undefined } })
      .then(res => {
        if (res.data.success) {
          setLogs(res.data.data.content);
          setTotalPages(res.data.data.totalPages);
        }
      })
      .finally(() => setLoading(false));
  };

  useEffect(() => { load(0); setPage(0); }, [actionFilter]);

  const formatDate = (d: string) => new Date(d).toLocaleString('en-US', {
    month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit', second: '2-digit'
  });

  if (loading) return <div className="loading-container"><div className="spinner"></div></div>;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Audit Logs</h1>
          <p className="page-subtitle">System activity and compliance trail</p>
        </div>
      </div>

      <div className="search-bar" style={{ marginBottom: 16 }}>
        <input
          className="form-control"
          placeholder="Filter by action (e.g. ENROLL, CREATE_COURSE)..."
          value={actionFilter}
          onChange={e => setActionFilter(e.target.value)}
          style={{ maxWidth: 350 }}
        />
      </div>

      <div className="card" style={{ padding: 0 }}>
        <div className="table-wrapper">
          <table>
            <thead>
              <tr>
                <th>Timestamp</th>
                <th>User</th>
                <th>Action</th>
                <th>Entity</th>
                <th>Details</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {logs.map(log => (
                <tr key={log.id}>
                  <td style={{ whiteSpace: 'nowrap', fontSize: 12 }}>{formatDate(log.timestamp)}</td>
                  <td>
                    <span style={{ fontWeight: 500 }}>{log.username || '—'}</span>
                    {log.userId && <div style={{ fontSize: 11, color: 'var(--gray-400)' }}>#{log.userId}</div>}
                  </td>
                  <td>
                    <code style={{ background: 'var(--gray-100)', padding: '2px 6px', borderRadius: 4, fontSize: 11 }}>
                      {log.action}
                    </code>
                  </td>
                  <td>
                    {log.entityType && (
                      <div>
                        <span style={{ fontSize: 12 }}>{log.entityType}</span>
                        {log.entityId && <span style={{ color: 'var(--gray-400)', fontSize: 11 }}> #{log.entityId}</span>}
                      </div>
                    )}
                  </td>
                  <td style={{ maxWidth: 300, fontSize: 12, color: 'var(--gray-600)' }}>
                    {log.details}
                  </td>
                  <td>
                    <span className={`badge ${log.success ? 'badge-success' : 'badge-danger'}`}>
                      {log.success ? 'SUCCESS' : 'FAILED'}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {totalPages > 1 && (
        <div style={{ display: 'flex', justifyContent: 'center', gap: 8, marginTop: 20 }}>
          <button className="btn btn-secondary btn-sm" onClick={() => { setPage(p => p - 1); load(page - 1); }} disabled={page === 0}>← Prev</button>
          <span style={{ padding: '6px 12px', fontSize: 13 }}>Page {page + 1} of {totalPages}</span>
          <button className="btn btn-secondary btn-sm" onClick={() => { setPage(p => p + 1); load(page + 1); }} disabled={page >= totalPages - 1}>Next →</button>
        </div>
      )}
    </div>
  );
};

export default AuditLogs;
