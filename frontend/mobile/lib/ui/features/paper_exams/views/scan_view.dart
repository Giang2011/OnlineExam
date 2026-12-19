import 'dart:io';

import 'package:camera/camera.dart';
import 'package:material_ui/material_ui.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';

import '../../../../app/theme/app_colors.dart';
import '../../../../app/theme/app_spacing.dart';
import '../../../../app/theme/app_typography.dart';
import '../../../../data/repositories/paper_exam_repository.dart';
import '../../../../data/services/connectivity_service.dart';
import '../../../../domain/models/paper_exam.dart';
import '../../../core/dialogs.dart';
import '../../../core/page_header.dart';
import '../../../core/state_views.dart';
import '../view_models/scan_view_model.dart';
import 'annotated_sheet_gallery.dart';

/// Quét phiếu trả lời OMR bằng camera.
class ScanView extends StatefulWidget {
  const ScanView({super.key, required this.paperExamId});

  final int paperExamId;

  @override
  State<ScanView> createState() => _ScanViewState();
}

class _ScanViewState extends State<ScanView> {
  late final ScanViewModel _viewModel;

  @override
  void initState() {
    super.initState();
    _viewModel = ScanViewModel(
      repository: context.read<PaperExamRepository>(),
      paperExamId: widget.paperExamId,
    );
    _viewModel.init();
  }

  @override
  void dispose() {
    _viewModel.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.examColors;

    return Scaffold(
      appBar: AppBar(title: const Text('Quét phiếu OMR')),
      body: ListenableBuilder(
        listenable: _viewModel,
        builder: (context, _) {
          if (_viewModel.status == ScanViewStatus.done &&
              _viewModel.result != null) {
            return _ScanResultView(result: _viewModel.result!);
          }

          return Column(
            children: [
              Expanded(child: _buildCameraPreview(colors)),
              _buildBottomPanel(colors),
            ],
          );
        },
      ),
      backgroundColor: colors.paper,
    );
  }

  Widget _buildCameraPreview(ExamColors colors) {
    if (_viewModel.errorMessage != null &&
        !_viewModel.isCameraReady) {
      return ErrorView(
        message: _viewModel.errorMessage!,
        onRetry: _viewModel.init,
      );
    }

    final controller = _viewModel.cameraController;
    if (controller == null || !controller.value.isInitialized) {
      return const LoadingView(message: 'Đang khởi động camera…');
    }

    return LayoutBuilder(
      builder: (context, constraints) {
        final previewSize = controller.value.previewSize;
        // Camera trả kích thước theo cảm biến (xoay) — cần đảo chiều để khớp.
        if (previewSize == null) return const SizedBox.shrink();

        return Stack(
          fit: StackFit.expand,
          children: [
            Center(
              child: ClipRect(
                child: OverflowBox(
                  alignment: Alignment.center,
                  child: FittedBox(
                    fit: BoxFit.cover,
                    child: SizedBox(
                      width: previewSize.height,
                      height: previewSize.width,
                      child: CameraPreview(controller),
                    ),
                  ),
                ),
              ),
            ),
            // Khung ngắm hướng dẫn — chưa detect marker thật, chỉ giúp
            // người dùng đặt phiếu đúng vùng trước khi chụp.
            _OmrGuideOverlay(color: colors.chalk),
          ],
        );
      },
    );
  }

