import axiosInstance from './axiosConfig';
import { ApiResponse, CourseSession, PagedResponse } from '../types';
import {
  SessionTemplate, AttendanceRecord, SurveyResult, MarkAttendanceRequest,
  SurveySubmitRequest, CreateSessionTemplateRequest
} from '../types';

export const sessionApi = {
  // ── Core session queries ──────────────────────────────────────────────
  getUpcoming: async (): Promise<ApiResponse<CourseSession[]>> => {
    const res = await axiosInstance.get('/sessions/upcoming');
    return res.data;
  },

  getById: async (id: number): Promise<ApiResponse<CourseSession>> => {
    const res = await axiosInstance.get(`/sessions/${id}`);
    return res.data;
  },

  getByCourse: async (courseId: number, page = 0, size = 10): Promise<ApiResponse<PagedResponse<CourseSession>>> => {
    const res = await axiosInstance.get(`/sessions/course/${courseId}`, { params: { page, size } });
    return res.data;
  },

  getUpcomingByCourse: async (courseId: number): Promise<ApiResponse<CourseSession[]>> => {
    const res = await axiosInstance.get(`/sessions/course/${courseId}/upcoming`);
    return res.data;
  },

  getByInstructor: async (instructorId: number): Promise<ApiResponse<PagedResponse<CourseSession>>> => {
    const res = await axiosInstance.get(`/sessions/instructor/${instructorId}`);
    return res.data;
  },

  create: async (data: {
    courseId: number; instructorId?: number; templateId?: number;
    startDate: string; endDate: string;
    location?: string; virtual?: boolean; virtualLink?: string;
    capacity: number; notes?: string; agenda?: string; materials?: string;
  }): Promise<ApiResponse<CourseSession>> => {
    const res = await axiosInstance.post('/sessions', data);
    return res.data;
  },

  cancel: async (id: number): Promise<ApiResponse<CourseSession>> => {
    const res = await axiosInstance.put(`/sessions/${id}/cancel`);
    return res.data;
  },

  complete: async (id: number): Promise<ApiResponse<CourseSession>> => {
    const res = await axiosInstance.put(`/sessions/${id}/complete`);
    return res.data;
  },

  // ── US08 AC1: Templates ──────────────────────────────────────────────
  getTemplates: async (): Promise<ApiResponse<SessionTemplate[]>> => {
    const res = await axiosInstance.get('/sessions/templates');
    return res.data;
  },

  getTemplate: async (id: number): Promise<ApiResponse<SessionTemplate>> => {
    const res = await axiosInstance.get(`/sessions/templates/${id}`);
    return res.data;
  },

  createTemplate: async (data: CreateSessionTemplateRequest): Promise<ApiResponse<SessionTemplate>> => {
    const res = await axiosInstance.post('/sessions/templates', data);
    return res.data;
  },

  updateTemplate: async (id: number, data: CreateSessionTemplateRequest): Promise<ApiResponse<SessionTemplate>> => {
    const res = await axiosInstance.put(`/sessions/templates/${id}`, data);
    return res.data;
  },

  deleteTemplate: async (id: number): Promise<ApiResponse<void>> => {
    const res = await axiosInstance.delete(`/sessions/templates/${id}`);
    return res.data;
  },

  // ── US08 AC2: Attendance ─────────────────────────────────────────────
  generateAttendanceCode: async (sessionId: number): Promise<ApiResponse<CourseSession>> => {
    const res = await axiosInstance.post(`/sessions/${sessionId}/attendance-code`);
    return res.data;
  },

  checkIn: async (sessionId: number, userId: number, code: string): Promise<ApiResponse<AttendanceRecord>> => {
    const res = await axiosInstance.post(`/sessions/${sessionId}/check-in`, null, {
      params: { userId, code }
    });
    return res.data;
  },

  markAttendance: async (sessionId: number, data: MarkAttendanceRequest): Promise<ApiResponse<AttendanceRecord>> => {
    const res = await axiosInstance.put(`/sessions/${sessionId}/attendance`, data);
    return res.data;
  },

  getAttendance: async (sessionId: number): Promise<ApiResponse<AttendanceRecord[]>> => {
    const res = await axiosInstance.get(`/sessions/${sessionId}/attendance`);
    return res.data;
  },

  // ── US08 AC3: Surveys ────────────────────────────────────────────────
  sendSurveys: async (sessionId: number): Promise<ApiResponse<void>> => {
    const res = await axiosInstance.post(`/sessions/${sessionId}/send-survey`);
    return res.data;
  },

  submitSurvey: async (data: SurveySubmitRequest): Promise<ApiResponse<void>> => {
    const res = await axiosInstance.post('/sessions/survey/submit', data);
    return res.data;
  },

  getSurveyResults: async (sessionId: number): Promise<ApiResponse<SurveyResult>> => {
    const res = await axiosInstance.get(`/sessions/${sessionId}/survey-results`);
    return res.data;
  },
};
