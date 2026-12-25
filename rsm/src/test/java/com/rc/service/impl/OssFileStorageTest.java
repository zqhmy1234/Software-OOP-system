package com.rc.service.impl;

import com.rc.common.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * OSS 存储：对象名/访问地址规则与未配置时的明确报错（不连真实 OSS）。
 */
class OssFileStorageTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T02:00:00Z"), ZoneId.of("Asia/Shanghai"));

    private OssFileStorage storage(String endpoint, String bucket, String publicHost) {
        return new OssFileStorage(endpoint, bucket, "ak", "sk", publicHost,
                1024 * 1024, "image/jpeg,image/png", CLOCK);
    }

    @Test
    @DisplayName("默认访问地址 = https://<bucket>.<endpoint主机>/<对象名>，并能反解回对象名")
    void defaultPublicUrl() {
        OssFileStorage oss = storage("https://oss-cn-shenzhen.aliyuncs.com", "rsm-ksaq", "");

        MockMultipartFile file = new MockMultipartFile("file", "Photo.PNG", "image/png", new byte[]{1, 2, 3});
        String objectName = oss.objectNameOf(file);
        assertThat(objectName).startsWith("rsm_weixin/2026/12/20/").endsWith(".png");

        String url = oss.publicUrlOf(objectName);
        assertThat(url).isEqualTo("https://rsm-ksaq.oss-cn-shenzhen.aliyuncs.com/" + objectName);
        assertThat(oss.objectNameOfPath(url)).isEqualTo(objectName);
    }

    @Test
    @DisplayName("配置自定义访问域名时用它拼地址")
    void customPublicHost() {
        OssFileStorage oss = storage("https://oss-cn-shenzhen.aliyuncs.com", "rsm-ksaq", "https://cdn.example.com/");
        assertThat(oss.publicUrlOf("rsm_weixin/a.jpg"))
                .isEqualTo("https://cdn.example.com/rsm_weixin/a.jpg");
    }

    @Test
    @DisplayName("未配置 OSS 时给出明确报错；非法地址拒绝删除")
    void configErrors() {
        OssFileStorage unconfigured = storage("", "", "");
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1});
        assertThatThrownBy(() -> unconfigured.store(file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("未配置 OSS");

        OssFileStorage oss = storage("https://oss-cn-shenzhen.aliyuncs.com", "rsm-ksaq", "");
        assertThatThrownBy(() -> oss.objectNameOfPath("https://evil.example.com/x.jpg"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("非法文件地址");
    }
}
