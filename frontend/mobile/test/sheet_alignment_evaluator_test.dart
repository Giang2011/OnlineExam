import 'package:exam_mobile/domain/models/sheet_alignment.dart';
import 'package:exam_mobile/domain/use_cases/sheet_alignment_evaluator.dart';
import 'package:flutter_test/flutter_test.dart';

/// Frame 1000x1000 với quad marker chuẩn đặt ở vùng lớn (kiểm tra hình học).
const double _frame = 1000;

/// Quad đúng tỉ lệ phiếu (710/1010), rộng 710 để không bị coi là quá nhỏ.
List<DetectedMarker> _alignedMarkers() {
  const width = 710.0;
  const height = width / (710 / 1010);
  const left = 100.0;
  const top = 50.0;
  return [
    (id: 0, center: (x: left, y: top)),
    (id: 1, center: (x: left + width, y: top)),
    (id: 2, center: (x: left + width, y: top + height)),
    (id: 3, center: (x: left, y: top + height)),
  ];
}

void main() {
  const evaluator = SheetAlignmentEvaluator();

  test('đủ 4 marker đúng vị trí → aligned', () {
    final result = evaluator.evaluate(
      markers: _alignedMarkers(),
      frameWidth: _frame,
      frameHeight: _frame,
    );

    expect(result.status, SheetAlignmentStatus.aligned);
    expect(result.canCapture, isTrue);
    expect(result.missingCorners, isEmpty);
  });

  test('thiếu marker → missingMarkers kèm đúng góc thiếu', () {
    final markers = _alignedMarkers().where((m) => m.id != 1).toList();

    final result = evaluator.evaluate(
      markers: markers,
      frameWidth: _frame,
      frameHeight: _frame,
    );

    expect(result.status, SheetAlignmentStatus.missingMarkers);
    expect(result.missingCorners, [SheetCorner.tr]);
  });

  test('một id xuất hiện hai lần → misplaced', () {
    final markers = [
      ..._alignedMarkers(),
      (id: 0, center: (x: 500.0, y: 500.0)),
    ];

    final result = evaluator.evaluate(
      markers: markers,
      frameWidth: _frame,
      frameHeight: _frame,
    );

    expect(result.status, SheetAlignmentStatus.misplaced);
  });

  test('phiếu bị lật (quad ngược chiều) → misplaced', () {
    final markers = [
      (id: 0, center: (x: 810.0, y: 50.0)),
      (id: 1, center: (x: 100.0, y: 50.0)),
      (id: 2, center: (x: 100.0, y: 1060.0)),
      (id: 3, center: (x: 810.0, y: 1060.0)),
    ];

    final result = evaluator.evaluate(
      markers: markers,
      frameWidth: _frame,
      frameHeight: _frame,
    );

    expect(result.status, SheetAlignmentStatus.misplaced);
  });

  test('tỉ lệ khung lệch quá ngưỡng → misplaced', () {
    final markers = [
      (id: 0, center: (x: 100.0, y: 100.0)),
      (id: 1, center: (x: 900.0, y: 100.0)),
      (id: 2, center: (x: 900.0, y: 400.0)),
      (id: 3, center: (x: 100.0, y: 400.0)),
    ];

    final result = evaluator.evaluate(
      markers: markers,
      frameWidth: _frame,
      frameHeight: _frame,
    );

    expect(result.status, SheetAlignmentStatus.misplaced);
  });

  test('khung marker quá nhỏ → tooSmall', () {
    const width = 200.0;
    const height = width / (710 / 1010);
    final markers = [
      (id: 0, center: (x: 400.0, y: 400.0)),
      (id: 1, center: (x: 400 + width, y: 400.0)),
      (id: 2, center: (x: 400 + width, y: 400 + height)),
      (id: 3, center: (x: 400.0, y: 400 + height)),
    ];

    final result = evaluator.evaluate(
      markers: markers,
      frameWidth: _frame,
      frameHeight: _frame,
    );

    expect(result.status, SheetAlignmentStatus.tooSmall);
  });

  group('rotateImagePoint', () {
    const point = (x: 10.0, y: 20.0);

    test('0 độ giữ nguyên', () {
      expect(
        rotateImagePoint(point, rotationDegrees: 0, frameWidth: 100, frameHeight: 200),
        point,
      );
    });

    test('90 độ đổi trục theo chiều kim đồng hồ', () {
      expect(
        rotateImagePoint(point, rotationDegrees: 90, frameWidth: 100, frameHeight: 200),
        (x: 180.0, y: 10.0),
      );
    });

    test('180 độ đảo cả hai trục', () {
      expect(
        rotateImagePoint(point, rotationDegrees: 180, frameWidth: 100, frameHeight: 200),
        (x: 90.0, y: 180.0),
      );
    });

    test('270 độ', () {
      expect(
        rotateImagePoint(point, rotationDegrees: 270, frameWidth: 100, frameHeight: 200),
        (x: 20.0, y: 90.0),
      );
    });
  });
}
