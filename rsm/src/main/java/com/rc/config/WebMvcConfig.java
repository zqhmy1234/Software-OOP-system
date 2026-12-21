package com.rc.config;

import com.rc.service.impl.LocalFileStorage;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 把本地图片目录映射到 {@code /files/**}。
 *
 * <p>依赖 {@link LocalFileStorage}；换成 OSS 实现时本配置不会生效（OSS 直接返回公网地址）。</p>
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final org.springframework.beans.factory.ObjectProvider<LocalFileStorage> localFileStorage;

    public WebMvcConfig(org.springframework.beans.factory.ObjectProvider<LocalFileStorage> localFileStorage) {
        this.localFileStorage = localFileStorage;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        LocalFileStorage storage = localFileStorage.getIfAvailable();
        if (storage != null) {
            registry.addResourceHandler("/files/**")
                    .addResourceLocations(storage.resourceLocation());
        }
    }
}
