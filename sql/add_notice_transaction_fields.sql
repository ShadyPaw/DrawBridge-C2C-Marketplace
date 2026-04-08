USE `cargo_co`;

ALTER TABLE `notice`
    ADD COLUMN `event_code` VARCHAR(64) DEFAULT NULL COMMENT '交易通知事件编码' AFTER `type`,
    ADD COLUMN `biz_id` BIGINT DEFAULT NULL COMMENT '关联业务主键，当前存订单ID' AFTER `event_code`,
    ADD COLUMN `extra_json` TEXT DEFAULT NULL COMMENT '交易通知扩展展示数据' AFTER `biz_id`;

CREATE INDEX `idx_notice_transaction_event`
    ON `notice` (`type`, `target_user_id`, `event_code`, `biz_id`, `deleted`);
