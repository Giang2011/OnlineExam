package com.gr1.exam.module.user.controller;

import com.gr1.exam.core.exception.UnauthorizedException;
import com.gr1.exam.module.user.dto.*;
import com.gr1.exam.module.user.service.StudentImportService;
import com.gr1.exam.module.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST Controller cho User & Authentication.
 * Endpoints: /auth/**, /users/**
 *
 * <p>Xác thực bằng cookie phiên {@code EXAMSESSION} (HttpOnly) — không dùng JWT.
 */
@RestController
@RequiredArgsConstructor
public class UserController {

    /** Tên file kết quả chỉ dùng ký tự ASCII để an toàn trong header HTTP. */
    private static final String IMPORT_RESULT_FILENAME = "tai-khoan-hoc-sinh.xlsx";

    private final UserService userService;
    private final StudentImportService studentImportService;
    private final SecurityContextRepository securityContextRepository;

    private static final String EXCEL_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    // ==================== Authentication ====================

    /**
     * POST /api/v1/auth/login — Đăng nhập bằng username.
     *
     * <p>Trả cookie phiên (HttpOnly). Không cần giữ token ở client.
     */
    @PostMapping("/auth/login")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO request,
                                                   HttpServletRequest httpRequest,
                                                   HttpServletResponse httpResponse) {
        LoginResponseDTO response = userService.login(request);

        // Spring Security 6 (requireExplicitSave=true): phải persist SecurityContext
        // vào HttpSession một cách tường minh, nếu không session sẽ không lưu auth.
        SecurityContext context = SecurityContextHolder.getContext();
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        // Chống session fixation: đổi session id sau khi đã xác thực.
        // Attributes (kể cả SecurityContext vừa lưu) được giữ nguyên.
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            httpRequest.changeSessionId();
        }

        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/v1/auth/logout — Đăng xuất, vô hiệu hoá phiên hiện tại.
     */
    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        userService.logout(request.getSession(false));
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /api/v1/auth/me — Thông tin user hiện tại (khởi phục trạng thái sau reload).
     */
    @GetMapping("/auth/me")
    public ResponseEntity<UserResponseDTO> me() {
        return ResponseEntity.ok(userService.getCurrentUser(getCurrentUsername()));
    }

    // ==================== Tạo tài khoản ====================

    /**
     * POST /api/v1/users/students — Tạo student (ADMIN/TEACHER).
     */
    @PostMapping("/users/students")
    public ResponseEntity<CreateStudentResponseDTO> createStudent(
            @Valid @RequestBody CreateStudentRequestDTO request) {
        return new ResponseEntity<>(userService.createStudent(request), HttpStatus.CREATED);
    }

    /** GET /api/v1/users/students/import-template — File Excel mẫu 2 cột cho giáo viên điền. */
    @GetMapping("/users/students/import-template")
    public ResponseEntity<byte[]> downloadStudentImportTemplate() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"student-import-template.xlsx\"")
                .contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE))
                .body(studentImportService.buildTemplate());
    }

    /**
     * POST /api/v1/users/students/import — Tạo hàng loạt student từ Excel và trả về file
     * chứa tài khoản/mật khẩu vừa sinh. Số lượng được đưa qua header để frontend hiển thị toast.
     */
    @PostMapping(value = "/users/students/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> importStudents(@RequestPart("file") MultipartFile file) {
        StudentImportResultDTO result = studentImportService.importStudents(file);
        byte[] workbook = studentImportService.buildResultWorkbook(result);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + IMPORT_RESULT_FILENAME + "\"")
                .header("X-Import-Created-Count", String.valueOf(result.getCreatedCount()))
                .header("X-Import-Skipped-Count", String.valueOf(result.getSkippedCount()))
                .header("X-Import-Filename", IMPORT_RESULT_FILENAME)
                .contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE))
                .body(workbook);
    }

    /**
     * POST /api/v1/users/teachers — Tạo teacher (ADMIN only).
     */
    @PostMapping("/users/teachers")
    public ResponseEntity<UserResponseDTO> createTeacher(
            @Valid @RequestBody CreateTeacherRequestDTO request) {
        return new ResponseEntity<>(userService.createTeacher(request), HttpStatus.CREATED);
    }

    // ==================== CRUD ====================

    /**
     * GET /api/v1/users — Danh sách users (ADMIN/TEACHER).
     */
    @GetMapping("/users")
    public ResponseEntity<List<UserResponseDTO>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers(getCurrentUsername()));
    }

    /**
     * GET /api/v1/users/{id} — Chi tiết user (ADMIN/TEACHER).
     */
    @GetMapping("/users/{id}")
    public ResponseEntity<UserResponseDTO> getUserById(@PathVariable Integer id) {
        return ResponseEntity.ok(userService.getUserById(id, getCurrentUsername()));
    }

    /**
     * PUT /api/v1/users/me — Teacher tự cập nhật profile.
     */
    @PutMapping("/users/me")
    public ResponseEntity<UserResponseDTO> updateMyProfile(
            @Valid @RequestBody UpdateProfileRequestDTO request) {
        return ResponseEntity.ok(userService.updateMyProfile(request, getCurrentUsername()));
    }

    /**
     * PUT /api/v1/users/{id} — Admin sửa user (partial update: chỉ gửi field cần đổi).
     */
    @PutMapping("/users/{id}")
    public ResponseEntity<UserResponseDTO> updateUser(@PathVariable Integer id,
            @RequestBody UpdateUserRequestDTO request) {
        return ResponseEntity.ok(userService.updateUser(id, request));
    }

    /**
     * DELETE /api/v1/users/{id} — Admin xoá user (soft delete).
     */
    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Integer id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    // ==================== Helper ====================

    private String getCurrentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Bạn chưa đăng nhập hoặc phiên đăng nhập đã hết hạn.");
        }
        return authentication.getName();
    }
}