  Widget _buildBottomPanel(ExamColors colors) {
    final theme = Theme.of(context);

    return Container(
      decoration: BoxDecoration(
        color: colors.paperElevated,
        border: Border(top: BorderSide(color: colors.hairline)),
      ),
      padding: const EdgeInsets.all(AppSpacing.lg),
      child: SafeArea(
        top: false,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Row(
              children: [
                Expanded(
                  child: Text(
                    'Đã thu ${_viewModel.pageCount} trang',
                    style: theme.textTheme.titleSmall,
                  ),
                ),
                if (_viewModel.pageCount > 0)
                  TextButton(
                    onPressed: _viewModel.removeLastImage,
                    child: const Text('Xoá trang cuối'),
                  ),
              ],
            ),
            if (_viewModel.capturedImages.isNotEmpty) ...[
              const SizedBox(height: AppSpacing.sm),
              SizedBox(
                height: 64,
                child: ListView.separated(
                  scrollDirection: Axis.horizontal,
                  itemCount: _viewModel.capturedImages.length,
                  separatorBuilder: (_, _) =>
                      const SizedBox(width: AppSpacing.sm),
                  itemBuilder: (context, index) {
                    final file = File(_viewModel.capturedImages[index].path);
                    return ClipRRect(
                      borderRadius: BorderRadius.circular(AppRadius.sm),
                      child: Image.file(
                        file,
                        width: 52,
                        height: 64,
                        fit: BoxFit.cover,
                        errorBuilder: (_, _, _) => const SizedBox(
                          width: 52,
                          height: 64,
                        ),
                      ),
                    );
                  },
                ),
              ),
            ],
            if (_viewModel.errorMessage != null) ...[
              const SizedBox(height: AppSpacing.sm),
              Text(
                _viewModel.errorMessage!,
                style: theme.textTheme.bodySmall?.copyWith(color: colors.pen),
              ),
            ],
            const SizedBox(height: AppSpacing.md),
            ListenableBuilder(
              listenable: context.read<ConnectivityService>(),
              builder: (context, _) {
                final isOnline = context.read<ConnectivityService>().isOnline;
                if (isOnline) return const SizedBox.shrink();

                return Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: AppSpacing.md,
                    vertical: AppSpacing.sm,
                  ),
                  decoration: BoxDecoration(
                    color: colors.pen.withValues(alpha: 0.08),
                    borderRadius: BorderRadius.circular(AppRadius.sm),
                    border: Border.all(color: colors.pen.withValues(alpha: 0.4)),
                  ),
                  child: Row(
                    children: [
                      Icon(Icons.cloud_off, size: 16, color: colors.pen),
                      const SizedBox(width: AppSpacing.sm),
                      Expanded(
                        child: Text(
                          'Mất mạng — không thể gửi phiếu chấm lúc này.',
                          style: theme.textTheme.bodySmall?.copyWith(
                            color: colors.pen,
                          ),
                        ),
                      ),
                    ],
                  ),
                );
              },
            ),
            const SizedBox(height: AppSpacing.lg),
            Row(
              children: [
                Expanded(
                  child: OutlinedButton.icon(
                    onPressed: _viewModel.status == ScanViewStatus.uploading
                        ? null
                        : _viewModel.capture,
                    icon: const Icon(Icons.camera_alt_outlined),
                    label: const Text('Chụp trang'),
                  ),
                ),
                const SizedBox(width: AppSpacing.sm),
                Expanded(
                  child: OutlinedButton.icon(
                    onPressed: _viewModel.status == ScanViewStatus.uploading
                        ? null
                        : _viewModel.pickImagesFromGallery,
                    icon: const Icon(Icons.photo_library_outlined),
                    label: const Text('Chọn ảnh'),
                  ),
                ),
              ],
            ),
            const SizedBox(height: AppSpacing.sm),
            Row(
              children: [
                Expanded(
                  child: FilledButton.icon(
                    onPressed: _viewModel.pageCount == 0 ||
                            _viewModel.status == ScanViewStatus.uploading
                        ? null
                        : _handleSubmit,
                    icon: _viewModel.status == ScanViewStatus.uploading
                        ? const SizedBox(
                            width: 18,
                            height: 18,
                            child: CircularProgressIndicator(
                              strokeWidth: 2,
                              color: Colors.white,
                            ),
                          )
                        : const Icon(Icons.cloud_upload_outlined),
                    label: const Text('Gửi chấm'),
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _handleSubmit() async {
    final confirmed = await showConfirmDialog(
      context,
      title: 'Gửi phiếu chấm?',
      message:
          'Đã thu ${_viewModel.pageCount} trang. Hệ thống sẽ chấm và trả về kết quả từng câu.',
      confirmLabel: 'Gửi',
    );
    if (!confirmed) return;

    await _viewModel.submit();
  }
}

class _ScanResultView extends StatelessWidget {
  const _ScanResultView({required this.result});

  final ScanResult result;

  @override
  Widget build(BuildContext context) {
    final colors = context.examColors;
    final theme = Theme.of(context);

    final statusColor = result.status == ScanStatus.success
        ? colors.jade
        : colors.pen;

    return ListView(
      padding: const EdgeInsets.all(AppSpacing.lg),
      children: [
        PageHeader(
          title: 'Kết quả quét',
          description: result.studentId ?? 'Phiếu #${result.id}',
        ),
        AppCard(
          child: Column(
            children: [
              StatusBadge(label: result.status.label, color: statusColor),
              const SizedBox(height: AppSpacing.lg),
              Row(
                children: [
                  Expanded(
                    child: _Stat(label: 'Đúng', value: '${result.totalCorrect}'),
                  ),
                  Expanded(
                    child: _Stat(label: 'Sai', value: '${result.totalWrong}'),
                  ),
                  Expanded(
                    child: _Stat(label: 'Bỏ trống', value: '${result.totalEmpty}'),
                  ),
                  Expanded(
                    child: _Stat(
                      label: 'Cần kiểm tra',
                      value: '${result.totalNeedsReview}',
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
        const SizedBox(height: AppSpacing.lg),
        AnnotatedSheetGallery(annotatedImagePath: result.annotatedImagePath),
        if (result.errors.isNotEmpty) ...[
          const SizedBox(height: AppSpacing.lg),
          AppCard(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Lỗi', style: theme.textTheme.titleSmall),
                const SizedBox(height: AppSpacing.sm),
                for (final error in result.errors)
                  Padding(
                    padding: const EdgeInsets.only(bottom: AppSpacing.xs),
                    child: Text(
                      '• $error',
                      style: theme.textTheme.bodySmall?.copyWith(
                        color: colors.pen,
                      ),
                    ),
                  ),
              ],
            ),
          ),
        ],
        const SizedBox(height: AppSpacing.xl),
        Text(
          'Chi tiết từng câu',
          style: theme.textTheme.titleMedium,
        ),
        const SizedBox(height: AppSpacing.md),
        for (final question in result.questionResults)
          Padding(
            padding: const EdgeInsets.only(bottom: AppSpacing.sm),
            child: AppCard(
              padding: const EdgeInsets.all(AppSpacing.md),
              child: Row(
                children: [
                  SizedBox(
                    width: 44,
                    child: Text(
                      'Câu ${question.questionIndex}',
                      style: theme.textTheme.labelMedium,
                    ),
                  ),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          question.selectedOptions.isEmpty
                              ? 'Không tô ô nào'
                              : 'Đã tô: ${question.selectedOptions.join(', ')}',
                          style: theme.textTheme.bodyMedium,
                        ),
                        Text(
                          'Đáp án: ${question.correctOptions.join(', ')}',
                          style: theme.textTheme.bodySmall,
                        ),
                      ],
                    ),
                  ),
                  StatusBadge(
                    label: question.status.label,
                    color: switch (question.status) {
                      QuestionScanStatus.correct => colors.jade,
                      QuestionScanStatus.wrong => colors.pen,
                      QuestionScanStatus.empty => colors.slate,
                      _ => colors.pen,
                    },
                  ),
                ],
              ),
            ),
          ),
        const SizedBox(height: AppSpacing.xl),
        FilledButton(
          onPressed: () =>
              context.go('/paper-exams/scan-results/${result.id}'),
          child: const Text('Xem chi tiết kết quả'),
        ),
        const SizedBox(height: AppSpacing.sm),
        OutlinedButton(
          onPressed: () => context.go('/paper-exams'),
          child: const Text('Về danh sách đề giấy'),
        ),
      ],
    );
  }
}

class _Stat extends StatelessWidget {
  const _Stat({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Text(
          value,
          style: AppTypography.numeric(
            20,
            context.examColors.ink,
            weight: FontWeight.w700,
          ),
        ),
        const SizedBox(height: AppSpacing.xs),
        Text(label, style: Theme.of(context).textTheme.labelSmall),
      ],
    );
  }
}

/// Khung ngắm hướng dẫn đặt phiếu OMR trong vùng camera.
///
/// Đây chỉ là overlay hướng dẫn (chưa detect ArUco marker thật trên máy):
/// 4 góc khung + chữ nhắc, để người dùng canh phiếu trước khi bấm chụp.
class _OmrGuideOverlay extends StatelessWidget {
  const _OmrGuideOverlay({required this.color});

  final Color color;

  @override
  Widget build(BuildContext context) {
    return IgnorePointer(
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Expanded(
              child: Center(
                child: AspectRatio(
                  // Khổ phiếu A4 dọc (850x1100 chuẩn của engine OMR).
                  aspectRatio: 850 / 1100,
                  child: CustomPaint(
                    painter: _CornerFramePainter(color: color),
                  ),
                ),
              ),
            ),
            const SizedBox(height: AppSpacing.lg),
            Container(
              padding: const EdgeInsets.symmetric(
                horizontal: AppSpacing.md,
                vertical: AppSpacing.sm,
              ),
              decoration: BoxDecoration(
                color: Colors.black.withValues(alpha: 0.55),
                borderRadius: BorderRadius.circular(AppRadius.pill),
              ),
              child: Text(
                'Đặt phiếu vào khung',
                style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                  color: Colors.white,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// Vẽ 4 góc khung ngắm (kiểu viewfinder), không vẽ cạnh để camera vẫn nhìn rõ.
class _CornerFramePainter extends CustomPainter {
  const _CornerFramePainter({required this.color});

  final Color color;

  static const double _armLength = 28;
  static const double _strokeWidth = 3;

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()
      ..color = color
      ..strokeWidth = _strokeWidth
      ..strokeCap = StrokeCap.round
      ..style = PaintingStyle.stroke;

    final corners = [
      (Offset.zero, const Offset(1, 0), const Offset(0, 1)),
      (Offset(size.width, 0), const Offset(-1, 0), const Offset(0, 1)),
      (Offset(0, size.height), const Offset(1, 0), const Offset(0, -1)),
      (Offset(size.width, size.height), const Offset(-1, 0), const Offset(0, -1)),
    ];

    for (final (origin, horizontal, vertical) in corners) {
      canvas.drawLine(origin, origin + horizontal * _armLength, paint);
      canvas.drawLine(origin, origin + vertical * _armLength, paint);
    }
  }

  @override
  bool shouldRepaint(_CornerFramePainter oldDelegate) =>
      oldDelegate.color != color;
}

