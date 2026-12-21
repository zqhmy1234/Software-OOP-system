package com.rc.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应体，与参考系统保持一字不差的字段形状：{@code {code, msg, data, total}}。
 *
 * <p>两端的 Web 管理台与移动 H5 都按这个形状解析，所以不要在 MVP 里改字段名。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result {

    private Integer code;
    private String msg;
    private Object data;
    private Long total;

    public static Result ok() {
        return new Result(200, "操作成功", null, null);
    }

    public static Result ok(Object data) {
        return new Result(200, null, data, null);
    }

    public static Result ok(String msg, Object data) {
        return new Result(200, msg, data, null);
    }

    public static Result ok(Object data, String msg) {
        return new Result(200, msg, data, null);
    }

    /** 分页列表：data 是当前页数据，total 是总数。 */
    public static Result page(Object data, long total) {
        return new Result(200, null, data, total);
    }

    public static Result fail(String errorMsg) {
        return new Result(500, errorMsg, null, null);
    }

    public static Result fail(Integer code, String errorMsg) {
        return new Result(code, errorMsg, null, null);
    }
}
