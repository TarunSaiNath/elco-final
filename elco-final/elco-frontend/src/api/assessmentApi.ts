import axiosInstance from './axiosConfig';
import { ApiResponse, PagedResponse } from '../types';
import {
  Quiz, CreateQuizRequest, Question, CreateQuestionRequest,
  QuizAttempt, SubmitAttemptRequest, IdentityConfirmRequest,
  ProctoringIncident, FlagIncidentRequest, ResolveIncidentRequest,
  InvalidateAttemptRequest, AssessmentSummary,
} from '../types';

export const assessmentApi = {
  // Summary
  getSummary: (): Promise<ApiResponse<AssessmentSummary>> =>
    axiosInstance.get('/assessments/summary').then(r => r.data),

  // Quizzes
  getQuizzesByCourse: (courseId: number): Promise<ApiResponse<Quiz[]>> =>
    axiosInstance.get(`/assessments/quizzes/course/${courseId}`).then(r => r.data),

  getQuiz: (quizId: number): Promise<ApiResponse<Quiz>> =>
    axiosInstance.get(`/assessments/quizzes/${quizId}`).then(r => r.data),

  createQuiz: (data: CreateQuizRequest): Promise<ApiResponse<Quiz>> =>
    axiosInstance.post('/assessments/quizzes', data).then(r => r.data),

  updateQuiz: (quizId: number, data: CreateQuizRequest): Promise<ApiResponse<Quiz>> =>
    axiosInstance.put(`/assessments/quizzes/${quizId}`, data).then(r => r.data),

  deleteQuiz: (quizId: number): Promise<ApiResponse<void>> =>
    axiosInstance.delete(`/assessments/quizzes/${quizId}`).then(r => r.data),

  // Questions
  getQuestions: (quizId: number): Promise<ApiResponse<Question[]>> =>
    axiosInstance.get(`/assessments/quizzes/${quizId}/questions`).then(r => r.data),

  addQuestion: (quizId: number, data: CreateQuestionRequest): Promise<ApiResponse<Question>> =>
    axiosInstance.post(`/assessments/quizzes/${quizId}/questions`, data).then(r => r.data),

  deleteQuestion: (questionId: number): Promise<ApiResponse<void>> =>
    axiosInstance.delete(`/assessments/questions/${questionId}`).then(r => r.data),

  // Attempts
  startAttempt: (quizId: number): Promise<ApiResponse<QuizAttempt>> =>
    axiosInstance.post(`/assessments/quizzes/${quizId}/start`).then(r => r.data),

  startProctoredAttempt: (quizId: number, data: IdentityConfirmRequest): Promise<ApiResponse<QuizAttempt>> =>
    axiosInstance.post(`/assessments/quizzes/${quizId}/start-proctored`, data).then(r => r.data),

  submitAttempt: (attemptId: number, data: SubmitAttemptRequest): Promise<ApiResponse<QuizAttempt>> =>
    axiosInstance.post(`/assessments/attempts/${attemptId}/submit`, data).then(r => r.data),

  getAttempt: (attemptId: number): Promise<ApiResponse<QuizAttempt>> =>
    axiosInstance.get(`/assessments/attempts/${attemptId}`).then(r => r.data),

  verifyIntegrity: (attemptId: number): Promise<ApiResponse<boolean>> =>
    axiosInstance.get(`/assessments/attempts/${attemptId}/verify`).then(r => r.data),

  getAttemptsByQuiz: (quizId: number, page = 0, size = 20): Promise<ApiResponse<PagedResponse<QuizAttempt>>> =>
    axiosInstance.get(`/assessments/quizzes/${quizId}/attempts`, { params: { page, size } }).then(r => r.data),

  getMyAttempts: (page = 0, size = 20): Promise<ApiResponse<PagedResponse<QuizAttempt>>> =>
    axiosInstance.get('/assessments/my-attempts', { params: { page, size } }).then(r => r.data),

  invalidateAttempt: (attemptId: number, data: InvalidateAttemptRequest): Promise<ApiResponse<QuizAttempt>> =>
    axiosInstance.put(`/assessments/attempts/${attemptId}/invalidate`, data).then(r => r.data),

  // Incidents
  flagIncident: (data: FlagIncidentRequest): Promise<ApiResponse<ProctoringIncident>> =>
    axiosInstance.post('/assessments/incidents', data).then(r => r.data),

  getOpenIncidents: (page = 0, size = 20): Promise<ApiResponse<PagedResponse<ProctoringIncident>>> =>
    axiosInstance.get('/assessments/incidents', { params: { page, size } }).then(r => r.data),

  getIncidentsForAttempt: (attemptId: number): Promise<ApiResponse<ProctoringIncident[]>> =>
    axiosInstance.get(`/assessments/attempts/${attemptId}/incidents`).then(r => r.data),

  resolveIncident: (incidentId: number, data: ResolveIncidentRequest): Promise<ApiResponse<ProctoringIncident>> =>
    axiosInstance.put(`/assessments/incidents/${incidentId}/resolve`, data).then(r => r.data),
};
