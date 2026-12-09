package team1.merchant.common.exception;

import team1.merchant.common.error.ErrorCode;

/**
 * 业务异常。
 *
 * <p>由 {@code GlobalExceptionHandler} 转成 {@code {code, message}}，不打印堆栈；
 * 与参数校验异常不同，它表达的是“业务规则不允许”，而不是“请求格式不对”。</p>
 */
public class BizException extends RuntimeException {

    private final int code;
    private final int httpStatus;

    public BizException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
        this.httpStatus = errorCode.getHttpStatus();
    }

    /**
     * 带占位符的业务异常，例如 {@code new BizException(ErrorCode.NOT_FOUND, "订单 %s 不存在", orderId)}。
     * 只有传入参数时才做格式化，避免消息里的百分号被误解析。
     */
    public BizException(ErrorCode errorCode, String message, Object... args) {
        super(args == null || args.length == 0 ? message : String.format(message, args));
        this.code = errorCode.getCode();
        this.httpStatus = errorCode.getHttpStatus();
    }

    public int getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
