import 'dart:async';

import 'package:camera/camera.dart';
import 'package:flutter/foundation.dart';
import 'package:image_picker/image_picker.dart';

import '../../../../data/repositories/paper_exam_repository.dart';
import '../../../../data/services/api_error.dart';
import '../../../../data/services/marker_detector_service.dart';
import '../../../../domain/models/paper_exam.dart';
import '../../../../domain/models/sheet_alignment.dart';
import '../../../../domain/use_cases/sheet_alignment_evaluator.dart';

/// Trạng thái màn quét phiếu (khác với `ScanStatus` của domain model).
enum ScanViewStatus { idle, capturing, uploading, done, failed }

/// ViewModel cho quét phiếu OMR bằng camera.
///
/// Luồng: camera stream → detect 4 marker → căn chỉnh hợp lệ mới cho chụp
/// → gửi multipart lên `POST /paper-exams/{id}/scan` → nhận kết quả chấm.
class ScanViewModel extends ChangeNotifier {
  ScanViewModel({required PaperExamRepository repository, required this.paperExamId})
    : _repository = repository;

  /// Khoảng cách tối thiểu giữa hai frame được detect (~6 frame/giây).
  static const Duration _frameInterval = Duration(milliseconds: 160);

  final PaperExamRepository _repository;
  final int paperExamId;

  final MarkerDetectorService _markerDetector = MarkerDetectorService();
  final SheetAlignmentEvaluator _alignmentEvaluator =
      const SheetAlignmentEvaluator();

  CameraController? _cameraController;
  List<XFile> _capturedImages = [];
  ScanViewStatus _status = ScanViewStatus.idle;
  ScanResult? _result;
  String? _errorMessage;
  bool _isCameraReady = false;
  bool _isStreaming = false;
  bool _isProcessingFrame = false;
  DateTime _lastFrameAt = DateTime.fromMillisecondsSinceEpoch(0);
  SheetAlignment _alignment = const SheetAlignment.checking();
  int _rotationDegrees = 0;

  CameraController? get cameraController => _cameraController;
  List<XFile> get capturedImages => _capturedImages;
  ScanViewStatus get status => _status;
  ScanResult? get result => _result;
  String? get errorMessage => _errorMessage;
  bool get isCameraReady => _isCameraReady;
  int get pageCount => _capturedImages.length;
  SheetAlignment get alignment => _alignment;
  int get rotationDegrees => _rotationDegrees;

  /// Khởi tạo camera — dùng camera sau nếu có, không thì camera trước.
  Future<void> init() async {
    _status = ScanViewStatus.idle;
    notifyListeners();

    try {
      final cameras = await availableCameras();
      if (cameras.isEmpty) {
        _errorMessage = 'Không tìm thấy camera trên thiết bị.';
        _status = ScanViewStatus.failed;
        notifyListeners();
        return;
      }

      final back = cameras.firstWhere(
        (c) => c.lensDirection == CameraLensDirection.back,
        orElse: () => cameras.first,
      );

      final controller = CameraController(
        back,
        ResolutionPreset.high,
        enableAudio: false,
        imageFormatGroup: ImageFormatGroup.yuv420,
      );

      await controller.initialize();
      _cameraController = controller;
      _rotationDegrees = back.sensorOrientation % 360;
      _isCameraReady = true;
      notifyListeners();

      await _startStream();
    } catch (e) {
      _errorMessage = 'Không mở được camera: $e';
      _status = ScanViewStatus.failed;
      notifyListeners();
    }
  }

  Future<void> _startStream() async {
    final controller = _cameraController;
    if (controller == null || _isStreaming) return;
    try {
      await controller.startImageStream(_onCameraFrame);
      _isStreaming = true;
    } catch (e) {
      // Không có stream thì vẫn chụp được, chỉ mất phần nhận diện trực tiếp.
      _errorMessage = 'Không bật được nhận diện trực tiếp: $e';
      notifyListeners();
    }
  }

  Future<void> _stopStream() async {
    final controller = _cameraController;
    if (controller == null || !_isStreaming) return;
    _isStreaming = false;
    try {
      await controller.stopImageStream();
    } catch (_) {
      // Stream có thể đã tự dừng khi controller bị dispose.
    }
  }

