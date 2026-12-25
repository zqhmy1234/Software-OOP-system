package com.rc.service.impl;

import com.aliyun.oss.ClientException;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.OSSException;
import com.rc.common.BusinessException;
import com.rc.service.FileStorage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 阿里云 OSS 存储实现（对应参考系统的 {@code AliOssUtil} + {@code FileController}）。
 *
 * <p>默认不启用：{@code rsm.storage=local}（缺省）时走 MVP 的本地磁盘实现；
 * 设置 {@code rsm.storage=oss} 后由本类接管全部图片上传/删除，接口仍是 MVP 的
 * {@link FileStorage}，{@code /api/mp/files} 不用改。</p>
 *
 * <p>配置全部来自环境变量（与参考系统一致）：{@code RSM_OSS_ENDPOINT}、{@code RSM_OSS_BUCKET}、
 * {@code RSM_OSS_ACCESS_KEY_ID}、{@code RSM_OSS_ACCESS_KEY_SECRET}，可选 {@code RSM_OSS_PUBLIC_HOST}
 * 指定自定义访问域名（不填则用 {@code https://<bucket>.<endpoint 主机>}）。</p>
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "rsm.storage", havingValue = "oss")
public class OssFileStorage implements FileStorage {

    /** 与参考系统一致的对象前缀：rsm_weixin/ */
    static final String OBJECT_PREFIX = "rsm_weixin/";

    private final String endpoint;
    private final String bucket;
    private final String accessKeyId;
    private final String accessKeySecret;
    private final String publicHost;
    private final long maxBytes;
    private final Set<String> allowedTypes;
    private final Clock clock;

