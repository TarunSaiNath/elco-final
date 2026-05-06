import axiosInstance from './axiosConfig';
import { ApiResponse, Course, PagedResponse } from '../types';

// ── US07 types ────────────────────────────────────────────────────────────────
export interface CourseVersionDTO {
  id: number;
  courseId: number;
  versionNumber: number;
  status: string;
  title: string;
  description?: string;
  category?: string;
  durationHours?: number;
  contentUrl?: string;
  skillsTaught?: string;
  diffSummary?: string;
  savedBy?: string;
  changeNote?: string;
  createdAt: string;
}

export interface ReviewCourseRequest {
  approved: boolean;
  reviewNotes?: string;
}

export interface CreateCourseRequest {
  title: string;
  description?: string;
  category: string;
  durationHours: number;
  cost?: number;
  mandatory?: boolean;
  mandatoryForRoles?: string;
  version?: string;
  thumbnailUrl?: string;
  contentUrl?: string;
  instructorId?: number;
  skillIds?: number[];
  endOfLifeDate?: string;  // yyyy-MM-dd
  changeNote?: string;
}
// ─────────────────────────────────────────────────────────────────────────────

export const courseApi = {
  // Discovery
  search: async (params: {
    keyword?: string; category?: string;
    modality?: string; level?: string; durationMin?: number; durationMax?: number; hasCertification?: boolean;
    page?: number; size?: number; sortBy?: string; sortDir?: string;
  }): Promise<ApiResponse<PagedResponse<Course>>> => {
    const res = await axiosInstance.get('/courses/search', { params });
    return res.data;
  },

  getById: async (id: number): Promise<ApiResponse<Course>> => {
    const res = await axiosInstance.get(`/courses/${id}`);
    return res.data;
  },

  getCategories: async (): Promise<ApiResponse<string[]>> => {
    const res = await axiosInstance.get('/courses/categories');
    return res.data;
  },

  getModalities: async (): Promise<ApiResponse<string[]>> => ({
    success: true,
    data: ['SELF_PACED', 'ILT', 'VILT'],
  }),

  getMandatory: async (): Promise<ApiResponse<Course[]>> => {
    const res = await axiosInstance.get('/courses/mandatory');
    return res.data;
  },

  // Admin views (US07)
  getAllAdmin: async (): Promise<ApiResponse<Course[]>> => {
    const res = await axiosInstance.get('/courses/admin/all');
    return res.data;
  },

  getUnderReview: async (): Promise<ApiResponse<Course[]>> => {
    const res = await axiosInstance.get('/courses/admin/under-review');
    return res.data;
  },

  // CRUD
  create: async (req: CreateCourseRequest): Promise<ApiResponse<Course>> => {
    const res = await axiosInstance.post('/courses', req);
    return res.data;
  },

  update: async (id: number, req: Partial<CreateCourseRequest>): Promise<ApiResponse<Course>> => {
    const res = await axiosInstance.put(`/courses/${id}`, req);
    return res.data;
  },

  // Workflow (US07)
  submitForReview: async (id: number): Promise<ApiResponse<Course>> => {
    const res = await axiosInstance.post(`/courses/${id}/submit-review`);
    return res.data;
  },

  review: async (id: number, req: ReviewCourseRequest): Promise<ApiResponse<Course>> => {
    const res = await axiosInstance.post(`/courses/${id}/review`, req);
    return res.data;
  },

  publish: async (id: number): Promise<ApiResponse<Course>> => {
    const res = await axiosInstance.put(`/courses/${id}/publish`);
    return res.data;
  },

  archive: async (id: number): Promise<ApiResponse<Course>> => {
    const res = await axiosInstance.put(`/courses/${id}/archive`);
    return res.data;
  },

  // Version history (US07)
  getVersionHistory: async (id: number): Promise<ApiResponse<CourseVersionDTO[]>> => {
    const res = await axiosInstance.get(`/courses/${id}/versions`);
    return res.data;
  },

  getVersion: async (id: number, vNum: number): Promise<ApiResponse<CourseVersionDTO>> => {
    const res = await axiosInstance.get(`/courses/${id}/versions/${vNum}`);
    return res.data;
  },

  rollback: async (id: number, vNum: number): Promise<ApiResponse<Course>> => {
    const res = await axiosInstance.post(`/courses/${id}/rollback/${vNum}`);
    return res.data;
  },
};
