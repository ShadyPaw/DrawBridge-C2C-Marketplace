package com.cargoco.service;

import com.cargoco.common.PageResult;
import com.cargoco.entity.CreditRecord;

public interface CreditRecordService {
    PageResult<CreditRecord> getRiskAuditList(String requestId, Integer pageNum, Integer pageSize);
}