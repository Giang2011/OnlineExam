import 'dart:typed_data';

import 'package:camera/camera.dart';
import 'package:opencv_dart/opencv_dart.dart' as cv;

import '../../domain/models/sheet_alignment.dart';

/// Đọc 4 ArUco marker góc phiếu OMR từ một frame camera.
///
/// Chỉ làm vision: trả về marker đã thấy; việc đánh giá căn chỉnh thuộc
/// `SheetAlignmentEvaluator` ở tầng domain.
class MarkerDetectorService {
  MarkerDetectorService();

  /// Cạnh dài tối đa của ảnh đưa vào detector. Frame camera có thể 12MP;
  /// downscale giữ được vài chục ms mỗi frame mà marker 80px vẫn đọc được.
  static const int _maxDetectionSide = 960;

  // Cùng dictionary với engine OMR Python (`ARUCO_DICT = DICT_4X4_50`).
  final cv.ArucoDictionary _dictionary = cv.ArucoDictionary.predefined(
    cv.PredefinedDictionaryType.DICT_4X4_50,
  );
  final cv.ArucoDetectorParameters _parameters =
      cv.ArucoDetectorParameters.empty();
  late final cv.ArucoDetector _detector = cv.ArucoDetector.create(
    _dictionary,
    _parameters,
  );

  /// Danh sách marker đọc được, toạ độ theo ảnh gốc của [image].
  ///
  /// Không ném lỗi khi frame hỏng định dạng hiếm gặp: trả rỗng để màn quét
  /// tiếp tục chạy.
  List<DetectedMarker> detect(CameraImage image) {
    cv.Mat? gray;
    cv.Mat? scaled;
    try {
      gray = _toGray(image);
      if (gray == null || gray.isEmpty) return const [];

      final longestSide = gray.cols > gray.rows ? gray.cols : gray.rows;
      final scale = longestSide > _maxDetectionSide
          ? _maxDetectionSide / longestSide
          : 1.0;
      scaled = scale < 1.0
          ? cv.resize(
              gray,
              ((gray.cols * scale).round(), (gray.rows * scale).round()),
              interpolation: cv.INTER_AREA,
            )
          : cv.Mat.fromMat(gray);

      final (corners, ids, rejected) = _detector.detectMarkers(scaled);
      try {
        return [
          for (var i = 0; i < ids.length; i++)
            (
              id: ids[i],
              center: _centerOf(corners[i], scale),
            ),
        ];
      } finally {
        corners.dispose();
        ids.dispose();
        rejected.dispose();
      }
    } catch (_) {
      // Frame dở dang hoặc buffer lạ: bỏ qua, frame sau sẽ thử lại.
      return const [];
    } finally {
      scaled?.dispose();
      gray?.dispose();
    }
  }

  /// Tâm marker trong toạ độ ảnh gốc (đảo ngược hệ số downscale).
  static ImagePoint _centerOf(cv.VecPoint2f corners, double scale) {
    var sumX = 0.0;
    var sumY = 0.0;
    for (final corner in corners) {
      sumX += corner.x;
      sumY += corner.y;
    }
    final count = corners.isEmpty ? 1 : corners.length;
    return (x: sumX / count / scale, y: sumY / count / scale);
  }

  /// Chuyển frame camera thành ảnh xám một kênh.
  ///
  /// Android trả YUV420: plane 0 chính là kênh Y (grayscale), chỉ cần bỏ
  /// padding cuối mỗi hàng. BGRA (iOS) thì đổi màu bằng OpenCV.
  cv.Mat? _toGray(CameraImage image) {
    final plane = image.planes.first;

    if (image.format.group == ImageFormatGroup.bgra8888) {
      final mat = cv.Mat.fromList(
        image.height,
        image.width,
        cv.MatType.CV_8UC4,
        plane.bytes,
      );
      final gray = cv.cvtColor(mat, cv.COLOR_BGRA2GRAY);
      mat.dispose();
      return gray;
    }

    if (image.format.group != ImageFormatGroup.yuv420 &&
        image.format.group != ImageFormatGroup.nv21) {
      // Định dạng khác (vd. JPEG một plane) không đọc thẳng được thành Y.
      return null;
    }

    final width = image.width;
    final height = image.height;
    final rowBytes = plane.bytesPerRow;
    final bytes = plane.bytes;

    final compact = Uint8List(width * height);
    for (var row = 0; row < height; row++) {
      final srcStart = row * rowBytes;
      final srcEnd = srcStart + width;
      if (srcEnd > bytes.length) break;
      compact.setRange(row * width, row * width + width, bytes, srcStart);
    }

    final vec = cv.VecU8.fromList(compact);
    try {
      return cv.Mat.fromVec(vec, rows: height, cols: width, type: cv.MatType.CV_8UC1);
    } finally {
      vec.dispose();
    }
  }

  void dispose() {
    _detector.dispose();
    _parameters.dispose();
    _dictionary.dispose();
  }
}
