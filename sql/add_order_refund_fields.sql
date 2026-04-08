SET @stmt = IF(
    EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'order_info'
          AND COLUMN_NAME = 'refund_reason'
    ),
    'SELECT 1',
    'ALTER TABLE `order_info` ADD COLUMN `refund_reason` VARCHAR(255) DEFAULT NULL COMMENT ''refund reason'' AFTER `cancel_reason`'
);
PREPARE add_refund_reason FROM @stmt;
EXECUTE add_refund_reason;
DEALLOCATE PREPARE add_refund_reason;

SET @stmt = IF(
    EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'order_info'
          AND COLUMN_NAME = 'refund_apply_time'
    ),
    'SELECT 1',
    'ALTER TABLE `order_info` ADD COLUMN `refund_apply_time` DATETIME DEFAULT NULL COMMENT ''refund apply time'' AFTER `refund_reason`'
);
PREPARE add_refund_apply_time FROM @stmt;
EXECUTE add_refund_apply_time;
DEALLOCATE PREPARE add_refund_apply_time;

SET @stmt = IF(
    EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'order_info'
          AND COLUMN_NAME = 'refund_finish_time'
    ),
    'SELECT 1',
    'ALTER TABLE `order_info` ADD COLUMN `refund_finish_time` DATETIME DEFAULT NULL COMMENT ''refund finish time'' AFTER `refund_apply_time`'
);
PREPARE add_refund_finish_time FROM @stmt;
EXECUTE add_refund_finish_time;
DEALLOCATE PREPARE add_refund_finish_time;

SET @stmt = IF(
    EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'order_info'
          AND COLUMN_NAME = 'refund_reject_reason'
    ),
    'SELECT 1',
    'ALTER TABLE `order_info` ADD COLUMN `refund_reject_reason` VARCHAR(255) DEFAULT NULL COMMENT ''refund reject reason'' AFTER `refund_finish_time`'
);
PREPARE add_refund_reject_reason FROM @stmt;
EXECUTE add_refund_reject_reason;
DEALLOCATE PREPARE add_refund_reject_reason;
