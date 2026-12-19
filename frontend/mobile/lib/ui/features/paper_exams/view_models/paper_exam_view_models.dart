import 'package:flutter/foundation.dart';

import '../../../../data/repositories/paper_exam_repository.dart';
import '../../../../data/services/api_error.dart';
import '../../../../domain/models/paper_exam.dart';

/// ViewModel cho danh sách đề giấy.
class PaperExamListViewModel extends ChangeNotifier {
  PaperExamListViewModel(this._repository);

  final PaperExamRepository _repository;

  List<PaperExam> _paperExams = const [];
  bool _isLoading = true;
  String? _errorMessage;

  List<PaperExam> get paperExams => _paperExams;
  bool get isLoading => _isLoading;
  String? get errorMessage => _errorMessage;

  Future<void> load() async {
    _isLoading = true;
    _errorMessage = null;
    notifyListeners();

    try {
      _paperExams = await _repository.list();
      _isLoading = false;
      notifyListeners();
    } on ApiError catch (e) {
      _errorMessage = e.message;
      _isLoading = false;
      notifyListeners();
    } catch (_) {
      _errorMessage = 'Không tải được danh sách đề giấy.';
      _isLoading = false;
      notifyListeners();
    }
  }
}

/// ViewModel cho chi tiết đề giấy — xem đáp án và lịch sử quét OMR.
class PaperExamDetailViewModel extends ChangeNotifier {
  PaperExamDetailViewModel(this._repository, this.paperExamId);

  final PaperExamRepository _repository;
  final int paperExamId;

  PaperExam? _paperExam;
  PaperExamAnswerSheet? _answerSheet;
  List<ScanResult> _scanResults = const [];
  bool _isLoading = true;
  String? _errorMessage;

  PaperExam? get paperExam => _paperExam;
  PaperExamAnswerSheet? get answerSheet => _answerSheet;
  List<ScanResult> get scanResults => _scanResults;
  bool get isLoading => _isLoading;
  String? get errorMessage => _errorMessage;

  Future<void> load() async {
    _isLoading = true;
    _errorMessage = null;
    notifyListeners();

    try {
      _paperExam = await _repository.getById(paperExamId);
      _scanResults = await _repository.scanResults(paperExamId);
      _isLoading = false;
      notifyListeners();
    } on ApiError catch (e) {
      _errorMessage = e.message;
      _isLoading = false;
      notifyListeners();
    } catch (_) {
      _errorMessage = 'Không tải được thông tin đề giấy.';
      _isLoading = false;
      notifyListeners();
    }
  }

  /// Nạp đáp án — chỉ khi `showAnswers` bật.
  Future<void> loadAnswers() async {
    try {
      _answerSheet = await _repository.answers(paperExamId);
      notifyListeners();
    } on ApiError catch (e) {
      _errorMessage = e.message;
      notifyListeners();
    }
  }
}
