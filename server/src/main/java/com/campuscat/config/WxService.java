package com.campuscat.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 微信开放能力封装：code2session / access_token / msgSecCheck / 订阅消息
 *
 * ⚠️ dev-mode=true 时全部本地放行（无需真实 appid），便于课程开发与测试；
 *    上线前设置 WX_DEV_MODE=false 并配置 WX_APPID / WX_SECRET。
 */
@Slf4j
@Component
public class WxService {

    @Value("${wx.dev-mode}")
    private boolean devMode;
    @Value("${wx.appid}")
    private String appid;
    @Value("${wx.secret}")
    private String secret;
    @Value("${wx.tmpl.review-result}")
    private String tmplReviewResult;
    @Value("${wx.tmpl.rescue-progress}")
    private String tmplRescueProgress;

    private final RestTemplate rest = new RestTemplate();
    private final ObjectMapper om = new ObjectMapper();

    /** access_token 缓存（有效期 7200s，提前 300s 刷新） */
    private volatile String cachedToken;
    private volatile long tokenExpireAt = 0;

    public boolean isDevMode() {
        return devMode;
    }

    /**
     * 登录凭证校验：code → openid
     * dev 模式：code 为 "admin" 映射管理员账号，"user" 映射普通账号，其余映射独立测试账号
     */
    @SuppressWarnings("unchecked")
    public String code2openid(String code) {
        if (devMode) {
            if ("admin".equals(code)) return "dev-openid-admin";
            if ("user".equals(code)) return "dev-openid-user";
            return "dev-openid-" + code;
        }
        String url = String.format(
                "https://api.weixin.qq.com/sns/jscode2session?appid=%s&secret=%s&js_code=%s&grant_type=authorization_code",
                appid, secret, code);
        try {
            Map<String, Object> resp = rest.getForObject(url, Map.class);
            if (resp != null && resp.get("openid") != null) {
                return String.valueOf(resp.get("openid"));
            }
            log.error("code2session 失败: {}", resp);
        } catch (Exception e) {
            log.error("code2session 请求异常", e);
        }
        return null;
    }

    /** 获取 access_token（带缓存） */
    @SuppressWarnings("unchecked")
    public String getAccessToken() {
        if (devMode) return "dev-access-token";
        long now = System.currentTimeMillis();
        if (cachedToken != null && now < tokenExpireAt) return cachedToken;
        synchronized (this) {
            if (cachedToken != null && System.currentTimeMillis() < tokenExpireAt) return cachedToken;
            String url = String.format(
                    "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                    appid, secret);
            try {
                Map<String, Object> resp = rest.getForObject(url, Map.class);
                if (resp != null && resp.get("access_token") != null) {
                    cachedToken = String.valueOf(resp.get("access_token"));
                    int expires = resp.get("expires_in") == null ? 7200 : ((Number) resp.get("expires_in")).intValue();
                    tokenExpireAt = System.currentTimeMillis() + (expires - 300) * 1000L;
                    return cachedToken;
                }
                log.error("获取 access_token 失败: {}", resp);
            } catch (Exception e) {
                log.error("获取 access_token 异常", e);
            }
            return null;
        }
    }

    /**
     * 文本内容安全校验：true=安全，false=命中违规
     */
    @SuppressWarnings("unchecked")
    public boolean msgSecCheck(String content, String openid) {
        if (content == null || content.trim().isEmpty()) return true;
        if (devMode) {
            // dev 模式内置简易敏感词，模拟拦截效果
            String lower = content.toLowerCase();
            return !lower.contains("testbad") && !lower.contains("违规测试词");
        }
        String token = getAccessToken();
        if (token == null) return true; // 微信侧异常时放行，由人工审核兜底
        try {
            String url = "https://api.weixin.qq.com/wxa/msg_sec_check?access_token=" + token;
            Map<String, Object> body = new HashMap<>();
            body.put("content", content);
            body.put("version", 2);
            body.put("scene", 2); // 场景 2：评论
            body.put("openid", openid == null ? "" : openid);
            Map<String, Object> resp = rest.postForObject(url, body, Map.class);
            if (resp != null) {
                Object errcode = resp.get("errcode");
                if (errcode != null && ((Number) errcode).intValue() == 87014) return false;
                Object result = resp.get("result");
                if (result instanceof Map) {
                    Object suggest = ((Map<String, Object>) result).get("suggest");
                    return !"risky".equals(suggest);
                }
            }
        } catch (Exception e) {
            log.error("msgSecCheck 异常", e);
        }
        return true;
    }

    /**
     * 发送订阅消息（尽力而为，失败不影响主流程）
     */
    public void sendSubscribeMessage(String templateId, String openid, String page, Map<String, Map<String, String>> data) {
        if (openid == null || templateId == null || templateId.isEmpty()) return;
        if (devMode) {
            log.info("[dev] 订阅消息 → {} 模板 {} 数据 {}", openid, templateId, data);
            return;
        }
        String token = getAccessToken();
        if (token == null) return;
        try {
            String url = "https://api.weixin.qq.com/cgi-bin/message/subscribe/send?access_token=" + token;
            Map<String, Object> body = new HashMap<>();
            body.put("touser", openid);
            body.put("template_id", templateId);
            body.put("page", page == null ? "pages/index/index" : page);
            body.put("data", data);
            rest.postForObject(url, body, String.class);
        } catch (Exception e) {
            log.warn("订阅消息发送失败: {}", e.getMessage());
        }
    }

    public String getTmplReviewResult() { return tmplReviewResult; }
    public String getTmplRescueProgress() { return tmplRescueProgress; }
}
