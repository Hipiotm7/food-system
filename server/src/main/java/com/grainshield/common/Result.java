package com.grainshield.common;

import java.io.Serializable;

/**
 * 全系统唯一返回体，字段名严格对应 openapi.yaml 的 Result schema。
 * 注意是 message，不是 msg —— 全组只认这一套，禁止另起。
 *
 * 成功 {"code":200,"message":"success","data":{...}}
 * 失败 {"code":400|401|403|500,"message":"错误说明","data":null}
 */
public class Result<T> implements Serializable {

    private int code;
    private String message;
    private T data;

    public Result() {}

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(200, "success", data);
    }

    public static <T> Result<T> ok() {
        return new Result<>(200, "success", null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    public int getCode() { return code; }
    public void setCode(int code) { this.code = code; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public T getData() { return data; }
    public void setData(T data) { this.data = data; }
}
