package com.grainshield.common;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** P6 公共件：全局异常处理，保证任何异常都不会破坏 {code,message,data} 结构 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public Result<Object> handleBiz(BizException e) {
        return Result.fail(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public Result<Object> handleOther(Exception e) {
        e.printStackTrace();
        return Result.fail(500, "服务异常：" + e.getMessage());
    }
}
