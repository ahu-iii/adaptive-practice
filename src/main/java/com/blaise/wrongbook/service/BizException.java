package com.blaise.wrongbook.service;

/**
 * 业务异常：消息会原样展示给用户（例如“已交卷”“无权访问该题目”）。
 * 由 ExceptionFilter 统一处理：AJAX 返回 JSON，页面请求跳错误页。
 */
public class BizException extends RuntimeException {

    private final int httpStatus;

    public BizException(String message) {
        this(400, message);
    }

    public BizException(int httpStatus, String message) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public static BizException forbidden(String message) {
        return new BizException(403, message);
    }

    public static BizException notFound(String message) {
        return new BizException(404, message);
    }
}
