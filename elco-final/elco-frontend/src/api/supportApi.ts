import axiosInstance from './axiosConfig';
import { ApiResponse, SupportCase, PagedResponse, CaseStatus } from '../types';

export const supportApi = {
  createCase: async (data: {
    title: string; description: string; priority?: string; category?: string;
  }): Promise<ApiResponse<SupportCase>> => {
    const res = await axiosInstance.post('/support', data);
    return res.data;
  },

  getMyCases: async (page = 0, size = 20): Promise<ApiResponse<PagedResponse<SupportCase>>> => {
    const res = await axiosInstance.get('/support/my', { params: { page, size } });
    return res.data;
  },

  getAll: async (status?: CaseStatus, page = 0, size = 20): Promise<ApiResponse<PagedResponse<SupportCase>>> => {
    const res = await axiosInstance.get('/support', { params: { status, page, size } });
    return res.data;
  },

  getTeamCases: async (status?: CaseStatus, page = 0, size = 20): Promise<ApiResponse<PagedResponse<SupportCase>>> => {
    const res = await axiosInstance.get('/support/team', { params: { status, page, size } });
    return res.data;
  },

  getById: async (id: number): Promise<ApiResponse<SupportCase>> => {
    const res = await axiosInstance.get(`/support/${id}`);
    return res.data;
  },

  addComment: async (caseId: number, content: string, internal = false): Promise<ApiResponse<SupportCase>> => {
    const res = await axiosInstance.post(`/support/${caseId}/comments`, { content, internal });
    return res.data;
  },

  resolve: async (caseId: number, resolutionNotes: string): Promise<ApiResponse<SupportCase>> => {
    const res = await axiosInstance.put(`/support/${caseId}/resolve`, { resolutionNotes });
    return res.data;
  },
};
