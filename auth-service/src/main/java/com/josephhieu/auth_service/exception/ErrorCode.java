package com.josephhieu.auth_service.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {
    // --- SYSTEM ERRORS ---
    UNCATEGORIZED_EXCEPTION(9999, "Lỗi chưa phân loại từ hệ thống Auth", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_KEY(1001, "Mã lỗi không hợp lệ", HttpStatus.BAD_REQUEST),

    // --- AUTHENTICATION & AUTHORIZATION ---
    UNAUTHENTICATED(1002, "Sai tên đăng nhập hoặc mật khẩu", HttpStatus.UNAUTHORIZED),
    UNAUTHORIZED(1003, "Bạn không có quyền truy cập chức năng này", HttpStatus.FORBIDDEN),
    USER_NOT_EXISTED(1004, "Tài khoản không tồn tại trên hệ thống", HttpStatus.NOT_FOUND),
    USER_EXISTED(1005, "Username này đã có người sử dụng", HttpStatus.BAD_REQUEST),
    TOKEN_INVALID(1006, "Phiên làm việc không hợp lệ hoặc chữ ký Token sai", HttpStatus.UNAUTHORIZED),
    TOKEN_EXPIRED(1007, "Phiên làm việc đã hết hạn, vui lòng refresh token", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(1010, "Bạn bị từ chối truy cập tài nguyên này", HttpStatus.FORBIDDEN),

    // --- REFRESH TOKEN & SESSION ERRORS  ---
    REFRESH_TOKEN_NOT_FOUND(1101, "Refresh Token không tồn tại hoặc đã bị đăng xuất", HttpStatus.NOT_FOUND),
    REFRESH_TOKEN_EXPIRED(1102, "Phiên đăng nhập đã hết hạn lâu, vui lòng đăng nhập lại", HttpStatus.UNAUTHORIZED),
    SESSION_TERMINATED(1103, "Tài khoản của bạn đã được đăng nhập từ một thiết bị khác", HttpStatus.UNAUTHORIZED),

    // --- VALIDATION ERRORS ---
    INVALID_PASSWORD(1008, "Mật khẩu phải có ít nhất 8 ký tự", HttpStatus.BAD_REQUEST),
    INVALID_USERNAME(1009, "Tên đăng nhập không đúng định dạng", HttpStatus.BAD_REQUEST),

    AGE_NOT_VALID(1015, "Tuổi phải lớn hơn 18", HttpStatus.BAD_REQUEST),
    ACCOUNT_DISABLED(1016, "Tài khoản đã bị khóa", HttpStatus.FORBIDDEN),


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