package com.campuscat.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一返回结构：{ "code": 0, "message": "ok", "data": {...} }
 * code = 0 成功；40xxx 业务；41xxx 鉴权；50xxx 系统
 */
@Data
public class Result<T> implements Serializable {

    private Integer code;
    private String message;
    private T data;

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.setCode(0);
        r.setMessage("ok");
        r.setData(data);
        return r;
    }

    public static <T> Result<T> error(int code, String message) {
        Result<T> r = new Result<>();
        r.setCode(code);
        r.setMessage(message);
        return r;
    }

    public static <T> Result<T> error(BizException e) {
        return error(e.getCode(), e.getMessage());
    }
}
