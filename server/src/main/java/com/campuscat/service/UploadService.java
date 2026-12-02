package com.campuscat.service;

import com.campuscat.common.BizException;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.region.Region;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PreDestroy;
import javax.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * 图片上传服务：
 * - mode=local（默认）：保存到本地目录，通过 /files/** 访问
 * - mode=cos：直传腾讯云 COS，返回 CDN URL（生产推荐）
 *
 * 图片对外 URL 的域名解析规则：
 * 1) 显式配置 app.upload.domain（UPLOAD_DOMAIN）时优先使用，用于生产 HTTPS 域名 / COS 反代；
 * 2) 未配置时按「当前上传请求」的 scheme + Host 动态生成。
 *    这样开发者工具(127.0.0.1)与局域网真机(192.168.x.x)拿到的图片 URL
 *    都能被同一台客户端访问，不再写死 localhost 导致真机图片加载失败。
 */
@Slf4j
@Service
public class UploadService {

    private static final Set<String> ALLOW_TYPES = new HashSet<>(
            Arrays.asList("image/jpeg", "image/png", "image/webp", "image/gif"));
    private static final long MAX_SIZE = 5 * 1024 * 1024; // 5MB

    @Value("${app.upload.mode}")
    private String mode;
    @Value("${app.upload.dir}")
    private String dir;
    @Value("${app.upload.domain:}")
    private String domain;
    @Value("${app.upload.cos.secret-id}")
    private String cosSecretId;
    @Value("${app.upload.cos.secret-key}")
    private String cosSecretKey;
    @Value("${app.upload.cos.region}")
    private String cosRegion;
    @Value("${app.upload.cos.bucket}")
    private String cosBucket;

    private volatile COSClient cosClient;

    public Map<String, String> upload(MultipartFile file) {
        if (file == null || file.isEmpty()) throw BizException.param("文件不能为空");
        if (file.getSize() > MAX_SIZE) throw BizException.param("单张图片不能超过 5MB");
        String contentType = file.getContentType();
        if (contentType == null || !ALLOW_TYPES.contains(contentType)) {
            throw BizException.param("仅支持 jpg/png/webp/gif 图片");
        }

        String ext = contentType.substring(contentType.indexOf('/') + 1);
        if ("jpeg".equals(ext)) ext = "jpg";
        String day = new SimpleDateFormat("yyyyMM").format(new Date());
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        String key = day + "/" + filename;

        try {
            if ("cos".equalsIgnoreCase(mode) && cosSecretId != null && !cosSecretId.isEmpty()) {
                return uploadToCos(file, key);
            }
            return uploadToLocal(file, key);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("文件上传失败", e);
            throw BizException.param("上传失败，请重试");
        }
    }

    private Map<String, String> uploadToLocal(MultipartFile file, String key) throws Exception {
        File dirFile = new File(dir);
        if (!dirFile.exists() && !dirFile.mkdirs()) {
            throw new IllegalStateException("上传目录不可写: " + dirFile.getAbsolutePath());
        }
        File dest = new File(dirFile, key);
        if (dest.getParentFile() != null) dest.getParentFile().mkdirs();
        file.transferTo(dest.getAbsoluteFile());
        String url = resolveBase() + "/files/" + key;
        Map<String, String> result = new HashMap<>();
        result.put("url", url);
        result.put("thumbUrl", url);
        log.info("本地上传成功: {}", url);
        return result;
    }

    /** 解析图片 URL 前缀；生产显式配置优先，否则跟随上传请求的来源地址 */
    private String resolveBase() {
        String configured = domain == null ? "" : domain.trim();
        if (!configured.isEmpty()) {
            return configured.endsWith("/") ? configured.substring(0, configured.length() - 1) : configured;
        }
        try {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes) {
                HttpServletRequest req = ((ServletRequestAttributes)
                        RequestContextHolder.getRequestAttributes()).getRequest();

                String scheme = firstHeader(req.getHeader("X-Forwarded-Proto"));
                if (scheme == null) scheme = req.getScheme();

                String host = firstHeader(req.getHeader("X-Forwarded-Host"));
                if (host == null) host = req.getServerName();

                int port = req.getServerPort();
                boolean defaultPort = ("http".equals(scheme) && port == 80)
                        || ("https".equals(scheme) && port == 443);
                StringBuilder origin = new StringBuilder(scheme).append("://").append(host);
                if (!defaultPort && port > 0 && !host.contains(":")) origin.append(':').append(port);
                return origin.toString();
            }
        } catch (Exception e) {
            log.warn("动态解析上传域名失败，将返回相对路径（前端会自动补全 BASE_URL）", e);
        }
        return "";
    }

    private String firstHeader(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        String v = raw.split(",")[0].trim();
        return v.isEmpty() ? null : v;
    }

    private Map<String, String> uploadToCos(MultipartFile file, String key) throws Exception {
        ObjectMetadata meta = new ObjectMetadata();
        meta.setContentLength(file.getSize());
        meta.setContentType(file.getContentType());
        cosClient().putObject(cosBucket, key, new ByteArrayInputStream(file.getBytes()), meta);
        String url = String.format("https://%s.cos.%s.myqcloud.com/%s", cosBucket, cosRegion, key);
        Map<String, String> result = new HashMap<>();
        result.put("url", url);
        // 数据万象缩略图：列表展示用 400px 宽
        result.put("thumbUrl", url + "?imageMogr2/thumbnail/400x");
        log.info("COS 上传成功: {}", url);
        return result;
    }

    private COSClient cosClient() {
        if (cosClient == null) {
            synchronized (this) {
                if (cosClient == null) {
                    COSCredentials cred = new BasicCOSCredentials(cosSecretId, cosSecretKey);
                    ClientConfig config = new ClientConfig(new Region(cosRegion));
                    cosClient = new COSClient(cred, config);
                }
            }
        }
        return cosClient;
    }

    @PreDestroy
    public void destroy() {
        if (cosClient != null) cosClient.shutdown();
    }
}
