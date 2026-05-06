import axiosInstance from './axiosConfig';
import { ApiResponse, Enrollment, PagedResponse } from '../types';

export const enrollmentApi = {
  enroll: async (sessionId: number, userId?: number): Promise<ApiResponse<Enrollment>> => {
    const res = await axiosInstance.post('/enrollments', { sessionId, userId });
    return res.data;
  },

  getMyEnrollments: async (page = 0, size = 20): Promise<ApiResponse<PagedResponse<Enrollment>>> => {
    const res = await axiosInstance.get('/enrollments/my', { params: { page, size } });
    return res.data;
  },

  getMyActive: async (): Promise<ApiResponse<Enrollment[]>> => {
    const res = await axiosInstance.get('/enrollments/my/active');
    return res.data;
  },

  getSessionEnrollments: async (sessionId: number, page = 0, size = 50): Promise<ApiResponse<PagedResponse<Enrollment>>> => {
    const res = await axiosInstance.get(`/enrollments/session/${sessionId}`, { params: { page, size } });
    return res.data;
  },

  complete: async (enrollmentId: number, data: { completionScore?: number; feedback?: string }): Promise<ApiResponse<Enrollment>> => {
    const res = await axiosInstance.put(`/enrollments/${enrollmentId}/complete`, data);
    return res.data;
  },

  cancel: async (enrollmentId: number): Promise<ApiResponse<Enrollment>> => {
    const res = await axiosInstance.put(`/enrollments/${enrollmentId}/cancel`);
    return res.data;
  },
};
