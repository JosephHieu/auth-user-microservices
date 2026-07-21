package com.josephhieu.user_service.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    // --- SYSTEM ERRORS ---
    UNCATEGORIZED_EXCEPTION(9999, "Lỗi chưa phân loại từ hệ thống User", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_KEY(1001, "Mã lỗi Validation không hợp lệ", HttpStatus.BAD_REQUEST),
    UNAUTHENTICATED(1002, "Yêu cầu không hợp lệ, vui lòng đăng nhập lại", HttpStatus.UNAUTHORIZED),
    UNAUTHORIZED(1003, "Bạn không có quyền thực hiện hành động này!", HttpStatus.FORBIDDEN),

    // --- USER BUSINESS ERRORS  ---
    USER_NOT_EXISTED(1004, "Người dùng không tồn tại trên hệ thống", HttpStatus.NOT_FOUND),
    USER_EXISTED(1005, "Username này đã có người sử dụng", HttpStatus.BAD_REQUEST),
    AGE_NOT_VALID(1015, "Tuổi phải lớn hơn 18", HttpStatus.BAD_REQUEST),

    // --- VALIDATION ERRORS ---
    INVALID_PASSWORD(1008, "Mật khẩu phải có ít nhất 8 ký tự", HttpStatus.BAD_REQUEST),
    INVALID_USERNAME(1009, "Tên đăng nhập không đúng định dạng", HttpStatus.BAD_REQUEST),
    FIELD_REQUIRED(4007, "Trường dữ liệu này là bắt buộc", HttpStatus.BAD_REQUEST),
    INVALID_JSON(4006, "Dữ liệu JSON gửi lên không đúng cấu trúc", HttpStatus.BAD_REQUEST),
    METHOD_NOT_SUPPORTED(4005, "Phương thức HTTP không được hỗ trợ!", HttpStatus.METHOD_NOT_ALLOWED);

    ErrorCode(int code, String message, HttpStatus statusCode) {
        this.code = code;
        this.message = message;
        this.statusCode = statusCode;
    }

    private final int code;
    private final String message;
    private final HttpStatus statusCode;
}
