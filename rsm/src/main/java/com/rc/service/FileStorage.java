package com.rc.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * 图片存储抽象。
 *
 * <p>默认 {@link LocalFileStorage}（本地磁盘，零依赖）；接阿里云 OSS 时换实现，
 * 接口不变——对应参考系统的 {@code AliOssUtil}。</p>
 */
public interface FileStorage {

    /**
     * 保存图片。
     *
     * @return 对外可访问的相对路径，如 {@code /files/2026/11/30/xxx.jpg}
     */
    String store(MultipartFile file);

    /** 按对外路径删除；不存在时忽略。 */
    void delete(String publicPath);
}
