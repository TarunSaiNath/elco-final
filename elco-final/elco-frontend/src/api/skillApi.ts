import axiosInstance from './axiosConfig';
import { ApiResponse, Skill, SkillGap } from '../types';

export const skillApi = {
  getAll: async (): Promise<ApiResponse<Skill[]>> => {
    const res = await axiosInstance.get('/skills');
    return res.data;
  },

  getMySkills: async (): Promise<ApiResponse<Skill[]>> => {
    const res = await axiosInstance.get('/skills/my');
    return res.data;
  },

  addMySkill: async (skillId: number, proficiencyLevel: string): Promise<ApiResponse<Skill>> => {
    const res = await axiosInstance.post('/skills/my', { skillId, proficiencyLevel });
    return res.data;
  },

  getMyGap: async (): Promise<ApiResponse<SkillGap>> => {
    const res = await axiosInstance.get('/skills/gap');
    return res.data;
  },

  getUserGap: async (userId: number): Promise<ApiResponse<SkillGap>> => {
    const res = await axiosInstance.get(`/skills/gap/user/${userId}`);
    return res.data;
  },
};
