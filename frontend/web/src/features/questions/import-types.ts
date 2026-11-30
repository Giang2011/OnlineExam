export interface QuestionImportError {
  sheet: string;
  row: number;
  field: string;
  message: string;
}

export interface QuestionImportResult {
  createdQuestionCount: number;
  createdSubjectCount: number;
  createdChapterCount: number;
  errors: QuestionImportError[];
}

/** Đọc danh sách lỗi chi tiết từ body lỗi của API import. */
export function readImportErrors(error: unknown): QuestionImportError[] {
  if (!error || typeof error !== 'object' || !('body' in error)) return [];
  const body = (error as { body: unknown }).body;
  if (!body || typeof body !== 'object' || !('errors' in body)) return [];
  const errors = (body as { errors: unknown }).errors;
  if (!Array.isArray(errors)) return [];
  return errors.filter((item): item is QuestionImportError => {
    if (!item || typeof item !== 'object') return false;
    const value = item as Partial<QuestionImportError>;
    return typeof value.sheet === 'string'
      && typeof value.row === 'number'
      && typeof value.field === 'string'
      && typeof value.message === 'string';
  });
}
