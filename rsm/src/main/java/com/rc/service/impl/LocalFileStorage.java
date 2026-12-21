package com.rc.service.impl;

import com.rc.common.BusinessException;
import com.rc.service.FileStorage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 本地磁盘存储（默认实现）。
 *
 * <p>文件名用 UUID，按日期分层，彻底避免原文件名带来的路径穿越与中文编码问题。</p>
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "rsm.storage", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    public static final String PUBLIC_PREFIX = "/files";

    private final Path root;
    private final long maxBytes;
    private final Set<String> allowedTypes;
    private final Clock clock;

    public LocalFileStorage(@Value("${rsm.upload.dir}") String dir,
                            @Value("${rsm.upload.max-bytes}") long maxBytes,
                            @Value("${rsm.upload.allowed-types}") String allowedTypes,
                            Clock clock) {
        this.root = Paths.get(dir).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
        this.allowedTypes = Arrays.stream(allowedTypes.split(","))
                .map(String::trim).map(s -> s.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        this.clock = clock;
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建上传目录：" + root, e);
        }
    }

    /** 静态资源映射用的目录 URI。 */
    public String resourceLocation() {
        return root.toUri().toString();
    }

    @Override
    public String store(MultipartFile file) {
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

        LocalDate today = LocalDate.now(clock);
        String datePath = String.format("%04d/%02d/%02d", today.getYear(), today.getMonthValue(), today.getDayOfMonth());
        String extension = extensionOf(file.getOriginalFilename(), contentType);
        String filename = java.util.UUID.randomUUID().toString().replace("-", "") + extension;

        Path targetDir = root.resolve(datePath).normalize();
        if (!targetDir.startsWith(root)) {
            throw BusinessException.badRequest("非法路径");
        }
        Path target = targetDir.resolve(filename);
        try {
            Files.createDirectories(targetDir);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("保存图片失败", e);
        }
        return PUBLIC_PREFIX + "/" + datePath + "/" + filename;
    }

    @Override
    public void delete(String publicPath) {
        if (publicPath == null || !publicPath.startsWith(PUBLIC_PREFIX)) {
            return;
        }
        String relative = publicPath.substring(PUBLIC_PREFIX.length());
        Path target = root.resolve(relative.startsWith("/") ? relative.substring(1) : relative).normalize();
        // 只允许删除 root 下的文件
        if (!target.startsWith(root)) {
            throw BusinessException.badRequest("非法路径");
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            log.warn("删除图片失败：{}", target, e);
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
        return switch (contentType.toLowerCase(Locale.ROOT)) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }
}
