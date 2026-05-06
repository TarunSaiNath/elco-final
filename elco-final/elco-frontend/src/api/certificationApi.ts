import axiosInstance from './axiosConfig';
import { ApiResponse, Certification, PagedResponse } from '../types';

// ── US04: Bulk upload result types ────────────────────────────────────────────
export interface BulkCertRowResult {
  rowNumber: number;
  email: string;
  courseId: string;
  issuedDate: string;
  status: 'SUCCESS' | 'ERROR' | 'SKIPPED';
  certNumber?: string;
  errors: string[];
}

export interface BulkCertResult {
  totalRows: number;
  successCount: number;
  errorCount: number;
  skippedCount: number;
  rows: BulkCertRowResult[];
  fullSuccess: boolean;
}
// ─────────────────────────────────────────────────────────────────────────────

export const certificationApi = {

  // ── Existing endpoints ────────────────────────────────────────────────────

  getMyCertifications: async (
    page = 0, size = 20
  ): Promise<ApiResponse<PagedResponse<Certification>>> => {
    const res = await axiosInstance.get('/certifications/my', { params: { page, size } });
    return res.data;
  },

  verify: async (certNumber: string): Promise<ApiResponse<Certification>> => {
    const res = await axiosInstance.get(`/certifications/verify/${certNumber}`);
    return res.data;
  },

  getExpiringSoon: async (days = 30): Promise<ApiResponse<Certification[]>> => {
    const res = await axiosInstance.get('/certifications/expiring-soon', { params: { days } });
    return res.data;
  },

  renew: async (id: number): Promise<ApiResponse<Certification>> => {
    const res = await axiosInstance.put(`/certifications/${id}/renew`);
    return res.data;
  },

  // ── US04: Bulk upload ─────────────────────────────────────────────────────

  /**
   * Upload a CSV file of historical certifications.
   * Returns the full validation + import report.
   */
  bulkUpload: async (file: File): Promise<ApiResponse<BulkCertResult>> => {
    const formData = new FormData();
    formData.append('file', file);
    const res = await axiosInstance.post('/certifications/bulk-upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return res.data;
  },

  /**
   * Download the blank CSV template so users know the expected column format.
   */
  downloadTemplate: async (): Promise<void> => {
    const res = await axiosInstance.get('/certifications/bulk-upload/template', {
      responseType: 'blob',
    });
    const url = URL.createObjectURL(new Blob([res.data], { type: 'text/csv' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = 'certification-upload-template.csv';
    a.click();
    URL.revokeObjectURL(url);
  },
};
