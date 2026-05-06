import axiosInstance from './axiosConfig';
import {
  ApiResponse, PagedResponse,
  RetentionPolicy, UpdateRetentionPolicyRequest, PurgeReport,
  DataSubjectRequest, CreateDsrRequest, ProcessDsrRequest,
  BreachAlert, ResolveBreachRequest, PrivacyDashboard,
} from '../types';

export const privacyApi = {

  // ── Dashboard ─────────────────────────────────────────────────────────────
  getDashboard: (): Promise<ApiResponse<PrivacyDashboard>> =>
    axiosInstance.get('/privacy/dashboard').then(r => r.data),

  // ── US16 AC1: Retention Policies ─────────────────────────────────────────
  getPolicies: (): Promise<ApiResponse<RetentionPolicy[]>> =>
    axiosInstance.get('/privacy/policies').then(r => r.data),

  updatePolicy: (id: number, data: UpdateRetentionPolicyRequest): Promise<ApiResponse<RetentionPolicy>> =>
    axiosInstance.put(`/privacy/policies/${id}`, data).then(r => r.data),

  runPurge: (dataType: string, dryRun: boolean): Promise<ApiResponse<PurgeReport>> =>
    axiosInstance.post(`/privacy/policies/${dataType}/purge`, null, { params: { dryRun } }).then(r => r.data),

  // ── US16 AC2: Data Subject Requests ──────────────────────────────────────
  getDsrs: (params?: { status?: string; type?: string; page?: number; size?: number }):
    Promise<ApiResponse<PagedResponse<DataSubjectRequest>>> =>
    axiosInstance.get('/privacy/dsr', { params }).then(r => r.data),

  getMyDsrs: (): Promise<ApiResponse<DataSubjectRequest[]>> =>
    axiosInstance.get('/privacy/dsr/my').then(r => r.data),

  getDsr: (id: number): Promise<ApiResponse<DataSubjectRequest>> =>
    axiosInstance.get(`/privacy/dsr/${id}`).then(r => r.data),

  createDsr: (data: CreateDsrRequest): Promise<ApiResponse<DataSubjectRequest>> =>
    axiosInstance.post('/privacy/dsr', data).then(r => r.data),

  processDsr: (id: number, data: ProcessDsrRequest): Promise<ApiResponse<DataSubjectRequest>> =>
    axiosInstance.put(`/privacy/dsr/${id}/process`, data).then(r => r.data),

  setLegalHold: (id: number, hold: boolean): Promise<ApiResponse<DataSubjectRequest>> =>
    axiosInstance.put(`/privacy/dsr/${id}/legal-hold`, null, { params: { hold } }).then(r => r.data),

  // ── US16 AC3: Breach Alerts ───────────────────────────────────────────────
  getBreaches: (): Promise<ApiResponse<BreachAlert[]>> =>
    axiosInstance.get('/privacy/breaches').then(r => r.data),

  resolveAlert: (id: number, data: ResolveBreachRequest): Promise<ApiResponse<BreachAlert>> =>
    axiosInstance.put(`/privacy/breaches/${id}/resolve`, data).then(r => r.data),

  triggerBreachCheck: (): Promise<ApiResponse<void>> =>
    axiosInstance.post('/privacy/breaches/check').then(r => r.data),
};
