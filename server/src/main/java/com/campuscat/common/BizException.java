package com.campuscat.common;

import lombok.Getter;

/**
 * 业务异常：抛出后由全局异常处理器统一转换为 Result
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    // ========== 常用错误码 ==========
    public static BizException param(String msg)        { return new BizException(40000, msg); }
    public static BizException tooFar()                 { return new BizException(40001, "距离投喂点过远，请到位后再打卡"); }
    public static BizException pointOffline()           { return new BizException(40002, "该点位已下线"); }
    public static BizException tooFrequent()            { return new BizException(40003, "打卡太频繁啦，喝口水休息一下"); }
    public static BizException contentRisk()            { return new BizException(40010, "内容包含违规信息，请修改后再提交"); }
    public static BizException notLogin()               { return new BizException(40100, "请先登录"); }
    public static BizException tokenExpired()           { return new BizException(40101, "登录已过期，请重新登录"); }
    public static BizException forbidden()              { return new BizException(40300, "需要管理员权限"); }
    public static BizException forbidden(String msg)    { return new BizException(40300, msg); }
    public static BizException notFound(String what)    { return new BizException(40400, what + "不存在或已被删除"); }
}
