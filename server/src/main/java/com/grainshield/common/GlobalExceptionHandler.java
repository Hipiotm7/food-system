package com.grainshield.common;

import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** P6 公共件：全局异常处理，保证任何异常都不会破坏 {code,message,data} 结构 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public Result<Object> handleBiz(BizException e) {
        return Result.fail(e.getCode(), e.getMessage());
    }

    /**
     * 整合阶段补：JSON 反序列化失败（如 recorded_at 写成 ISO 的 2026-12-02T10:00:00）、
     * 缺参数、参数类型不匹配，按契约属于「400 参数错」，不能落到 500「服务异常」。
     * 契约要求时间格式 yyyy-MM-dd HH:mm:ss，错误信息里点明，方便调用方自查。
     */
    @ExceptionHandler({HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public Result<Object> handleBadRequest(Exception e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (msg.length() > 120) {
            msg = msg.substring(0, 120);
        }
        return Result.fail(400, "请求参数格式不正确（时间应为 yyyy-MM-dd HH:mm:ss）：" + msg);
    }

    @ExceptionHandler(Exception.class)
    public Result<Object> handleOther(Exception e) {
        e.printStackTrace();
        return Result.fail(500, "服务异常：" + e.getMessage());
    }
}
