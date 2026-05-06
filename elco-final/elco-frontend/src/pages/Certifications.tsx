import React, { useEffect, useRef, useState } from 'react';
import { certificationApi, BulkCertResult, BulkCertRowResult } from '../api/certificationApi';
import { Certification } from '../types';
import { useAuth } from '../context/AuthContext';

// ── helpers ───────────────────────────────────────────────────────────────────
const fmtDate = (d?: string) =>
  d ? new Date(d).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : '—';

const STATUS_COLOR: Record<string, string> = {
  ACTIVE:  '#1D9E75',
  EXPIRED: '#E24B4A',
  REVOKED: '#888',
};

const ROW_STATUS_BG: Record<string, string> = {
  SUCCESS: '#E1F5EE',
  ERROR:   '#FCEBEB',
  SKIPPED: '#FAEEDA',
};

const ROW_STATUS_COLOR: Record<string, string> = {
  SUCCESS: '#085041',
  ERROR:   '#791F1F',
  SKIPPED: '#633806',
};
// ─────────────────────────────────────────────────────────────────────────────

// ── sub-components ────────────────────────────────────────────────────────────

/** Single certification card */
const CertCard: React.FC<{ cert: Certification; onRenew?: (id: number) => void; isAdmin: boolean }> = ({
  cert, onRenew, isAdmin
}) => (
  <div className="card" style={{
    border: `2px solid ${STATUS_COLOR[cert.status] ?? '#ccc'}`,
    position: 'relative', overflow: 'hidden',
  }}>
    {/* status ribbon */}
    <div style={{
      position: 'absolute', top: 0, right: 0,
      background: STATUS_COLOR[cert.status] ?? '#888',
      color: '#fff', padding: '3px 12px', fontSize: 11, fontWeight: 700,
    }}>
      {cert.status}
    </div>

    <div style={{ marginBottom: 14 }}>
      <div style={{ fontSize: 30, marginBottom: 8 }}>🏆</div>
      <h3 style={{ fontSize: 16, marginBottom: 4 }}>{cert.courseTitle}</h3>
      <p style={{ fontSize: 11, color: 'var(--gray-400)', fontFamily: 'monospace' }}>
        {cert.certificateNumber}
      </p>
    </div>

    <div style={{ borderTop: '1px solid var(--gray-100)', paddingTop: 12 }}>
      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
        <div>
          <div style={{ fontSize: 10, color: 'var(--gray-400)', textTransform: 'uppercase', letterSpacing: 0.5 }}>Issued</div>
          <div style={{ fontSize: 13, fontWeight: 500 }}>{fmtDate(cert.issuedDate)}</div>
        </div>
        {cert.expiryDate && (
          <div>
            <div style={{ fontSize: 10, color: 'var(--gray-400)', textTransform: 'uppercase', letterSpacing: 0.5 }}>Expires</div>
            <div style={{ fontSize: 13, fontWeight: 500, color: cert.expired ? 'var(--danger)' : 'inherit' }}>
              {fmtDate(cert.expiryDate)}
            </div>
          </div>
        )}
        {cert.score != null && (
          <div>
            <div style={{ fontSize: 10, color: 'var(--gray-400)', textTransform: 'uppercase', letterSpacing: 0.5 }}>Score</div>
            <div style={{ fontSize: 13, fontWeight: 600, color: cert.score >= 70 ? 'var(--success)' : 'var(--danger)' }}>
              {cert.score}%
            </div>
          </div>
        )}
        <div>
          <div style={{ fontSize: 10, color: 'var(--gray-400)', textTransform: 'uppercase', letterSpacing: 0.5 }}>Issuer</div>
          <div style={{ fontSize: 13 }}>{cert.issuer}</div>
        </div>
      </div>

      {isAdmin && cert.status !== 'ACTIVE' && onRenew && (
        <button
          className="btn btn-primary btn-sm"
          style={{ marginTop: 12, width: '100%' }}
          onClick={() => onRenew(cert.id)}
        >
          Renew Certification
        </button>
      )}
    </div>
  </div>
);

/** Bulk upload row result row */
const RowResultRow: React.FC<{ row: BulkCertRowResult }> = ({ row }) => (
  <tr>
    <td style={{ textAlign: 'center', fontWeight: 600 }}>#{row.rowNumber}</td>
    <td style={{ fontSize: 12 }}>{row.email || '—'}</td>
    <td style={{ fontSize: 12 }}>{row.courseId || '—'}</td>
    <td style={{ fontSize: 12 }}>{row.issuedDate || '—'}</td>
    <td>
      <span style={{
        fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 100,
        background: ROW_STATUS_BG[row.status],
        color: ROW_STATUS_COLOR[row.status],
      }}>
        {row.status}
      </span>
    </td>
    <td style={{ fontSize: 11, fontFamily: 'monospace', color: 'var(--gray-500)' }}>
      {row.certNumber || '—'}
    </td>
    <td style={{ fontSize: 11, color: 'var(--danger)' }}>
      {row.errors?.length > 0 ? row.errors.join('; ') : '—'}
    </td>
  </tr>
);

