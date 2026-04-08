package com.cargoco.mapper;

import com.cargoco.entity.CreditTransactionRiskEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CreditTransactionRiskEventMapper {
    int insert(CreditTransactionRiskEvent event);

    CreditTransactionRiskEvent findLatestByOrderId(@Param("orderId") Long orderId);

    List<CreditTransactionRiskEvent> findRecentByUserId(@Param("userId") Long userId,
                                                        @Param("limit") Integer limit);
}
