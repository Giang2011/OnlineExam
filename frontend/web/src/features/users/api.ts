import { api, apiDownload, apiRequest } from '@/shared/lib/api-client';
import type {
  CreateStudentRequest,
  CreateTeacherRequest,
  CreatedStudent,
  UpdateUserRequest,
  User,
} from '@/features/users/types';

export interface StudentImportCounts {
  createdCount: number;
  skippedCount: number;
  filename: string;
}

export const usersApi = {
  list: () => api.get<User[]>('/users'),

  detail: (id: number) => api.get<User>(`/users/${id}`),

  createStudent: (payload: CreateStudentRequest) =>
    api.post<CreatedStudent>('/users/students', payload),

  downloadStudentImportTemplate: () => apiDownload('/users/students/import-template'),

  /** Tải file nhị phân kèm header số lượng nên dùng responseType: 'blob' thay vì api.post. */
  importStudents: async (file: File, readCounts: (response: Response) => StudentImportCounts) => {
    const form = new FormData();
    form.append('file', file);
    let counts: StudentImportCounts | undefined;
    const blob = await apiRequest<Blob>('/users/students/import', {
      method: 'POST',
      body: form,
      responseType: 'blob',
      onResponse: (response) => {
        counts = readCounts(response);
      },
    });
    return { blob, counts: counts ?? { createdCount: 0, skippedCount: 0, filename: '' } };
  },

  createTeacher: (payload: CreateTeacherRequest) =>
    api.post<User>('/users/teachers', payload),

  /** Partial update — chỉ gửi field muốn đổi. Backend chỉ cho sửa user role TEACHER. */
  update: (id: number, payload: UpdateUserRequest) => api.put<User>(`/users/${id}`, payload),

  remove: (id: number) => api.delete<void>(`/users/${id}`),
};