    public OssFileStorage(
            @Value("${RSM_OSS_ENDPOINT:${rsm.oss.endpoint:}}") String endpoint,
            @Value("${RSM_OSS_BUCKET:${rsm.oss.bucket:}}") String bucket,
            @Value("${RSM_OSS_ACCESS_KEY_ID:${rsm.oss.access-key-id:}}") String accessKeyId,
            @Value("${RSM_OSS_ACCESS_KEY_SECRET:${rsm.oss.access-key-secret:}}") String accessKeySecret,
            @Value("${RSM_OSS_PUBLIC_HOST:${rsm.oss.public-host:}}") String publicHost,
            @Value("${rsm.upload.max-bytes}") long maxBytes,
            @Value("${rsm.upload.allowed-types}") String allowedTypes,
            Clock clock) {
        this.endpoint = trim(endpoint);
        this.bucket = trim(bucket);
        this.accessKeyId = trim(accessKeyId);
        this.accessKeySecret = trim(accessKeySecret);
        this.publicHost = trim(publicHost);
        this.maxBytes = maxBytes;
        this.allowedTypes = Arrays.stream(allowedTypes.split(","))
                .map(String::trim).map(s -> s.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        this.clock = clock;
    }

    @Override
    public String store(MultipartFile file) {
        requireConfigured();
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("上传文件为空");
        }
        if (file.getSize() > maxBytes) {
            throw BusinessException.badRequest("图片不能超过 " + (maxBytes / 1024 / 1024) + "MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !allowedTypes.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw BusinessException.badRequest("只允许上传图片：" + String.join("/", allowedTypes));
        }

        String objectName = objectNameOf(file);
        OSS ossClient = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        try (InputStream in = file.getInputStream()) {
            ossClient.putObject(bucket, objectName, in);
        } catch (OSSException oe) {
            log.warn("OSS 上传被拒绝: code={}, message={}, requestId={}",
                    oe.getErrorCode(), oe.getErrorMessage(), oe.getRequestId());
            throw new BusinessException(BusinessException.Code.SERVER_ERROR,
                    "OSS 上传失败：" + oe.getErrorMessage());
        } catch (ClientException ce) {
            log.warn("OSS 客户端异常", ce);
            throw new BusinessException(BusinessException.Code.SERVER_ERROR,
                    "OSS 上传失败：" + ce.getMessage());
        } catch (IOException e) {
            throw new IllegalStateException("读取上传文件失败", e);
        } finally {
            ossClient.shutdown();
        }
        return publicUrlOf(objectName);
    }

    @Override
    public void delete(String publicPath) {
        if (publicPath == null || publicPath.isBlank()) {
            return;
        }
        requireConfigured();
        String objectName = objectNameOfPath(publicPath);
        OSS ossClient = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        try {
            ossClient.deleteObject(bucket, objectName);
        } catch (OSSException oe) {
            throw new BusinessException(BusinessException.Code.SERVER_ERROR,
                    "OSS 删除失败：" + oe.getErrorMessage());
        } catch (ClientException ce) {
            throw new BusinessException(BusinessException.Code.SERVER_ERROR,
                    "OSS 删除失败：" + ce.getMessage());
        } finally {
            ossClient.shutdown();
        }
    }

    /** 生成对象名：rsm_weixin/yyyy/MM/dd/<uuid>.<ext>，与本地存储同样的 UUID + 日期分层。 */
    String objectNameOf(MultipartFile file) {
        LocalDate today = LocalDate.now(clock);
        String datePath = String.format("%04d/%02d/%02d", today.getYear(), today.getMonthValue(), today.getDayOfMonth());
        String filename = UUID.randomUUID().toString().replace("-", "") + extensionOf(file.getOriginalFilename(), file.getContentType());
        return OBJECT_PREFIX + datePath + "/" + filename;
    }

    /** 对外访问地址：优先用配置的自定义域名，否则 https://<bucket>.<endpoint 主机>/<对象名>。 */
    String publicUrlOf(String objectName) {
        if (!publicHost.isBlank()) {
            String host = publicHost.replaceAll("/+$", "");
            return host + "/" + objectName;
        }
        return "https://" + bucket + "." + endpointHost() + "/" + objectName;
    }

    /** 从对外地址反解对象名；只接受本存储生成的前缀，防止删到别的对象。 */
    String objectNameOfPath(String publicPath) {
        String base = publicUrlOf("");
        if (publicPath.startsWith(base)) {
            return publicPath.substring(base.length());
        }
        if (publicPath.startsWith(OBJECT_PREFIX)) {
            return publicPath;
        }
        throw BusinessException.badRequest("非法文件地址：" + publicPath);
    }

    /** 取 endpoint 的主机部分：https://oss-cn-shenzhen.aliyuncs.com → oss-cn-shenzhen.aliyuncs.com */
    private String endpointHost() {
        String value = endpoint;
        int scheme = value.indexOf("://");
        if (scheme >= 0) {
            value = value.substring(scheme + 3);
        }
        int slash = value.indexOf('/');
        if (slash >= 0) {
            value = value.substring(0, slash);
        }
        return value;
    }

    private void requireConfigured() {
        if (endpoint.isBlank() || bucket.isBlank() || accessKeyId.isBlank() || accessKeySecret.isBlank()) {
            throw new BusinessException(BusinessException.Code.SERVER_ERROR,
                    "未配置 OSS（RSM_OSS_ENDPOINT / RSM_OSS_BUCKET / RSM_OSS_ACCESS_KEY_ID / RSM_OSS_ACCESS_KEY_SECRET）");
        }
    }

    private String extensionOf(String originalFilename, String contentType) {
        String ext = "";
        if (originalFilename != null) {
            int dot = originalFilename.lastIndexOf('.');
            if (dot >= 0 && dot < originalFilename.length() - 1) {
                ext = originalFilename.substring(dot).toLowerCase(Locale.ROOT);
            }
        }
        if (ext.matches("\\.(jpg|jpeg|png|webp)")) {
            return ext;
        }
        return switch (contentType == null ? "" : contentType.toLowerCase(Locale.ROOT)) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
