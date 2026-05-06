import axiosInstance from './axiosConfig';
import { ApiResponse, LoginRequest, LoginResponse } from '../types';

export const authApi = {
  login: async (data: LoginRequest): Promise<ApiResponse<LoginResponse>> => {
    const res = await axiosInstance.post('/auth/login', data);
    return res.data;
  },

  register: async (data: {
    username: string; email: string; password: string;
    firstName: string; lastName: string; department?: string; jobTitle?: string;
  }): Promise<ApiResponse<string>> => {
    const res = await axiosInstance.post('/auth/register', data);
    return res.data;
  },

  getMe: async (): Promise<ApiResponse<any>> => {
    const res = await axiosInstance.get('/auth/me');
    return res.data;
  },
};
