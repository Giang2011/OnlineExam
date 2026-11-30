import { useState } from 'react';
import { Download, FileSpreadsheet, Upload } from 'lucide-react';
import { toast } from 'sonner';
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
import { questionsApi } from '@/features/questions/api';
import { readImportErrors, type QuestionImportError } from '@/features/questions/import-types';
import { useImportQuestions } from '@/features/questions/hooks/useQuestions';

interface QuestionImportDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}

export function QuestionImportDialog({ open, onOpenChange }: QuestionImportDialogProps) {
  return <ImportDialogBody key={open ? 'open' : 'closed'} open={open} onOpenChange={onOpenChange} />;
}

function ImportDialogBody({ open, onOpenChange }: QuestionImportDialogProps) {
  const [file, setFile] = useState<File | null>(null);
  const [errors, setErrors] = useState<QuestionImportError[]>([]);
  const [serverError, setServerError] = useState<string | null>(null);
  const [downloading, setDownloading] = useState(false);
  const importMutation = useImportQuestions();

  const downloadTemplate = async () => {
    setDownloading(true);
    try {
      const blob = await questionsApi.downloadImportTemplate();
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = 'mau-nhap-cau-hoi.xlsx';
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (error) {
      toast.error(getApiErrorMessage(error, 'Không tải được file mẫu.'));
    } finally {
      setDownloading(false);
    }
  };

  const submit = async () => {
    if (!file) return;
    setErrors([]);
    setServerError(null);
    try {
      await importMutation.mutateAsync(file);
      onOpenChange(false);
    } catch (error) {
      const details = readImportErrors(error);
      if (details.length > 0) {
        setErrors(details);
      } else {
        setServerError(getApiErrorMessage(error, 'Không nhập được câu hỏi.'));
      }
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-3xl">
        <DialogHeader>
          <DialogTitle>Nhập câu hỏi từ Excel</DialogTitle>
          <DialogDescription>
            Tải file mẫu, điền câu hỏi và đáp án vào hai sheet, sau đó chọn file để nhập.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-4">
          <Button type="button" variant="outline" disabled={downloading} onClick={() => void downloadTemplate()}>
            <Download className="size-4" aria-hidden="true" />
            {downloading ? 'Đang tải...' : 'Tải file mẫu Excel'}
          </Button>

          <div className="space-y-1.5">
            <label htmlFor="import-file" className="text-sm font-medium text-ink">
              Chọn file Excel (.xlsx)
            </label>
            <input
              id="import-file"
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

          {errors.length > 0 ? (
            <div className="max-h-64 overflow-y-auto rounded-md border border-pen/30">
              <table className="w-full text-sm">
                <thead className="bg-paper-sunken text-left text-slate">
                  <tr>
                    <th className="px-3 py-2">Dòng</th>
                    <th className="px-3 py-2">Sheet</th>
                    <th className="px-3 py-2">Trường</th>
                    <th className="px-3 py-2">Lỗi</th>
                  </tr>
                </thead>
                <tbody>
                  {errors.map((item, index) => (
                    <tr key={`${item.sheet}-${item.row}-${index}`} className="border-t border-rule">
                      <td className="px-3 py-2 tabular">{item.row}</td>
                      <td className="px-3 py-2">{item.sheet}</td>
                      <td className="px-3 py-2">{item.field}</td>
                      <td className="px-3 py-2 text-pen">{item.message}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : null}
        </div>

        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            Huỷ
          </Button>
          <Button type="button" disabled={!file || importMutation.isPending} onClick={() => void submit()}>
            <Upload className="size-4" aria-hidden="true" />
            {importMutation.isPending ? 'Đang nhập...' : 'Nhập câu hỏi'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
