import axiosInstance from './axiosConfig';
import {
  ApiResponse,
  ComplianceRecord,
  CreateMandatoryAssignmentRequest,
  MandatoryAssignment,
  NonComplianceSummary,
  PagedResponse,
} from '../types';

export const complianceApi = {
  getAssignments: async (): Promise<ApiResponse<MandatoryAssignment[]>> => {
    const res = await axiosInstance.get('/compliance/assignments');
    return res.data;
  },

  createAssignment: async (
    data: CreateMandatoryAssignmentRequest
  ): Promise<ApiResponse<MandatoryAssignment>> => {
    const res = await axiosInstance.post('/compliance/assignments', data);
    return res.data;
  },

  getDashboard: async (): Promise<ApiResponse<NonComplianceSummary>> => {
    const res = await axiosInstance.get('/compliance/dashboard');
    return res.data;
  },

  getRecords: async (params: {
    status?: string;
    orgUnit?: string;
    page?: number;
    size?: number;
  }): Promise<ApiResponse<PagedResponse<ComplianceRecord>>> => {
    const res = await axiosInstance.get('/compliance/records', { params });
    return res.data;
  },

  getMyTeam: async (status?: string): Promise<ApiResponse<ComplianceRecord[]>> => {
    const res = await axiosInstance.get('/compliance/my-team', { params: { status } });
    return res.data;
  },

  getMyCompliance: async (): Promise<ApiResponse<ComplianceRecord[]>> => {
    const res = await axiosInstance.get('/compliance/my');
    return res.data;
  },

  waive: async (statusId: number, note: string): Promise<ApiResponse<ComplianceRecord>> => {
    const res = await axiosInstance.put(`/compliance/records/${statusId}/waive`, { note });
    return res.data;
  },

  exportCompletionLog: async (orgUnit?: string): Promise<void> => {
    const res = await axiosInstance.get('/compliance/export/completion-log', {
      params: { orgUnit: orgUnit || undefined },
      responseType: 'blob',
    });
    const suffix = orgUnit ? `-${orgUnit.replace(/\s+/g, '_')}` : '';
    const url = URL.createObjectURL(new Blob([res.data], { type: 'text/csv' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `compliance-completion-log${suffix}-${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  },
};
