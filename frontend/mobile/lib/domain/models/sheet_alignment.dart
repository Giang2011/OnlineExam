/// Kết quả căn chỉnh phiếu OMR nhìn từ camera.
///
/// Thuần Dart: không import Flutter để test được mà không cần widget.
library;

/// Một điểm trong hệ toạ độ ảnh (pixel, gốc trên-trái).
typedef ImagePoint = ({double x, double y});

/// Bốn góc phiếu, cùng thứ tự vòng theo chiều kim đồng hồ từ trên-trái.
enum SheetCorner { tl, tr, br, bl }

extension SheetCornerLabel on SheetCorner {
  /// Nhãn tiếng Việt dùng trong thông báo cho người dùng.
  String get label => switch (this) {
    SheetCorner.tl => 'góc trên trái',
    SheetCorner.tr => 'góc trên phải',
    SheetCorner.br => 'góc dưới phải',
    SheetCorner.bl => 'góc dưới trái',
  };
}

/// ArUco id của từng góc — trùng với `MARKER_IDS` của engine OMR Python.
const Map<int, SheetCorner> markerIdToCorner = {
  0: SheetCorner.tl,
  1: SheetCorner.tr,
  2: SheetCorner.br,
  3: SheetCorner.bl,
};

/// Một marker ArUco đọc được trong frame: id và tâm marker.
typedef DetectedMarker = ({int id, ImagePoint center});

/// Thứ tự 4 góc khi cần dựng quad: TL, TR, BR, BL.
const List<SheetCorner> cornerOrder = [
  SheetCorner.tl,
  SheetCorner.tr,
  SheetCorner.br,
  SheetCorner.bl,
];

enum SheetAlignmentStatus {
  /// Chưa có frame nào được xử lý xong.
  checking,

  /// Đủ 4 marker, hình học hợp lệ → cho phép chụp.
  aligned,

  /// Thiếu một hoặc nhiều marker — phiếu chưa nằm trọn trong khung.
  missingMarkers,

  /// Đủ marker nhưng sai thứ tự / bị lật / nghiêng quá mức.
  misplaced,

  /// Phiếu nằm quá xa camera.
  tooSmall,
}

/// Trạng thái căn chỉnh tại một thời điểm, kèm dữ liệu để vẽ overlay.
class SheetAlignment {
  const SheetAlignment({
    required this.status,
    this.detectedCorners = const [],
    this.missingCorners = const [],
    this.markerCenters = const {},
  });

  const SheetAlignment.checking() : this(status: SheetAlignmentStatus.checking);

  final SheetAlignmentStatus status;
  final List<SheetCorner> detectedCorners;
  final List<SheetCorner> missingCorners;

  /// Tâm marker đã thấy, theo toạ độ của frame ảnh camera.
  final Map<SheetCorner, ImagePoint> markerCenters;

  bool get canCapture => status == SheetAlignmentStatus.aligned;

  /// Tâm marker theo hệ toạ độ của ảnh *đã xoay đúng hướng hiển thị*.
  ///
  /// Detection chạy trên plane Y nguyên bản của sensor, nên khi sensor xoay
  /// (thường 90° trên điện thoại) toạ độ phải xoay theo trước khi chiếu lên
  /// preview. [frameWidth]/[frameHeight] là kích thước ảnh gốc từ camera.
  Map<SheetCorner, ImagePoint> uprightCenters({
    required int rotationDegrees,
    required double frameWidth,
    required double frameHeight,
  }) {
    return {
      for (final entry in markerCenters.entries)
        entry.key: rotateImagePoint(
          entry.value,
          rotationDegrees: rotationDegrees,
          frameWidth: frameWidth,
          frameHeight: frameHeight,
        ),
    };
  }

  /// `true` khi trạng thái hiển thị không đổi so với [other] — dùng để tránh
  /// rebuild UI ở mỗi frame.
  bool sameAs(SheetAlignment other) =>
      status == other.status &&
      detectedCorners.length == other.detectedCorners.length &&
      missingCorners.length == other.missingCorners.length &&
      markerCenters.length == other.markerCenters.length;
}

/// Xoay một điểm từ hệ toạ độ ảnh sensor sang hệ toạ độ ảnh hiển thị.
///
/// [rotationDegrees] là góc cần xoay ảnh theo chiều kim đồng hồ để hiển thị
/// đúng (0/90/180/270).
ImagePoint rotateImagePoint(
  ImagePoint point, {
  required int rotationDegrees,
  required double frameWidth,
  required double frameHeight,
}) {
  switch (rotationDegrees % 360) {
    case 90:
      return (x: frameHeight - point.y, y: point.x);
    case 180:
      return (x: frameWidth - point.x, y: frameHeight - point.y);
    case 270:
      return (x: point.y, y: frameWidth - point.x);
    default:
      return point;
  }
}