  void _onCameraFrame(CameraImage image) {
    if (_isProcessingFrame) return;
    final now = DateTime.now();
    if (now.difference(_lastFrameAt) < _frameInterval) return;
    _lastFrameAt = now;

    _isProcessingFrame = true;
    try {
      final markers = _markerDetector.detect(image);
      final rotation = _rotationDegrees;
      final swapsSides = rotation == 90 || rotation == 270;
      final uprightWidth = (swapsSides ? image.height : image.width).toDouble();
      final uprightHeight =
          (swapsSides ? image.width : image.height).toDouble();

      final uprightMarkers = [
        for (final marker in markers)
          (
            id: marker.id,
            center: rotateImagePoint(
              marker.center,
              rotationDegrees: rotation,
              frameWidth: image.width.toDouble(),
              frameHeight: image.height.toDouble(),
            ),
          ),
      ];

      final next = _alignmentEvaluator.evaluate(
        markers: uprightMarkers,
        frameWidth: uprightWidth,
        frameHeight: uprightHeight,
      );
      if (!next.sameAs(_alignment)) {
        _alignment = next;
        notifyListeners();
      }
    } finally {
      _isProcessingFrame = false;
    }
  }

  /// Chụp một trang phiếu.
  ///
  /// Chỉ chụp khi 4 marker đã căn chỉnh đúng — ảnh lệch sẽ hỏng bước warp ở
  /// server. `takePicture` không chạy được song song với image stream nên
  /// stream phải dừng trước rồi bật lại sau.
  Future<void> capture() async {
    final controller = _cameraController;
    if (controller == null || !controller.value.isInitialized) return;
    if (_status == ScanViewStatus.uploading) return;
    if (!_alignment.canCapture) return;

    _status = ScanViewStatus.capturing;
    notifyListeners();

    try {
      await _stopStream();
      final file = await controller.takePicture();
      _capturedImages = [..._capturedImages, file];
      _status = ScanViewStatus.idle;
      notifyListeners();
    } catch (e) {
      _errorMessage = 'Không chụp được ảnh: $e';
      _status = ScanViewStatus.failed;
      notifyListeners();
    } finally {
      await _startStream();
    }
  }

  /// Xoá ảnh vừa chụp.
  void removeLastImage() {
    if (_capturedImages.isEmpty) return;
    _capturedImages = _capturedImages.sublist(0, _capturedImages.length - 1);
    notifyListeners();
  }

  /// Xoá toàn bộ ảnh đã chụp.
  void clearImages() {
    _capturedImages = [];
    notifyListeners();
  }

  /// Thêm ảnh chọn từ thư viện — mỗi ảnh là một trang phiếu.
  Future<void> pickImagesFromGallery() async {
    if (_status == ScanViewStatus.uploading) return;

    try {
      final picked = await ImagePicker().pickMultiImage();
      if (picked.isEmpty) return;

      _capturedImages = [..._capturedImages, ...picked];
      _status = ScanViewStatus.idle;
      notifyListeners();
    } catch (e) {
      _errorMessage = 'Không chọn được ảnh: $e';
      _status = ScanViewStatus.failed;
      notifyListeners();
    }
  }

  /// Gửi ảnh lên server để chấm.
  Future<bool> submit() async {
    if (_capturedImages.isEmpty) return false;

    _status = ScanViewStatus.uploading;
    _errorMessage = null;
    notifyListeners();

    try {
      final paths = _capturedImages
          .map((f) => f.path)
          .whereType<String>()
          .toList(growable: false);

      _result = await _repository.scan(
        paperExamId: paperExamId,
        imagePaths: paths,
      );
      _status = ScanViewStatus.done;
      notifyListeners();
      return true;
    } on ApiError catch (e) {
      _errorMessage = e.message;
      _status = ScanViewStatus.failed;
      notifyListeners();
      return false;
    } catch (e) {
      _errorMessage = 'Không gửi được ảnh lên máy chủ: $e';
      _status = ScanViewStatus.failed;
      notifyListeners();
      return false;
    }
  }

  @override
  void dispose() {
    unawaited(_stopStream());
    _cameraController?.dispose();
    _markerDetector.dispose();
    super.dispose();
  }
}
