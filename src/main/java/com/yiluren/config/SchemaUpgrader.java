package com.yiluren.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 数据库结构升级：老库缺字段时自动补上，保证换机器、旧库都能直接用。
 * 只做增量，不删不改已有数据。
 */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class SchemaUpgrader implements CommandLineRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(String... args) {
        addColumnIfMissing("biz_post", "verify_time", "DATETIME NULL COMMENT '核销时间'");
        addColumnIfMissing("biz_post", "verify_by", "BIGINT NULL COMMENT '核销人'");
        addColumnIfMissing("sys_user", "user_type", "TINYINT NOT NULL DEFAULT 1 COMMENT '身份（仅展示用）'");
        log.info("[结构检查] 数据库字段已就绪");
    }

    private void addColumnIfMissing(String table, String column, String definition) {
        try {
            Integer c = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.COLUMNS " +
                    "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                    Integer.class, table, column);
            if (c != null && c > 0) return;
            jdbc.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
            log.info("[结构升级] {}.{} 已新增", table, column);
        } catch (Exception e) {
            log.warn("[结构升级] {}.{} 处理失败：{}", table, column, e.getMessage());
        }
    }
}
