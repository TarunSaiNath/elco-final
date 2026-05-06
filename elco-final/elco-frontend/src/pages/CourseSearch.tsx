import React, { useState, useEffect, useCallback, useRef } from 'react';
import { courseApi } from '../api/courseApi';
import { Course } from '../types';
import CourseCard from '../components/CourseCard';

// ── US01 constants ────────────────────────────────────────────────────────────
const MODALITY_LABELS: Record<string, string> = {
  SELF_PACED: '🖥 Self-Paced',
  ILT: '🏫 Instructor-Led (ILT)',
  VILT: '🌐 Virtual ILT (VILT)',
};

const LEVEL_OPTIONS = [
  { value: 'BEGINNER',     label: '🟢 Beginner' },
  { value: 'INTERMEDIATE', label: '🟡 Intermediate' },
  { value: 'ADVANCED',     label: '🔴 Advanced' },
];

const DURATION_PRESETS = [
  { label: 'Any Duration',  min: undefined as number | undefined, max: undefined as number | undefined },
  { label: '≤ 2 hrs',       min: undefined, max: 2 },
  { label: '2 – 8 hrs',     min: 2,         max: 8 },
  { label: '8 – 20 hrs',    min: 8,         max: 20 },
  { label: '20+ hrs',       min: 20,        max: undefined },
];
// ─────────────────────────────────────────────────────────────────────────────

