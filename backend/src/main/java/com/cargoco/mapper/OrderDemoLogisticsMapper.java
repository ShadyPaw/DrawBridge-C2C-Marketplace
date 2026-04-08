package com.cargoco.mapper;

import com.cargoco.entity.OrderDemoLogistics;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderDemoLogisticsMapper {
    OrderDemoLogistics findById(Long id);

    OrderDemoLogistics findByOrderId(Long orderId);

    int insert(OrderDemoLogistics logistics);

    int update(OrderDemoLogistics logistics);
}
