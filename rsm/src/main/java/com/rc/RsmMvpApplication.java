package com.rc;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * RSM MVP 启动类。
 *
 * <p>MVP 只验证一条主线：作业 → 巡查清单 → 逐项拍照 → 隐患闭环。
 * 与参考系统 {@code reference/RSM_System/RSM_BackEnd-master} 保持同一套分层与
 * {@code /api/mp/**} 接口风格，便于日后合并。</p>
 */
@SpringBootApplication
@MapperScan("com.rc.mapper")
public class RsmMvpApplication {

    public static void main(String[] args) {
        SpringApplication.run(RsmMvpApplication.class, args);
    }
}
