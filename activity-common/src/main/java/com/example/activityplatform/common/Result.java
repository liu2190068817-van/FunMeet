package com.example.activityplatform.common;

import lombok.Data;
import lombok.ToString;

import java.io.Serializable;

/**
 * 统一封装接口响应结果。
 *
 * @param <T> 响应数据类型
 */
@Data
public class Result<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 编码：1 表示成功，0 表示失败。 */
    private final Integer code;
    /** 响应说明。 */
    private final String msg;
    /** 响应数据。 */
    @ToString.Exclude
    private final T data;

    private Result(Integer code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    public static <T> Result<T> success() {
        return new Result<>(1, null, null);
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(1, null, data);
    }

    public static <T> Result<T> error(String msg) {
        return new Result<>(0, msg, null);
    }
}