const CourseSearch: React.FC = () => {
  const [courses, setCourses] = useState<Course[]>([]);
  const [relatedCourses, setRelatedCourses] = useState<Course[]>([]);
  const [categories, setCategories] = useState<string[]>([]);
  const [modalities, setModalities] = useState<string[]>([]);

  // filter state
  const [keyword, setKeyword]               = useState('');
  const [category, setCategory]             = useState('');
  const [modality, setModality]             = useState('');
  const [level, setLevel]                   = useState('');
  const [durationPreset, setDurationPreset] = useState(0);
  const [hasCertification, setHasCertification] = useState(false);

  const [loading, setLoading]           = useState(false);
  const [totalElements, setTotalElements] = useState(0);
  const [page, setPage]                 = useState(0);
  const [totalPages, setTotalPages]     = useState(0);

  // Debounce keyword so we don't fire on every keystroke
  const keywordTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const [debouncedKeyword, setDebouncedKeyword] = useState('');

  useEffect(() => {
    if (keywordTimer.current) clearTimeout(keywordTimer.current);
    keywordTimer.current = setTimeout(() => setDebouncedKeyword(keyword), 300);
    return () => { if (keywordTimer.current) clearTimeout(keywordTimer.current); };
  }, [keyword]);

  // Load filter options once on mount — independent of search
  useEffect(() => {
    courseApi.getCategories()
      .then(res => { if (res.success && res.data) setCategories(res.data); })
      .catch(() => {});
    courseApi.getModalities()
      .then(res => { if (res.success && res.data) setModalities(res.data); })
      .catch(() => {});
  }, []);

  const doSearch = useCallback(async (
    kw: string, cat: string, mod: string, lvl: string,
    presetIdx: number, cert: boolean, pg: number
  ) => {
    setLoading(true);
    const preset = DURATION_PRESETS[presetIdx];
    try {
      const res = await courseApi.search({
        keyword:         kw  || undefined,
        category:        cat || undefined,
        modality:        mod || undefined,
        level:           lvl || undefined,
        durationMin:     preset.min,
        durationMax:     preset.max,
        hasCertification: cert || undefined,   // undefined = no filter
        page:            pg,
        size:            12,
      });
      if (res.success) {
        setCourses(res.data.content ?? []);
        setRelatedCourses(res.data.relatedCourses ?? []);
        setTotalElements(res.data.totalElements ?? 0);
        setTotalPages(res.data.totalPages ?? 0);
      }
    } catch (err) {
      console.error('Course search failed', err);
      setCourses([]);
    } finally {
      setLoading(false);
    }
  }, []);

  // Re-search whenever any filter changes
  useEffect(() => {
    doSearch(debouncedKeyword, category, modality, level, durationPreset, hasCertification, 0);
    setPage(0);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [debouncedKeyword, category, modality, level, durationPreset, hasCertification]);

  const handlePageChange = (pg: number) => {
    setPage(pg);
    doSearch(debouncedKeyword, category, modality, level, durationPreset, hasCertification, pg);
    window.scrollTo(0, 0);
  };

  const clearFilters = () => {
    setKeyword('');
    setCategory('');
    setModality('');
    setLevel('');
    setDurationPreset(0);
    setHasCertification(false);
  };

  const hasActiveFilters = keyword || category || modality || level || durationPreset !== 0 || hasCertification;

  return (
    <div>
      {/* ── Page header ───────────────────────────────────────────────────── */}
      <div className="page-header">
        <div>
          <h1 className="page-title">Course Catalog</h1>
          <p className="page-subtitle">
            {loading ? 'Loading…' : `${totalElements} course${totalElements !== 1 ? 's' : ''} available`}
          </p>
        </div>
      </div>

      {/* ── US01: Extended filter panel ───────────────────────────────────── */}
      <div style={{
        background: 'var(--gray-50, #f8f9fa)',
        border: '1px solid var(--gray-200, #e2e8f0)',
        borderRadius: 'var(--radius, 8px)',
        padding: '16px 18px',
        marginBottom: 24,
      }}>

        {/* Row 1: keyword + category */}
        <div style={{ display: 'flex', gap: 10, marginBottom: 12, flexWrap: 'wrap' }}>
          <div className="search-input-wrapper" style={{ flex: '2 1 240px' }}>
            <span className="search-icon">🔍</span>
            <input
              className="search-input"
              placeholder="Search by title, keyword, or skill…"
              value={keyword}
              onChange={e => setKeyword(e.target.value)}
            />
          </div>

          <select
            className="form-control"
            style={{ flex: '1 1 160px' }}
            value={category}
            onChange={e => setCategory(e.target.value)}
          >
            <option value="">All Categories</option>
            {categories.map(c => <option key={c} value={c}>{c}</option>)}
          </select>
        </div>

        {/* Row 2: modality, level, duration, certification */}
        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', alignItems: 'center' }}>

          {/* Modality — US01 */}
          <select
            className="form-control"
            style={{ flex: '1 1 190px' }}
            value={modality}
            onChange={e => setModality(e.target.value)}
          >
            <option value="">All Modalities</option>
            {modalities.length > 0
              ? modalities.map(m => (
                  <option key={m} value={m}>{MODALITY_LABELS[m] ?? m}</option>
                ))
              : (
                  // Fallback static options so the dropdown is never empty
                  <>
                    <option value="SELF_PACED">{MODALITY_LABELS.SELF_PACED}</option>
                    <option value="ILT">{MODALITY_LABELS.ILT}</option>
                    <option value="VILT">{MODALITY_LABELS.VILT}</option>
                  </>
                )
            }
          </select>

          {/* Level — US01 */}
          <select
            className="form-control"
            style={{ flex: '1 1 160px' }}
            value={level}
            onChange={e => setLevel(e.target.value)}
          >
            <option value="">All Levels</option>
            {LEVEL_OPTIONS.map(l => (
              <option key={l.value} value={l.value}>{l.label}</option>
            ))}
          </select>

          {/* Duration preset — US01 */}
          <select
            className="form-control"
            style={{ flex: '1 1 150px' }}
            value={durationPreset}
            onChange={e => setDurationPreset(Number(e.target.value))}
          >
            {DURATION_PRESETS.map((p, i) => (
              <option key={i} value={i}>{p.label}</option>
            ))}
          </select>

          {/* Certification relevance — US01 */}
          <label style={{
            display: 'flex', alignItems: 'center', gap: 7,
            fontSize: 13, cursor: 'pointer', whiteSpace: 'nowrap',
            padding: '6px 10px',
            background: hasCertification ? '#e8f1fb' : 'transparent',
            border: `1px solid ${hasCertification ? '#378ADD' : 'var(--gray-300, #cbd5e0)'}`,
            borderRadius: 'var(--radius, 8px)',
            color: hasCertification ? '#185FA5' : 'inherit',
            fontWeight: hasCertification ? 600 : 400,
            transition: 'all 0.15s',
          }}>
            <input
              type="checkbox"
              checked={hasCertification}
              onChange={e => setHasCertification(e.target.checked)}
              style={{ accentColor: '#378ADD' }}
            />
            🏆 Grants Certification
          </label>

          {hasActiveFilters && (
            <button
              className="btn btn-secondary btn-sm"
              onClick={clearFilters}
              style={{ whiteSpace: 'nowrap' }}
            >
              ✕ Clear All
            </button>
          )}
        </div>
      </div>
      {/* ──────────────────────────────────────────────────────────────────── */}

      {/* Active filter chips */}
      {hasActiveFilters && (
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 16 }}>
          {keyword && <FilterChip label={`"${keyword}"`} onRemove={() => setKeyword('')} />}
          {category && <FilterChip label={category} onRemove={() => setCategory('')} />}
          {modality && <FilterChip label={MODALITY_LABELS[modality] ?? modality} onRemove={() => setModality('')} />}
          {level && <FilterChip label={level} onRemove={() => setLevel('')} />}
          {durationPreset > 0 && <FilterChip label={DURATION_PRESETS[durationPreset].label} onRemove={() => setDurationPreset(0)} />}
          {hasCertification && <FilterChip label="Grants Certification" onRemove={() => setHasCertification(false)} />}
        </div>
      )}

      {/* ── Results ───────────────────────────────────────────────────────── */}
      {loading ? (
        <div className="loading-container">
          <div className="spinner"></div>
          <p>Loading courses…</p>
        </div>
      ) : courses.length === 0 ? (
        <div className="empty-state">
          <div className="empty-icon">🔍</div>
          <div className="empty-title">No courses found</div>
          <div className="empty-desc">
            {hasActiveFilters
              ? 'Try clearing some filters to see more results.'
              : 'No courses are available yet.'}
          </div>
          {hasActiveFilters && (
            <button className="btn btn-primary" style={{ marginTop: 16 }} onClick={clearFilters}>
              Clear All Filters
            </button>
          )}
        </div>
      ) : (
        <>
          <div className="course-grid">
            {courses.map(course => (
              <CourseCard key={course.id} course={course} />
            ))}
          </div>

          {totalPages > 1 && (
            <div style={{ display: 'flex', justifyContent: 'center', gap: 8, marginTop: 32 }}>
              <button
                className="btn btn-secondary btn-sm"
                onClick={() => handlePageChange(page - 1)}
                disabled={page === 0}
              >← Previous</button>

              {Array.from({ length: Math.min(totalPages, 10) }, (_, i) => (
                <button
                  key={i}
                  className={`btn btn-sm ${i === page ? 'btn-primary' : 'btn-secondary'}`}
                  onClick={() => handlePageChange(i)}
                >{i + 1}</button>
              ))}

              <button
                className="btn btn-secondary btn-sm"
                onClick={() => handlePageChange(page + 1)}
                disabled={page >= totalPages - 1}
              >Next →</button>
            </div>
          )}
        </>
      )}

      {/* ── US01: Related / synonym suggestions ───────────────────────────── */}
      {!loading && relatedCourses.length > 0 && (
        <div style={{ marginTop: 40 }}>
          <h3 style={{
            fontSize: 14, fontWeight: 600, color: 'var(--gray-500, #718096)',
            textTransform: 'uppercase', letterSpacing: 0.5, marginBottom: 14
          }}>
            💡 Related Courses You Might Like
          </h3>
          <div className="course-grid">
            {relatedCourses.map(course => (
              <CourseCard key={course.id} course={course} />
            ))}
          </div>
        </div>
      )}
    </div>
  );
};

// Small helper chip component
const FilterChip: React.FC<{ label: string; onRemove: () => void }> = ({ label, onRemove }) => (
  <span style={{
    display: 'inline-flex', alignItems: 'center', gap: 5,
    fontSize: 12, padding: '3px 10px',
    background: '#e8f1fb', color: '#185FA5',
    borderRadius: 100, fontWeight: 500,
  }}>
    {label}
    <button
      onClick={onRemove}
      style={{
        background: 'none', border: 'none', cursor: 'pointer',
        color: '#185FA5', fontSize: 13, lineHeight: 1, padding: 0
      }}
    >×</button>
  </span>
);

export default CourseSearch;
