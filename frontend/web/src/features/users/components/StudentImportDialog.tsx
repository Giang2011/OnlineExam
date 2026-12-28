import { useState } from 'react';
import { Download, FileSpreadsheet, Upload } from 'lucide-react';
import { Button } from '@/lib/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/lib/ui/dialog';
import { getApiErrorMessage } from '@/shared/lib/error-handler';
import { usersApi } from '@/features/users/api';
import { useImportStudents } from '@/features/users/hooks/useUsers';

const TEMPLATE_FILENAME = 'mau-nhap-hoc-sinh.xlsx';

interface StudentImportDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}

export function StudentImportDialog({ open, onOpenChange }: StudentImportDialogProps) {
  return <ImportDialogBody key={open ? 'open' : 'closed'} open={open} onOpenChange={onOpenChange} />;
}

function ImportDialogBody({ open, onOpenChange }: StudentImportDialogProps) {
  const [file, setFile] = useState<File | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);
  const [downloading, setDownloading] = useState(false);
  const importMutation = useImportStudents();

  const downloadBlob = (blob: Blob, filename: string) => {
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  };

  const downloadTemplate = async () => {
    setDownloading(true);
    try {
      const blob = await usersApi.downloadStudentImportTemplate();
      downloadBlob(blob, TEMPLATE_FILENAME);
    } catch (error) {
      setServerError(getApiErrorMessage(error, 'Không tải được file mẫu.'));
    } finally {
      setDownloading(false);
    }
  };

  const submit = async () => {
    if (!file) return;
    setServerError(null);
    try {
      const { blob, counts } = await importMutation.mutateAsync(file);
      downloadBlob(blob, counts.filename);
      onOpenChange(false);
    } catch (error) {
      setServerError(getApiErrorMessage(error, 'Không nhập được danh sách học sinh.'));
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>Nhập nhiều học sinh từ Excel</DialogTitle>
          <DialogDescription>
            Điền họ tên và MSSV vào file mẫu. Hệ thống tự tạo tài khoản, mật khẩu và xuất file kết quả
            để giáo viên phát cho học sinh. Dòng thiếu thông tin hoặc trùng MSSV sẽ được bỏ qua và
            liệt kê trong sheet báo cáo.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-4">
          <Button type="button" variant="outline" disabled={downloading} onClick={() => void downloadTemplate()}>
            <Download className="size-4" aria-hidden="true" />
            {downloading ? 'Đang tải...' : 'Tải file mẫu Excel'}
          </Button>

          <div className="space-y-1.5">
            <label htmlFor="student-import-file" className="text-sm font-medium text-ink">
              Chọn file Excel (.xlsx)
            </label>
            <input
              id="student-import-file"
              type="file"
              accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
              className="block w-full text-sm text-slate file:mr-3 file:rounded-md file:border-0 file:bg-chalk file:px-3 file:py-1.5 file:text-white"
              onChange={(event) => setFile(event.target.files?.[0] ?? null)}
            />
            {file ? (
              <p className="flex items-center gap-1.5 text-xs text-slate">
                <FileSpreadsheet className="size-3.5" aria-hidden="true" />
                {file.name}
              </p>
            ) : null}
          </div>

          {serverError ? (
            <p className="rounded-md border border-pen/30 bg-pen-wash px-3 py-2 text-sm text-pen" role="alert">
              {serverError}
            </p>
          ) : null}
        </div>

        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            Huỷ
          </Button>
          <Button type="button" disabled={!file || importMutation.isPending} onClick={() => void submit()}>
            <Upload className="size-4" aria-hidden="true" />
            {importMutation.isPending ? 'Đang nhập...' : 'Tạo tài khoản'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
