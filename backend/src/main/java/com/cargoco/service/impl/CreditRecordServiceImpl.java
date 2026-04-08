package com.cargoco.service.impl;

import com.cargoco.common.PageResult;
import com.cargoco.entity.CreditRecord;
import com.cargoco.mapper.CreditRecordMapper;
import com.cargoco.service.CreditRecordService;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CreditRecordServiceImpl implements CreditRecordService {

    private final CreditRecordMapper creditRecordMapper;

    public CreditRecordServiceImpl(CreditRecordMapper creditRecordMapper) {
        this.creditRecordMapper = creditRecordMapper;
    }

    @Override
    public PageResult<CreditRecord> getRiskAuditList(String requestId, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<CreditRecord> list = creditRecordMapper.findRiskAuditList(requestId);
        PageInfo<CreditRecord> pageInfo = new PageInfo<>(list);
        return new PageResult<>(pageInfo.getTotal(), pageInfo.getList(), pageNum, pageSize);
    }
}