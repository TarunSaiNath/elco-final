import axiosInstance from './axiosConfig';
import { ApiResponse, TeamSkillsDashboard, FilterOptions } from '../types';

export const teamSkillsApi = {
  getDashboard: (
    params?: { location?: string; project?: string; tenureBand?: string }
  ): Promise<ApiResponse<TeamSkillsDashboard>> =>
    axiosInstance.get('/team-skills/dashboard', { params }).then(r => r.data),

  getDashboardForManager: (
    managerId: number,
    params?: { location?: string; project?: string; tenureBand?: string }
  ): Promise<ApiResponse<TeamSkillsDashboard>> =>
    axiosInstance.get(`/team-skills/dashboard/manager/${managerId}`, { params }).then(r => r.data),

  getFilterOptions: (): Promise<ApiResponse<FilterOptions>> =>
    axiosInstance.get('/team-skills/filters').then(r => r.data),
};
