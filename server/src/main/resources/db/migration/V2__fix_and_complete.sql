-- ============================================================
-- 校喵守护信息管理系统 · 数据库增量脚本 V2
-- 说明：V1 已被 Flyway 执行过，本文件只做增量变更，绝不修改 V1，
--       避免 checksum 冲突，也不会清空任何已有业务数据。
-- ============================================================

-- ------------------------------------------------------------
-- 1) 求助上报：补齐前端表单已采集但后端未落库的两个字段
--    point_id 关联投喂点位，contact 为上报人联系方式。
-- ------------------------------------------------------------
ALTER TABLE `rescue_report`
    ADD COLUMN `point_id` BIGINT NULL COMMENT '关联投喂点位 ID（可选）' AFTER `cat_id`,
    ADD COLUMN `contact`  VARCHAR(64) NULL COMMENT '上报人联系方式（可选）' AFTER `address_desc`;

-- ------------------------------------------------------------
-- 2) UGC 内容举报表（小程序用户生成内容的必要合规能力）
--    target_type: 1 猫咪档案 / 2 打卡记录 / 3 求助上报
--    status:      0 待处理 / 1 已处理 / 2 已忽略
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `content_report` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `reporter_id`   BIGINT       NOT NULL COMMENT '举报人 ID',
    `target_type`   TINYINT      NOT NULL COMMENT '1 猫咪档案 / 2 打卡记录 / 3 求助上报',
    `target_id`     BIGINT       NOT NULL COMMENT '被举报内容 ID',
    `reason`        VARCHAR(200) NOT NULL COMMENT '举报理由',
    `status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待处理 / 1 已处理 / 2 已忽略',
    `handler_id`    BIGINT       DEFAULT NULL COMMENT '处理管理员',
    `handle_result` VARCHAR(255) DEFAULT NULL COMMENT '处理结论',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '举报时间',
    `handled_at`    DATETIME     DEFAULT NULL COMMENT '处理时间',
    PRIMARY KEY (`id`),
    KEY `idx_status` (`status`, `created_at`),
    KEY `idx_reporter` (`reporter_id`),
    KEY `idx_target` (`target_type`, `target_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'UGC 内容举报表';

-- ------------------------------------------------------------
-- 3) 下架 V1 中的示例投喂点位
--    V1 三个点位坐标固定为北京(39.98x, 116.30x)，既不是本校位置，
--    也会让地图中心偏移、150m 打卡距离校验永远无法通过。
--    这里只把状态改为「已下线」，不删除记录，历史打卡记录的
--    point_id 外键语义仍然完整；真实校园点位由管理员在
--    「点位管理」录入，或按 docs/校园点位数据模板.md 生成 V3 迁移。
--    限定名称与坐标范围，避免误伤任何用户自建点位。
-- ------------------------------------------------------------
UPDATE `feeding_point`
   SET `status` = 1
 WHERE `name` IN ('图书馆东侧猫屋', '宿舍楼 A 区花坛', '食堂后花园投喂点')
   AND `lat` BETWEEN 39.9800 AND 39.9900
   AND `lng` BETWEEN 116.3000 AND 116.3100;
