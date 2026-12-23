import 'package:material_ui/material_ui.dart';

import '../../../../app/theme/app_colors.dart';
import '../../../../app/theme/app_spacing.dart';
import '../../../core/network_image_view.dart';

/// Ảnh phiếu đã chấm (khoanh xanh/đỏ) từ `annotatedImagePath`.
///
/// Ảnh do engine OMR dựng sau khi đã căn chỉnh về trang chuẩn nên vòng khoanh
/// luôn khớp ô thí sinh đã tô. Ảnh chỉ khoanh những ô đã tô, không khoanh đáp án
/// đúng ở ô bị bỏ trống, nên không tiết lộ đáp án.
class AnnotatedSheetGallery extends StatelessWidget {
  const AnnotatedSheetGallery({super.key, required this.annotatedImagePath});

  /// Nhiều trang nối bằng dấu phẩy.
  final String? annotatedImagePath;

  List<String> get _paths => (annotatedImagePath ?? '')
      .split(',')
      .map((path) => path.trim())
      .where((path) => path.isNotEmpty)
      .toList(growable: false);

  @override
  Widget build(BuildContext context) {
    final paths = _paths;
    // Không có ảnh thì không dựng khung rỗng.
    if (paths.isEmpty) return const SizedBox.shrink();

    final theme = Theme.of(context);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('Phiếu đã chấm', style: theme.textTheme.titleMedium),
        const SizedBox(height: AppSpacing.sm),
        const _AnnotatedLegend(),
        const SizedBox(height: AppSpacing.md),
        if (paths.length == 1)
          _AnnotatedThumbnail(path: paths.first, label: 'Phiếu trả lời đã chấm')
        else
          Wrap(
            spacing: AppSpacing.sm,
            runSpacing: AppSpacing.sm,
            children: [
              for (final (index, path) in paths.indexed)
                _AnnotatedThumbnail(
                  path: path,
                  label: 'Phiếu trả lời đã chấm — trang ${index + 1}',
                ),
            ],
          ),
      ],
    );
  }
}

/// Ảnh thu nhỏ, bấm vào mở ảnh lớn.
class _AnnotatedThumbnail extends StatelessWidget {
  const _AnnotatedThumbnail({required this.path, required this.label});

  final String path;
  final String label;

  @override
  Widget build(BuildContext context) {
    final colors = context.examColors;

    return SizedBox(
      width: 150,
      child: Material(
        color: colors.paperElevated,
        borderRadius: BorderRadius.circular(AppRadius.md),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: () => _openFullImage(context),
          child: Container(
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(AppRadius.md),
              border: Border.all(color: colors.hairline),
            ),
            padding: const EdgeInsets.all(AppSpacing.xs),
            child: Semantics(
              button: true,
              label: label,
              child: NetworkImageView(imageUrl: path, height: 180),
            ),
          ),
        ),
      ),
    );
  }

  void _openFullImage(BuildContext context) {
    showDialog<void>(
      context: context,
      builder: (context) => _AnnotatedImageDialog(path: path, label: label),
    );
  }
}

class _AnnotatedImageDialog extends StatelessWidget {
  const _AnnotatedImageDialog({required this.path, required this.label});

  final String path;
  final String label;

  @override
  Widget build(BuildContext context) {
    final colors = context.examColors;

    return Dialog(
      insetPadding: const EdgeInsets.all(AppSpacing.lg),
      backgroundColor: colors.paperElevated,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 640),
        child: Padding(
          padding: const EdgeInsets.all(AppSpacing.lg),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(
                      label,
                      style: Theme.of(context).textTheme.titleSmall,
                    ),
                  ),
                  IconButton(
                    onPressed: () => Navigator.of(context).pop(),
                    icon: const Icon(Icons.close),
                    tooltip: 'Đóng',
                  ),
                ],
              ),
              const SizedBox(height: AppSpacing.sm),
              Flexible(
                child: InteractiveViewer(
                  maxScale: 5,
                  child: NetworkImageView(imageUrl: path),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Chú giải màu của ảnh khoanh.
class _AnnotatedLegend extends StatelessWidget {
  const _AnnotatedLegend();

  @override
  Widget build(BuildContext context) {
    final colors = context.examColors;

    return Wrap(
      spacing: AppSpacing.sm,
      runSpacing: AppSpacing.xs,
      children: [
        _LegendChip(color: colors.jade, label: 'Xanh: ô đã tô đúng'),
        _LegendChip(color: colors.pen, label: 'Đỏ: ô đã tô sai'),
        _LegendChip(color: colors.amber, label: 'Vàng: cần xem lại'),
      ],
    );
  }
}

class _LegendChip extends StatelessWidget {
  const _LegendChip({required this.color, required this.label});

  final Color color;
  final String label;

  @override
  Widget build(BuildContext context) {
    final colors = context.examColors;

    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.sm,
        vertical: AppSpacing.xs,
      ),
      decoration: BoxDecoration(
        color: colors.paperElevated,
        borderRadius: BorderRadius.circular(AppRadius.sm),
        border: Border.all(color: colors.hairline),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 10,
            height: 10,
            decoration: BoxDecoration(color: color, shape: BoxShape.circle),
          ),
          const SizedBox(width: AppSpacing.xs),
          Text(label, style: Theme.of(context).textTheme.labelSmall),
        ],
      ),
    );
  }
}
