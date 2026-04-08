CREATE TABLE IF NOT EXISTS `order_demo_logistics` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `order_id` BIGINT NOT NULL,
    `tracking_no` VARCHAR(32) NOT NULL,
    `carrier_name` VARCHAR(32) NOT NULL,
    `origin_city` VARCHAR(32) NOT NULL,
    `destination_city` VARCHAR(32) NOT NULL,
    `logistics_stage` TINYINT NOT NULL DEFAULT 0,
    `next_visible_at` DATETIME DEFAULT NULL,
    `last_advanced_at` DATETIME DEFAULT NULL,
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_demo_logistics_order_id` (`order_id`),
    UNIQUE KEY `uk_demo_logistics_tracking_no` (`tracking_no`),
    KEY `idx_demo_logistics_stage` (`logistics_stage`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Minimal demo logistics records';
