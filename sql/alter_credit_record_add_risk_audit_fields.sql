ALTER TABLE credit_record
    ADD COLUMN record_type TINYINT NOT NULL DEFAULT 0 COMMENT '璁板綍绫诲瀷: 0-璇勪环鍙樺姩, 1-椋庨櫓瀹¤' AFTER related_id,
    ADD COLUMN risk_features TEXT NULL COMMENT '椋庨櫓鐗瑰緛蹇収(JSON)' AFTER record_type;
