import axiosInstance from './axiosConfig';
import { ApiResponse, SupportCase } from '../types';
import {
  AccessibilitySummary, WcagCheckResult, RunWcagCheckRequest,
  AlternativeFormat, AddAlternativeFormatRequest, AccessibilityCaseRequest,
} from '../types';

export const accessibilityApi = {
  // Summary
  getSummary: (): Promise<ApiResponse<AccessibilitySummary>> =>
    axiosInstance.get('/accessibility/summary').then(r => r.data),

  // WCAG checks
  getAllChecks: (): Promise<ApiResponse<WcagCheckResult[]>> =>
    axiosInstance.get('/accessibility/wcag').then(r => r.data),

  getNonCompliant: (): Promise<ApiResponse<WcagCheckResult[]>> =>
    axiosInstance.get('/accessibility/wcag/non-compliant').then(r => r.data),

  getCourseCheck: (courseId: number): Promise<ApiResponse<WcagCheckResult>> =>
    axiosInstance.get(`/accessibility/wcag/course/${courseId}`).then(r => r.data),

  runCheck: (courseId: number, data: RunWcagCheckRequest): Promise<ApiResponse<WcagCheckResult>> =>
    axiosInstance.post(`/accessibility/wcag/course/${courseId}`, data).then(r => r.data),

  // Alternative formats
  getFormats: (courseId: number): Promise<ApiResponse<AlternativeFormat[]>> =>
    axiosInstance.get(`/accessibility/formats/course/${courseId}`).then(r => r.data),

  getAllFormats: (courseId: number): Promise<ApiResponse<AlternativeFormat[]>> =>
    axiosInstance.get(`/accessibility/formats/course/${courseId}/all`).then(r => r.data),

  addFormat: (courseId: number, data: AddAlternativeFormatRequest): Promise<ApiResponse<AlternativeFormat>> =>
    axiosInstance.post(`/accessibility/formats/course/${courseId}`, data).then(r => r.data),

  updateFormat: (formatId: number, data: AddAlternativeFormatRequest): Promise<ApiResponse<AlternativeFormat>> =>
    axiosInstance.put(`/accessibility/formats/${formatId}`, data).then(r => r.data),

  deleteFormat: (formatId: number): Promise<ApiResponse<void>> =>
    axiosInstance.delete(`/accessibility/formats/${formatId}`).then(r => r.data),

  // Accessibility support cases
  createCase: (data: AccessibilityCaseRequest): Promise<ApiResponse<SupportCase>> =>
    axiosInstance.post('/accessibility/support', data).then(r => r.data),
};