// ─────────────────────────────────────────────────────────────────────────────

const Certifications: React.FC = () => {
  const { user } = useAuth();
  const isAdmin = user?.roles?.some(r => r === 'ROLE_ADMIN' || r === 'ROLE_COMPLIANCE') ?? false;

  // My certifications
  const [certs, setCerts]       = useState<Certification[]>([]);
  const [loading, setLoading]   = useState(true);

  // Verify panel
  const [verifyNum, setVerifyNum]     = useState('');
  const [verified, setVerified]       = useState<Certification | null>(null);
  const [verifyError, setVerifyError] = useState('');
  const [verifying, setVerifying]     = useState(false);

  // Bulk upload panel
  const [showBulk, setShowBulk]         = useState(false);
  const [uploading, setUploading]       = useState(false);
  const [uploadResult, setUploadResult] = useState<BulkCertResult | null>(null);
  const [uploadError, setUploadError]   = useState('');
  const [filterStatus, setFilterStatus] = useState<'ALL' | 'SUCCESS' | 'ERROR' | 'SKIPPED'>('ALL');
  const fileInputRef = useRef<HTMLInputElement>(null);

  // Load my certs
  const loadCerts = () => {
    setLoading(true);
    certificationApi.getMyCertifications()
      .then(res => { if (res.success) setCerts(res.data.content ?? []); })
      .finally(() => setLoading(false));
  };

  useEffect(() => { loadCerts(); }, []);

  // Verify
  const handleVerify = async () => {
    if (!verifyNum.trim()) return;
    setVerifying(true); setVerifyError(''); setVerified(null);
    try {
      const res = await certificationApi.verify(verifyNum.trim());
      if (res.success) setVerified(res.data);
    } catch (err: any) {
      setVerifyError(err.response?.data?.error || 'Certificate not found');
    } finally { setVerifying(false); }
  };

  // Renew
  const handleRenew = async (id: number) => {
    try {
      await certificationApi.renew(id);
      loadCerts();
    } catch (err: any) {
      alert(err.response?.data?.error || 'Renewal failed');
    }
  };

  // ── US04: Bulk upload ─────────────────────────────────────────────────────
  const handleFileSelect = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true); setUploadResult(null); setUploadError('');
    try {
      const res = await certificationApi.bulkUpload(file);
      if (res.success) {
        setUploadResult(res.data);
        // Refresh my certs in case any belonged to current user
        loadCerts();
      } else {
        setUploadError(res.error ?? 'Upload failed');
      }
    } catch (err: any) {
      setUploadError(err.response?.data?.error ?? 'Upload failed. Check file format.');
    } finally {
      setUploading(false);
      // Reset file input so same file can be re-uploaded if needed
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  const handleDownloadTemplate = async () => {
    try { await certificationApi.downloadTemplate(); }
    catch { alert('Could not download template'); }
  };

  const filteredRows = uploadResult?.rows.filter(r =>
    filterStatus === 'ALL' || r.status === filterStatus
  ) ?? [];
  // ─────────────────────────────────────────────────────────────────────────

  if (loading) return <div className="loading-container"><div className="spinner"></div></div>;

  return (
    <div>
      {/* ── Page header ─────────────────────────────────────────────────── */}
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <div>
          <h1 className="page-title">My Certifications</h1>
          <p className="page-subtitle">{certs.length} certification{certs.length !== 1 ? 's' : ''}</p>
        </div>
        {isAdmin && (
          <button
            className={`btn ${showBulk ? 'btn-secondary' : 'btn-primary'}`}
            onClick={() => { setShowBulk(!showBulk); setUploadResult(null); setUploadError(''); }}
          >
            {showBulk ? '✕ Close Bulk Upload' : '📤 Bulk Upload History'}
          </button>
        )}
      </div>

      {/* ── US04: Bulk Upload Panel ──────────────────────────────────────── */}
      {isAdmin && showBulk && (
        <div className="card" style={{ marginBottom: 28, border: '2px dashed var(--primary)' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
            <div>
              <h3 style={{ fontSize: 16, marginBottom: 4 }}>📤 Bulk Import Historical Certifications</h3>
              <p style={{ fontSize: 13, color: 'var(--gray-500)', margin: 0 }}>
                Upload a CSV file to import historical certifications. Each row is validated individually
                and a full error report is returned.
              </p>
            </div>
            <button
              className="btn btn-secondary btn-sm"
              onClick={handleDownloadTemplate}
              style={{ whiteSpace: 'nowrap', marginLeft: 16 }}
            >
              ⬇ Download CSV Template
            </button>
          </div>

          {/* CSV format hint */}
          <div style={{
            background: 'var(--gray-50)', border: '1px solid var(--gray-200)',
            borderRadius: 8, padding: '10px 14px', marginBottom: 16, fontSize: 12,
          }}>
            <strong>Required columns:</strong> email, courseId, issuedDate &nbsp;|&nbsp;
            <strong>Optional:</strong> expiryDate, score, certNumber, issuer, status &nbsp;|&nbsp;
            <strong>Date format:</strong> yyyy-MM-dd &nbsp;|&nbsp;
            <strong>Status values:</strong> ACTIVE | EXPIRED | REVOKED
          </div>

          {/* Drop zone / file input */}
          <div
            onClick={() => fileInputRef.current?.click()}
            style={{
              border: '2px dashed var(--gray-300)',
              borderRadius: 10, padding: '32px 24px', textAlign: 'center',
              cursor: uploading ? 'not-allowed' : 'pointer',
              background: uploading ? 'var(--gray-50)' : 'white',
              transition: 'all 0.2s',
            }}
            onDragOver={e => e.preventDefault()}
            onDrop={e => {
              e.preventDefault();
              const file = e.dataTransfer.files?.[0];
              if (file && !uploading) {
                // Trigger upload via synthetic input change
                const dt = new DataTransfer(); dt.items.add(file);
                if (fileInputRef.current) {
                  fileInputRef.current.files = dt.files;
                  fileInputRef.current.dispatchEvent(new Event('change', { bubbles: true }));
                }
              }
            }}
          >
            {uploading ? (
              <div>
                <div className="spinner" style={{ margin: '0 auto 12px' }}></div>
                <p style={{ color: 'var(--gray-500)', margin: 0 }}>Uploading and validating…</p>
              </div>
            ) : (
              <div>
                <div style={{ fontSize: 36, marginBottom: 10 }}>📂</div>
                <p style={{ fontWeight: 600, marginBottom: 4 }}>Click to browse or drag & drop a CSV file</p>
                <p style={{ fontSize: 12, color: 'var(--gray-400)', margin: 0 }}>Only .csv files accepted</p>
              </div>
            )}
            <input
              ref={fileInputRef}
              type="file"
              accept=".csv"
              style={{ display: 'none' }}
              onChange={handleFileSelect}
              disabled={uploading}
            />
          </div>

          {/* Upload error */}
          {uploadError && (
            <div className="alert alert-danger" style={{ marginTop: 14, marginBottom: 0 }}>
              ❌ {uploadError}
            </div>
          )}

          {/* ── Validation Report ───────────────────────────────────────── */}
          {uploadResult && (
            <div style={{ marginTop: 20 }}>
              {/* Summary cards */}
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 10, marginBottom: 18 }}>
                {[
                  { label: 'Total Rows',  value: uploadResult.totalRows,    color: '#185FA5', bg: '#E6F1FB' },
                  { label: 'Imported',    value: uploadResult.successCount,  color: '#085041', bg: '#E1F5EE' },
                  { label: 'Errors',      value: uploadResult.errorCount,    color: '#791F1F', bg: '#FCEBEB' },
                  { label: 'Skipped',     value: uploadResult.skippedCount,  color: '#633806', bg: '#FAEEDA' },
                ].map(s => (
                  <div key={s.label} style={{
                    background: s.bg, borderRadius: 10, padding: '12px 16px', textAlign: 'center',
                  }}>
                    <div style={{ fontSize: 28, fontWeight: 700, color: s.color }}>{s.value}</div>
                    <div style={{ fontSize: 12, color: s.color, fontWeight: 500 }}>{s.label}</div>
                  </div>
                ))}
              </div>

              {/* Overall status banner */}
              <div className={`alert alert-${uploadResult.errorCount === 0 ? 'success' : 'danger'}`}
                   style={{ marginBottom: 14 }}>
                {uploadResult.errorCount === 0
                  ? `✅ All ${uploadResult.successCount} certifications imported successfully!`
                  : `⚠️ ${uploadResult.successCount} imported, ${uploadResult.errorCount} failed — see row details below.`}
                {uploadResult.skippedCount > 0 &&
                  ` ${uploadResult.skippedCount} row(s) skipped (already existed).`}
              </div>

              {/* Row filter tabs */}
              <div style={{ display: 'flex', gap: 8, marginBottom: 12 }}>
                {(['ALL', 'SUCCESS', 'ERROR', 'SKIPPED'] as const).map(s => {
                  const count = s === 'ALL'
                    ? uploadResult.totalRows
                    : uploadResult.rows.filter(r => r.status === s).length;
                  return (
                    <button
                      key={s}
                      className={`btn btn-sm ${filterStatus === s ? 'btn-primary' : 'btn-secondary'}`}
                      onClick={() => setFilterStatus(s)}
                    >
                      {s} ({count})
                    </button>
                  );
                })}
              </div>

              {/* Row results table */}
              <div className="table-wrapper" style={{ maxHeight: 400, overflowY: 'auto' }}>
                <table style={{ width: '100%', fontSize: 12 }}>
                  <thead>
                    <tr>
                      <th style={{ width: 50 }}>Row</th>
                      <th>Email</th>
                      <th style={{ width: 80 }}>Course ID</th>
                      <th style={{ width: 100 }}>Issued Date</th>
                      <th style={{ width: 80 }}>Status</th>
                      <th>Cert Number</th>
                      <th>Validation Errors</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredRows.length === 0 ? (
                      <tr>
                        <td colSpan={7} style={{ textAlign: 'center', padding: 20, color: 'var(--gray-400)' }}>
                          No rows matching this filter
                        </td>
                      </tr>
                    ) : (
                      filteredRows.map(row => <RowResultRow key={row.rowNumber} row={row} />)
                    )}
                  </tbody>
                </table>
              </div>

              {/* Download report as CSV */}
              <div style={{ marginTop: 12, textAlign: 'right' }}>
                <button
                  className="btn btn-secondary btn-sm"
                  onClick={() => downloadReportCsv(uploadResult)}
                >
                  ⬇ Export Report as CSV
                </button>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ── Certificate Verifier ─────────────────────────────────────────── */}
      <div className="card" style={{ marginBottom: 24 }}>
        <h3 style={{ fontSize: 15, marginBottom: 12 }}>🔍 Verify a Certificate</h3>
        <div style={{ display: 'flex', gap: 10 }}>
          <input
            className="form-control"
            placeholder="Enter certificate number (e.g. ELCO-20240101-U1-C1-ABCDEFGH)"
            value={verifyNum}
            onChange={e => setVerifyNum(e.target.value)}
            onKeyDown={e => e.key === 'Enter' && handleVerify()}
            style={{ flex: 1 }}
          />
          <button className="btn btn-primary" onClick={handleVerify} disabled={verifying}>
            {verifying ? 'Verifying…' : 'Verify'}
          </button>
        </div>
        {verifyError && (
          <div className="alert alert-danger" style={{ marginTop: 10, marginBottom: 0 }}>
            {verifyError}
          </div>
        )}
        {verified && (
          <div className="alert alert-success" style={{ marginTop: 10, marginBottom: 0 }}>
            ✅ <strong>Valid Certificate</strong> — {verified.courseTitle} issued to{' '}
            <strong>{verified.userName}</strong> on {fmtDate(verified.issuedDate)}
            {verified.expiryDate && ` (Expires: ${fmtDate(verified.expiryDate)})`}
          </div>
        )}
      </div>

      {/* ── My Certifications Grid ───────────────────────────────────────── */}
      {certs.length === 0 ? (
        <div className="empty-state">
          <div className="empty-icon">🏆</div>
          <div className="empty-title">No certifications yet</div>
          <div className="empty-desc">Complete a course to earn your first certificate</div>
          <a href="/courses" className="btn btn-primary" style={{ marginTop: 16 }}>Browse Courses</a>
        </div>
      ) : (
        <div className="content-grid" style={{ gridTemplateColumns: 'repeat(auto-fill, minmax(320px, 1fr))' }}>
          {certs.map(cert => (
            <CertCard key={cert.id} cert={cert} isAdmin={isAdmin} onRenew={handleRenew} />
          ))}
        </div>
      )}
    </div>
  );
};

// ── Helper: export the validation report as a downloadable CSV ────────────────
function downloadReportCsv(result: BulkCertResult) {
  const rows = [
    ['Row', 'Email', 'CourseId', 'IssuedDate', 'Status', 'CertNumber', 'Errors'],
    ...result.rows.map(r => [
      String(r.rowNumber), r.email ?? '', r.courseId ?? '', r.issuedDate ?? '',
      r.status, r.certNumber ?? '', (r.errors ?? []).join(' | '),
    ]),
  ];
  const csv = rows.map(r => r.map(cell => `"${cell.replace(/"/g, '""')}"`).join(',')).join('\n');
  const blob = new Blob([csv], { type: 'text/csv' });
  const url  = URL.createObjectURL(blob);
  const a    = document.createElement('a');
  a.href     = url;
  a.download = `certification-upload-report-${Date.now()}.csv`;
  a.click();
  URL.revokeObjectURL(url);
}

export default Certifications;
