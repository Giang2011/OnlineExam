import 'dart:math' as math;

import '../models/sheet_alignment.dart';

/// Ngưỡng chấp nhận khi đánh giá hình học phiếu. Gom một chỗ để chỉnh và test.
abstract final class SheetAlignmentTolerance {
  /// Sai lệch tối đa của tỉ lệ khung marker so với tỉ lệ chuẩn (nghiêng/lệch).
  static const double aspect = 0.20;

  /// Cạnh ngắn nhất của khung marker phải chiếm ít nhất ngần này cạnh ngắn
  /// của frame, nếu không phiếu nằm quá xa.
  static const double minSideFraction = 0.35;
}

/// Kích thước trang chuẩn và marker của phiếu OMR (trùng `SheetScanner`).
abstract final class OmrSheetGeometry {
  static const double pageWidth = 850;
  static const double pageHeight = 1100;
  static const double markerSize = 80;
  static const double markerMargin = 30;

  /// Tỉ lệ rộng/cao của quad nối tâm 4 marker trên phiếu chuẩn.
  static const double markerQuadAspect =
      (pageWidth - 2 * markerMargin - markerSize) /
      (pageHeight - 2 * markerMargin - markerSize);
}

/// Đánh giá 4 marker ArUco đã đọc được trong một frame camera.
///
/// Hàm thuần: cùng input luôn cho cùng output, không phụ thuộc Flutter.
class SheetAlignmentEvaluator {
  const SheetAlignmentEvaluator();

  SheetAlignment evaluate({
    required List<DetectedMarker> markers,
    required double frameWidth,
    required double frameHeight,
  }) {
    final ids = markers.map((m) => m.id).toList(growable: false);
    if (ids.toSet().length != ids.length) {
      // Một id xuất hiện hai lần: hai phiếu chồng nhau hoặc marker bị đọc nhầm.
      return const SheetAlignment(status: SheetAlignmentStatus.misplaced);
    }

    final centers = <SheetCorner, ImagePoint>{};
    for (final marker in markers) {
      final corner = markerIdToCorner[marker.id];
      if (corner != null) centers[corner] = marker.center;
    }

    final missing = cornerOrder
        .where((corner) => !centers.containsKey(corner))
        .toList(growable: false);
    final detected = cornerOrder
        .where(centers.containsKey)
        .toList(growable: false);

    if (missing.isNotEmpty) {
      return SheetAlignment(
        status: SheetAlignmentStatus.missingMarkers,
        detectedCorners: detected,
        missingCorners: missing,
        markerCenters: centers,
      );
    }

    final quad = [for (final corner in cornerOrder) centers[corner]!];

    if (!_isConvexClockwise(quad)) {
      return SheetAlignment(
        status: SheetAlignmentStatus.misplaced,
        detectedCorners: detected,
        markerCenters: centers,
      );
    }

    final width =
        (_distance(quad[0], quad[1]) + _distance(quad[3], quad[2])) / 2;
    final height =
        (_distance(quad[1], quad[2]) + _distance(quad[0], quad[3])) / 2;

    final aspectDeviation =
        (width / height - OmrSheetGeometry.markerQuadAspect).abs() /
        OmrSheetGeometry.markerQuadAspect;
    if (aspectDeviation > SheetAlignmentTolerance.aspect) {
      return SheetAlignment(
        status: SheetAlignmentStatus.misplaced,
        detectedCorners: detected,
        markerCenters: centers,
      );
    }

    final shortestFrameSide = math.min(frameWidth, frameHeight);
    if (math.min(width, height) <
        shortestFrameSide * SheetAlignmentTolerance.minSideFraction) {
      return SheetAlignment(
        status: SheetAlignmentStatus.tooSmall,
        detectedCorners: detected,
        markerCenters: centers,
      );
    }

    return SheetAlignment(
      status: SheetAlignmentStatus.aligned,
      detectedCorners: detected,
      markerCenters: centers,
    );
  }

  /// Quad lồi và cùng chiều kim đồng hồ (hệ toạ độ ảnh, y hướng xuống).
  ///
  /// Phiếu bị lật qua gương sẽ đảo chiều → cross product âm.
  static bool _isConvexClockwise(List<ImagePoint> quad) {
    for (var i = 0; i < quad.length; i++) {
      final a = quad[i];
      final b = quad[(i + 1) % quad.length];
      final c = quad[(i + 2) % quad.length];
      final cross =
          (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x);
      if (cross <= 0) return false;
    }
    return true;
  }

  static double _distance(ImagePoint a, ImagePoint b) =>
      math.sqrt(math.pow(a.x - b.x, 2) + math.pow(a.y - b.y, 2));
}
