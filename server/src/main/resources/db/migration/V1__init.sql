-- ============================================================
-- 校喵守护信息管理系统 · 数据库初始化脚本 V1
-- MySQL 8.0 · utf8mb4 · InnoDB
-- 由 Flyway 自动执行（请勿手动重复执行）
-- ============================================================

CREATE TABLE IF NOT EXISTS `user` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `openid`     VARCHAR(64)  NOT NULL COMMENT '微信 openid',
    `nickname`   VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '昵称',
    `avatar`     VARCHAR(512) NOT NULL DEFAULT '' COMMENT '头像 URL',
    `role`       TINYINT      NOT NULL DEFAULT 0 COMMENT '0 普通用户 / 1 管理员',
    `status`     TINYINT      NOT NULL DEFAULT 0 COMMENT '0 正常 / 1 禁用',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_openid` (`openid`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户表';

CREATE TABLE IF NOT EXISTS `feeding_point` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`        VARCHAR(64)   NOT NULL COMMENT '点位名称',
    `description` VARCHAR(512)  DEFAULT NULL COMMENT '点位说明（猫粮类型/注意事项）',
    `lat`         DECIMAL(10,7) NOT NULL COMMENT '纬度 gcj02',
    `lng`         DECIMAL(10,7) NOT NULL COMMENT '经度 gcj02',
    `cover_img`   VARCHAR(512)  DEFAULT NULL COMMENT '封面图',
    `status`      TINYINT       NOT NULL DEFAULT 0 COMMENT '0 在用 / 1 已下线',
    `created_by`  BIGINT        DEFAULT NULL COMMENT '创建管理员',
    `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_status` (`status`),
    KEY `idx_lat_lng` (`lat`, `lng`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '投喂点位表';

CREATE TABLE IF NOT EXISTS `checkin_record` (
    `id`         BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `point_id`   BIGINT        NOT NULL COMMENT '点位 ID',
    `user_id`    BIGINT        NOT NULL COMMENT '打卡人 ID',
    `images`     JSON          DEFAULT NULL COMMENT '图片 URL 数组',
    `note`       VARCHAR(255)  DEFAULT NULL COMMENT '备注（已过内容安全校验）',
    `lat`        DECIMAL(10,7) DEFAULT NULL COMMENT '打卡纬度',
    `lng`        DECIMAL(10,7) DEFAULT NULL COMMENT '打卡经度',
    `distance`   INT           DEFAULT NULL COMMENT '与点位距离（米，服务端计算存档）',
    `status`     TINYINT       NOT NULL DEFAULT 0 COMMENT '0 正常 / 1 用户删除 / 2 管理员删除',
    `created_at` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '打卡时间',
    PRIMARY KEY (`id`),
    KEY `idx_point_time` (`point_id`, `created_at`),
    KEY `idx_user_time` (`user_id`, `created_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '投喂打卡记录表';

CREATE TABLE IF NOT EXISTS `cat` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`          VARCHAR(32)  NOT NULL COMMENT '名字',
    `cover_img`     VARCHAR(512) DEFAULT NULL COMMENT '主图',
    `photos`        JSON         DEFAULT NULL COMMENT '相册 URL 数组',
    `gender`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0 未知 / 1 弟弟 / 2 妹妹',
    `color`         VARCHAR(16)  DEFAULT NULL COMMENT '毛色',
    `features`      VARCHAR(255) DEFAULT NULL COMMENT '外貌特征',
    `health_status` VARCHAR(64)  DEFAULT NULL COMMENT '健康状况',
    `sterilized`    TINYINT      NOT NULL DEFAULT 0 COMMENT '0 未知 / 1 已绝育 / 2 未绝育',
    `haunt`         VARCHAR(128) DEFAULT NULL COMMENT '常出没地点',
    `status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待审 / 1 已上架 / 2 已驳回 / 3 已离校',
    `created_by`    BIGINT       NOT NULL COMMENT '建档人',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_status` (`status`),
    KEY `idx_creator` (`created_by`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '流浪猫咪档案表';

CREATE TABLE IF NOT EXISTS `rescue_report` (
    `id`            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `reporter_id`   BIGINT        NOT NULL COMMENT '上报人 ID',
    `cat_id`        BIGINT        DEFAULT NULL COMMENT '关联猫咪 ID（可选）',
    `description`   VARCHAR(500)  NOT NULL COMMENT '伤病情描述',
    `images`        JSON          DEFAULT NULL COMMENT '现场照片 URL 数组',
    `lat`           DECIMAL(10,7) DEFAULT NULL COMMENT '纬度',
    `lng`           DECIMAL(10,7) DEFAULT NULL COMMENT '经度',
    `address_desc`  VARCHAR(128)  DEFAULT NULL COMMENT '位置文字描述',
    `urgency`       TINYINT       NOT NULL DEFAULT 0 COMMENT '0 一般 / 1 紧急 / 2 危急',
    `status`        TINYINT       NOT NULL DEFAULT 0 COMMENT '0 待审核 / 1 处理中 / 2 已解决 / 3 已驳回',
    `handler_id`    BIGINT        DEFAULT NULL COMMENT '处理管理员',
    `handle_result` VARCHAR(255)  DEFAULT NULL COMMENT '处理结果',
    `created_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上报时间',
    `handled_at`    DATETIME      DEFAULT NULL COMMENT '处理时间',
    PRIMARY KEY (`id`),
    KEY `idx_reporter` (`reporter_id`),
    KEY `idx_status_time` (`status`, `created_at`),
    KEY `idx_cat` (`cat_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '求助上报表';

CREATE TABLE IF NOT EXISTS `review_log` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `admin_id`    BIGINT       NOT NULL COMMENT '审核人 ID',
    `target_type` TINYINT      NOT NULL COMMENT '1 上报 / 2 档案 / 3 打卡',
    `target_id`   BIGINT       NOT NULL COMMENT '目标 ID',
    `action`      TINYINT      NOT NULL COMMENT '1 通过 / 2 驳回 / 3 删除',
    `reason`      VARCHAR(255) DEFAULT NULL COMMENT '驳回原因',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间',
    PRIMARY KEY (`id`),
    KEY `idx_target` (`target_type`, `target_id`),
    KEY `idx_admin` (`admin_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '审核记录表';

-- ============================================================
-- 种子数据（演示/测试用，生产可删除本段）
-- ============================================================

-- 测试账号：dev 模式下登录 code="admin" → 管理员，code="user" → 普通用户
INSERT INTO `user` (`id`, `openid`, `nickname`, `avatar`, `role`, `status`) VALUES
(1, 'dev-openid-admin', '猫协管理员', '', 1, 0),
(2, 'dev-openid-user',  '爱心同学',   '', 0, 0)
ON DUPLICATE KEY UPDATE `openid` = VALUES(`openid`);

-- 演示投喂点位（坐标为示例校园，可用管理端自行修改）
INSERT INTO `feeding_point` (`name`, `description`, `lat`, `lng`, `status`, `created_by`) VALUES
('图书馆东侧猫屋', '常备猫粮与清水，投喂后请清理残渣，雨天注意加盖', 39.9847000, 116.3057000, 0, 1),
('宿舍楼 A 区花坛', '晚上 8 点后橘座常来，猫粮放在花坛西侧石板下', 39.9832000, 116.3041000, 0, 1),
('食堂后花园投喂点', '每日两次补粮，禁止投喂人类剩饭剩菜', 39.9858000, 116.3032000, 0, 1)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`);

-- 演示猫咪档案（橘座已上架，三花已上架，待审示例一条）
INSERT INTO `cat` (`name`, `cover_img`, `photos`, `gender`, `color`, `features`, `health_status`, `sterilized`, `haunt`, `status`, `created_by`) VALUES
('橘座', '', '[]', 1, '橘猫', '胖，左耳有小缺口，亲人可撸', '健康', 1, '图书馆东侧猫屋', 1, 1),
('三花娘娘', '', '[]', 2, '三花', '警惕性高，尾巴尖白色', '健康', 0, '宿舍楼 A 区花坛', 1, 2),
('小奶牛', '', '[]', 0, '奶牛', '约 3 个月大，活泼好动', '轻微眼屎，观察中', 0, '食堂后花园', 0, 2)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`);

-- 演示打卡记录
INSERT INTO `checkin_record` (`point_id`, `user_id`, `images`, `note`, `lat`, `lng`, `distance`, `status`) VALUES
(1, 2, '[]', '早上补了一碗猫粮，橘座吃得可香了', 39.9846900, 116.3056900, 2, 0),
(1, 1, '[]', '巡点正常，水量充足', 39.9847100, 116.3057100, 3, 0)
ON DUPLICATE KEY UPDATE `note` = VALUES(`note`);

-- 演示求助上报（待审核，供管理端演示审核闭环）
INSERT INTO `rescue_report` (`reporter_id`, `cat_id`, `description`, `images`, `lat`, `lng`, `address_desc`, `urgency`, `status`) VALUES
(2, 1, '橘座今天走路一瘸一拐，左前腿好像不敢着地，精神还行，能正常进食', '[]', 39.9846500, 116.3056500, '图书馆东侧台阶下', 1, 0)
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);
