import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../../../../app/theme/app_colors.dart';
import '../../../../app/theme/app_spacing.dart';
import '../../../../domain/models/sheet_alignment.dart';

/// Phép biến đổi từ toạ độ ảnh camera (đã xoay đúng hướng hiển thị) sang
/// toạ độ widget của preview khi preview dùng `BoxFit.cover`.
@immutable
class PreviewTransform {
  const PreviewTransform({required this.scale, required this.offsetX, required this.offsetY});

  factory PreviewTransform.fit({
    required Size imageSize,
    required Size widgetSize,
  }) {
    if (imageSize.width <= 0 || imageSize.height <= 0) {
      return const PreviewTransform(scale: 1, offsetX: 0, offsetY: 0);
    }
    final scale = math.max(
      widgetSize.width / imageSize.width,
      widgetSize.height / imageSize.height,
    );
    return PreviewTransform(
      scale: scale,
      offsetX: (widgetSize.width - imageSize.width * scale) / 2,
      offsetY: (widgetSize.height - imageSize.height * scale) / 2,
    );
  }

  final double scale;
  final double offsetX;
  final double offsetY;

  Offset apply(ImagePoint point) =>
      Offset(point.x * scale + offsetX, point.y * scale + offsetY);

  @override
  bool operator ==(Object other) =>
      other is PreviewTransform &&
      other.scale == scale &&
      other.offsetX == offsetX &&
      other.offsetY == offsetY;

  @override
  int get hashCode => Object.hash(scale, offsetX, offsetY);
}

/// Overlay khung ngắm phiếu OMR kèm trạng thái 4 marker.
class OmrGuideOverlay extends StatelessWidget {
  const OmrGuideOverlay({
    super.key,
    required this.alignment,
    required this.colors,
    required this.previewTransform,
  });

  final SheetAlignment alignment;
  final ExamColors colors;
  final PreviewTransform? previewTransform;

  @override
  Widget build(BuildContext context) {
    return IgnorePointer(
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Expanded(
              // Stack lấp đầy vùng preview: chấm marker dùng toạ độ của cả
              // vùng này, còn khung góc chỉ là hình ảnh hướng dẫn A4 bên trong.
              child: Stack(
                fit: StackFit.expand,
                children: [
                  if (previewTransform != null)
                    CustomPaint(
                      painter: _DetectedMarkersPainter(
                        alignment: alignment,
                        colors: colors,
                        previewTransform: previewTransform!,
                      ),
                    ),
                  Center(
                    child: AspectRatio(
                      // Khổ phiếu A4 dọc (850x1100 chuẩn của engine OMR).
                      aspectRatio: 850 / 1100,
                      child: CustomPaint(
                        painter: _CornerFramePainter(
                          detected: alignment.detectedCorners.toSet(),
                          colors: colors,
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: AppSpacing.lg),
            _StatusChip(alignment: alignment, colors: colors),
          ],
        ),
      ),
    );
  }
}

class _StatusChip extends StatelessWidget {
  const _StatusChip({required this.alignment, required this.colors});

  final SheetAlignment alignment;
  final ExamColors colors;

  @override
  Widget build(BuildContext context) {
    final (label, accent) = switch (alignment.status) {
      SheetAlignmentStatus.aligned => (
        'Đã đủ 4 marker — có thể chụp',
        colors.jade,
      ),
      SheetAlignmentStatus.missingMarkers => (
        'Thiếu marker: ${alignment.missingCorners.map((c) => c.label).join(', ')}',
        colors.pen,
      ),
      SheetAlignmentStatus.misplaced => (
        'Đặt lại phiếu: kiểm tra hướng và vị trí',
        colors.pen,
      ),
      SheetAlignmentStatus.tooSmall => (
        'Đưa camera lại gần phiếu hơn',
        colors.pen,
      ),
      SheetAlignmentStatus.checking => ('Đang tìm marker…', colors.slate),
    };

    return Container(
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.md,
        vertical: AppSpacing.sm,
      ),
      decoration: BoxDecoration(
        color: Colors.black.withValues(alpha: 0.55),
        borderRadius: BorderRadius.circular(AppRadius.pill),
        border: Border.all(color: accent.withValues(alpha: 0.7)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(
            alignment.canCapture ? Icons.check_circle_outline : Icons.crop_free,
            size: 16,
            color: accent,
          ),
          const SizedBox(width: AppSpacing.sm),
          Flexible(
            child: Text(
              label,
              style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                color: Colors.white,
                fontWeight: FontWeight.w600,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// Vẽ 4 góc khung ngắm A4: xanh khi marker tương ứng đã thấy, đỏ khi còn thiếu.
class _CornerFramePainter extends CustomPainter {
  const _CornerFramePainter({required this.detected, required this.colors});

  final Set<SheetCorner> detected;
  final ExamColors colors;

  static const double _armLength = 28;
  static const double _strokeWidth = 3;

  @override
  void paint(Canvas canvas, Size size) {
    final corners = [
      (SheetCorner.tl, Offset.zero, const Offset(1, 0), const Offset(0, 1)),
      (SheetCorner.tr, Offset(size.width, 0), const Offset(-1, 0), const Offset(0, 1)),
      (SheetCorner.bl, Offset(0, size.height), const Offset(1, 0), const Offset(0, -1)),
      (SheetCorner.br, Offset(size.width, size.height), const Offset(-1, 0), const Offset(0, -1)),
    ];

    for (final (corner, origin, horizontal, vertical) in corners) {
      final paint = Paint()
        ..color = detected.contains(corner) ? colors.jade : colors.pen
        ..strokeWidth = _strokeWidth
        ..strokeCap = StrokeCap.round
        ..style = PaintingStyle.stroke;
      canvas.drawLine(origin, origin + horizontal * _armLength, paint);
      canvas.drawLine(origin, origin + vertical * _armLength, paint);
    }
  }

  @override
  bool shouldRepaint(_CornerFramePainter oldDelegate) =>
      oldDelegate.detected.length != detected.length ||
      oldDelegate.colors != colors;
}

/// Vẽ chấm tại tâm mỗi marker đã đọc được, chiếu từ toạ độ ảnh camera.
class _DetectedMarkersPainter extends CustomPainter {
  const _DetectedMarkersPainter({
    required this.alignment,
    required this.colors,
    required this.previewTransform,
  });

  final SheetAlignment alignment;
  final ExamColors colors;
  final PreviewTransform previewTransform;

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()..color = colors.jade.withValues(alpha: 0.85);
    for (final center in alignment.markerCenters.values) {
      canvas.drawCircle(previewTransform.apply(center), 6, paint);
    }
  }

  @override
  bool shouldRepaint(_DetectedMarkersPainter oldDelegate) =>
      oldDelegate.alignment.markerCenters.length !=
          alignment.markerCenters.length ||
      oldDelegate.previewTransform != previewTransform ||
      oldDelegate.colors != colors;
}
