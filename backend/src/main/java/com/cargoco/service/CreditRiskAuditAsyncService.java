package com.cargoco.service;

import com.cargoco.entity.CreditRecord;
import com.cargoco.mapper.CreditRecordMapper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class CreditRiskAuditAsyncService {

    private final CreditRecordMapper creditRecordMapper;

    public CreditRiskAuditAsyncService(CreditRecordMapper creditRecordMapper) {
        this.creditRecordMapper = creditRecordMapper;
    }

    @Async("riskAuditExecutor")
    public void recordRiskAudit(CreditRecord record, String requestId) {
        try {
            creditRecordMapper.insert(record);
            System.out.println("[RiskAudit][" + requestId + "] credit_record snapshot saved.");
        } catch (Exception e) {
            System.err.println("[RiskAudit][" + requestId + "] failed to save snapshot: " + e.getMessage());
            e.printStackTrace();
        }
    }
}