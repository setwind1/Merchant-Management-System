package team1.merchant.common.api;

import org.slf4j.MDC;
import team1.merchant.common.constant.CommonConstants;
import team1.merchant.common.error.ErrorCode;

/**
 * 统一响应体：{@code {code, message, data, traceId}}（见《后端总体设计文档》8.2）。
 *
 * <ul>
 *   <li>{@code code = 0} 表示成功，非 0 表示业务失败；</li>
 *   <li>HTTP 状态码只表达传输层语义（200/401/403/404/500），业务成败看 {@code code}；</li>
 *   <li>{@code traceId} 与日志 MDC 中的值一致，便于按一次请求串联日志。</li>
 * </ul>
 *
 * @param <T> 业务数据类型
 */
public class Result<T> {

    /** 成功码。 */
    public static final int SUCCESS_CODE = 0;

    private int code;
    private String message;
    private T data;
    private String traceId;

    public Result() {
        this.traceId = MDC.get(CommonConstants.TRACE_ID);
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = MDC.get(CommonConstants.TRACE_ID);
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(SUCCESS_CODE, "ok", data);
    }

    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.getCode(), message, null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    public boolean isSuccess() {
        return this.code == SUCCESS_CODE;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }
}
