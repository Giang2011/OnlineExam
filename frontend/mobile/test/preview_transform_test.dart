import 'package:exam_mobile/ui/features/paper_exams/views/omr_guide_overlay.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  group('PreviewTransform.fit (BoxFit.cover)', () {
    test('ảnh rộng hơn widget → scale theo chiều cao, lệch ngang âm', () {
      final transform = PreviewTransform.fit(
        imageSize: const Size(1600, 1200),
        widgetSize: const Size(400, 400),
      );

      // scale = max(400/1600, 400/1200) = 1/3
      expect(transform.scale, closeTo(1 / 3, 1e-9));
      expect(transform.offsetX, closeTo((400 - 1600 / 3) / 2, 1e-9));
      expect(transform.offsetY, closeTo(0, 1e-9));
      expect(transform.apply((x: 800, y: 600)), const Offset(200, 200));
    });

    test('ảnh cao hơn widget → scale theo chiều rộng, lệch dọc', () {
      final transform = PreviewTransform.fit(
        imageSize: const Size(1200, 1600),
        widgetSize: const Size(400, 400),
      );

      expect(transform.scale, closeTo(1 / 3, 1e-9));
      expect(transform.offsetX, closeTo(0, 1e-9));
      expect(transform.offsetY, closeTo((400 - 1600 / 3) / 2, 1e-9));
    });

    test('cùng tỉ lệ → không lệch', () {
      final transform = PreviewTransform.fit(
        imageSize: const Size(800, 800),
        widgetSize: const Size(400, 400),
      );

      expect(transform.scale, 0.5);
      expect(transform.offsetX, 0);
      expect(transform.offsetY, 0);
    });

    test('kích thước ảnh bằng 0 → transform an toàn', () {
      final transform = PreviewTransform.fit(
        imageSize: Size.zero,
        widgetSize: const Size(400, 400),
      );

      expect(transform.scale, 1);
      expect(transform.apply((x: 1, y: 2)), const Offset(1, 2));
    });
  });
}
