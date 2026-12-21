package com.rc.common;

/**
 * 业务异常。由 {@link com.rc.config.WebExceptionAdvice} 统一转成 {@link Result}。
 *
 * <p>用 HTTP 语义的 code 表达失败类型，前端据此决定是提示、跳登录还是提示状态已变。</p>
 */
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        this(Code.BAD_REQUEST, message);
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    /** 常用错误码。 */
    public static final class Code {
        public static final int BAD_REQUEST = 400;
        public static final int UNAUTHORIZED = 401;
        public static final int FORBIDDEN = 403;
        public static final int NOT_FOUND = 404;
        /** 状态已变 / 重复提交 / 非法状态迁移。 */
        public static final int CONFLICT = 409;
        public static final int SERVER_ERROR = 500;

        private Code() {
        }
    }

    public static BusinessException badRequest(String msg) {
        return new BusinessException(Code.BAD_REQUEST, msg);
    }

    public static BusinessException notFound(String msg) {
        return new BusinessException(Code.NOT_FOUND, msg);
    }

    public static BusinessException forbidden(String msg) {
        return new BusinessException(Code.FORBIDDEN, msg);
    }

    public static BusinessException conflict(String msg) {
        return new BusinessException(Code.CONFLICT, msg);
    }
}
