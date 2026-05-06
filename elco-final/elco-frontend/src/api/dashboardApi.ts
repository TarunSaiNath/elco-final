import axiosInstance from './axiosConfig';
import {
  ApiResponse, Dashboard, Kpi,
  RoiSummary, CourseRoi,
  KpiTrend, ScheduledReportConfig,
} from '../types';

export const dashboardApi = {
  // ── Existing ──────────────────────────────────────────────────────────────
  getMyDashboard: async (): Promise<ApiResponse<Dashboard>> => {
    const res = await axiosInstance.get('/dashboard/my');
    return res.data;
  },

  getUserDashboard: async (userId: number): Promise<ApiResponse<Dashboard>> => {
    const res = await axiosInstance.get(`/dashboard/user/${userId}`);
    return res.data;
  },

  getKpis: async (): Promise<ApiResponse<Kpi>> => {
    const res = await axiosInstance.get('/kpi');
    return res.data;
  },

  // ── US13 AC1: Time-series trend ───────────────────────────────────────────
  getKpiTrend: async (year?: number): Promise<ApiResponse<KpiTrend>> => {
    const res = await axiosInstance.get('/kpi/trend', { params: { year: year || 0 } });
    return res.data;
  },

  // ── US13 AC2: On-demand CSV download ─────────────────────────────────────
  downloadCsv: async (year?: number): Promise<void> => {
    const res = await axiosInstance.get('/kpi/export/csv', {
      params: { year: year || 0 },
      responseType: 'blob',
    });
    const url  = URL.createObjectURL(new Blob([res.data], { type: 'text/csv' }));
    const link = document.createElement('a');
    link.href  = url;
    link.download = `elco-kpi-${year || new Date().getFullYear()}.csv`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  },

  // ── US13 AC2: Scheduled report management ────────────────────────────────
  getScheduledReports: async (): Promise<ApiResponse<ScheduledReportConfig[]>> => {
    const res = await axiosInstance.get('/kpi/reports');
    return res.data;
  },

  createScheduledReport: async (data: {
    recipientEmail: string;
    recipientName?: string;
    schedule: string;
  }): Promise<ApiResponse<ScheduledReportConfig>> => {
    const res = await axiosInstance.post('/kpi/reports', data);
    return res.data;
  },

  toggleReport: async (id: number): Promise<ApiResponse<ScheduledReportConfig>> => {
    const res = await axiosInstance.put(`/kpi/reports/${id}/toggle`);
    return res.data;
  },

  deleteReport: async (id: number): Promise<ApiResponse<void>> => {
    const res = await axiosInstance.delete(`/kpi/reports/${id}`);
    return res.data;
  },

  sendReportNow: async (id: number): Promise<ApiResponse<void>> => {
    const res = await axiosInstance.post(`/kpi/reports/${id}/send-now`);
    return res.data;
  },

  // ── US14 AC3: ROI ─────────────────────────────────────────────────────────
  getRoiSummary: async (year?: number): Promise<ApiResponse<RoiSummary>> => {
    const res = await axiosInstance.get('/kpi/roi', { params: { year: year || 0 } });
    return res.data;
  },

  getCourseRoi: async (courseId: number, year?: number): Promise<ApiResponse<CourseRoi>> => {
    const res = await axiosInstance.get(`/kpi/roi/course/${courseId}`, {
      params: { year: year || 0 },
    });
    return res.data;
  },
};
