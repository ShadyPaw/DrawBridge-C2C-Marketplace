package com.cargoco.service.impl;

import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;
import com.cargoco.entity.Product;
import com.cargoco.entity.UserAddress;
import com.cargoco.mapper.OrderDemoLogisticsMapper;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.mapper.UserAddressMapper;
import com.cargoco.service.OrderDemoLogisticsService;
import com.cargoco.service.TransactionNoticeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrderDemoLogisticsServiceImpl implements OrderDemoLogisticsService {

    private static final long STAGE_INTERVAL_MS = 3000L;
    private static final int PRE_SHIP_MAX_STAGE = 1;
    private static final int FINAL_STAGE = 6;
    private static final List<String> CARRIER_NAMES = Arrays.asList("弗拉吉尔速运", "艾派克快递", "布里吉斯速运");
    private static final List<String> FALLBACK_CITIES = Arrays.asList("杭州", "广州", "深圳", "宁波", "厦门", "青岛");
    private static final Map<String, String> CITY_PREFIX_MAP = new LinkedHashMap<>();

    static {
        CITY_PREFIX_MAP.put("杭州", "HZ");
        CITY_PREFIX_MAP.put("广州", "GZ");
        CITY_PREFIX_MAP.put("深圳", "SZ");
        CITY_PREFIX_MAP.put("宁波", "NB");
        CITY_PREFIX_MAP.put("厦门", "XM");
        CITY_PREFIX_MAP.put("青岛", "QD");
        CITY_PREFIX_MAP.put("北京", "BJ");
        CITY_PREFIX_MAP.put("上海", "SH");
        CITY_PREFIX_MAP.put("成都", "CD");
        CITY_PREFIX_MAP.put("南京", "NJ");
        CITY_PREFIX_MAP.put("武汉", "WH");
        CITY_PREFIX_MAP.put("西安", "XA");
        CITY_PREFIX_MAP.put("长沙", "CS");
    }

    @Autowired
    private OrderDemoLogisticsMapper orderDemoLogisticsMapper;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private UserAddressMapper userAddressMapper;

    @Autowired
    private TransactionNoticeService transactionNoticeService;

    @Override
    @Transactional
    public void createAfterPayment(OrderInfo order) {
        if (order == null || order.getId() == null) {
            return;
        }
        if (orderDemoLogisticsMapper.findByOrderId(order.getId()) != null) {
            return;
        }
        orderDemoLogisticsMapper.insert(buildInitialLogistics(order));
    }

    @Override
    public OrderDemoLogistics getByOrderId(Long orderId) {
        if (orderId == null) {
            return null;
        }
        return orderDemoLogisticsMapper.findByOrderId(orderId);
    }

    @Override
    @Transactional
    public OrderDemoLogistics prepareForDetail(OrderInfo order) {
        if (order == null || order.getId() == null || order.getOrderStatus() == null || order.getOrderStatus() == 0) {
            return null;
        }

        OrderDemoLogistics logistics = orderDemoLogisticsMapper.findByOrderId(order.getId());
        if (logistics == null) {
            if (order.getOrderStatus() == 4 || order.getOrderStatus() == 5 || order.getOrderStatus() == 6) {
                return null;
            }
            orderDemoLogisticsMapper.insert(buildInitialLogistics(order));
            logistics = orderDemoLogisticsMapper.findByOrderId(order.getId());
        }

        maybeAdvance(logistics, order);
        if ((order.getOrderStatus() == 2 || order.getOrderStatus() == 3)
                && logistics.getLogisticsStage() != null
                && logistics.getLogisticsStage() >= FINAL_STAGE) {
            transactionNoticeService.createOrderDeliveredNotifyBuyer(order.getId(), logistics);
        }
        return logistics;
    }

    @Override
    public void assertReadyForReceipt(OrderInfo order) {
        if (order == null || order.getId() == null) {
            throw new RuntimeException("Order does not exist");
        }
        OrderDemoLogistics logistics = orderDemoLogisticsMapper.findByOrderId(order.getId());
        if (logistics == null) {
            createAfterPayment(order);
            logistics = orderDemoLogisticsMapper.findByOrderId(order.getId());
        }
        if (logistics == null || logistics.getLogisticsStage() == null || logistics.getLogisticsStage() < FINAL_STAGE) {
            throw new RuntimeException("Package is not delivered yet");
        }
    }

    private void maybeAdvance(OrderDemoLogistics logistics, OrderInfo order) {
        if (logistics == null || order == null || order.getOrderStatus() == null) {
            return;
        }
        if (order.getOrderStatus() == 3
                || order.getOrderStatus() == 4
                || order.getOrderStatus() == 5
                || order.getOrderStatus() == 6
                || logistics.getLogisticsStage() == null) {
            return;
        }
        if (logistics.getLogisticsStage() >= FINAL_STAGE) {
            return;
        }

        Date now = new Date();
        Date nextVisibleAt = logistics.getNextVisibleAt();
        if (nextVisibleAt != null && now.before(nextVisibleAt)) {
            return;
        }

        int maxVisibleStage = (order.getOrderStatus() == 2 || order.getOrderStatus() == 3)
                ? FINAL_STAGE
                : PRE_SHIP_MAX_STAGE;
        if (logistics.getLogisticsStage() >= maxVisibleStage) {
            return;
        }

        logistics.setLogisticsStage(logistics.getLogisticsStage() + 1);
        logistics.setLastAdvancedAt(now);
        if (logistics.getLogisticsStage() >= FINAL_STAGE) {
            logistics.setNextVisibleAt(null);
        } else if (maxVisibleStage == PRE_SHIP_MAX_STAGE && logistics.getLogisticsStage() >= PRE_SHIP_MAX_STAGE) {
            logistics.setNextVisibleAt(now);
        } else {
            logistics.setNextVisibleAt(new Date(now.getTime() + STAGE_INTERVAL_MS));
        }
        orderDemoLogisticsMapper.update(logistics);
    }

    private OrderDemoLogistics buildInitialLogistics(OrderInfo order) {
        Product product = order.getProductId() == null ? null : productMapper.findById(order.getProductId());
        UserAddress address = order.getAddressId() == null ? null : userAddressMapper.findById(order.getAddressId());
        Date now = new Date();

        String originCity = resolveOriginCity(order, product);
        String destinationCity = resolveDestinationCity(order, address);

        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setOrderId(order.getId());
        logistics.setCarrierName(pickCarrierName(order.getId()));
        logistics.setOriginCity(originCity);
        logistics.setDestinationCity(destinationCity);
        logistics.setLogisticsStage(0);
        logistics.setTrackingNo(buildTrackingNo(originCity, now, order.getId()));
        logistics.setLastAdvancedAt(now);
        logistics.setNextVisibleAt(new Date(now.getTime() + STAGE_INTERVAL_MS));
        return logistics;
    }

    private String resolveOriginCity(OrderInfo order, Product product) {
        String candidate = product == null ? null : normalizeCity(product.getLocation());
        if (StringUtils.hasText(candidate)) {
            for (String city : CITY_PREFIX_MAP.keySet()) {
                if (candidate.contains(city)) {
                    return city;
                }
            }
        }
        return fallbackCity(order == null ? null : order.getSellerId());
    }

    private String resolveDestinationCity(OrderInfo order, UserAddress address) {
        String city = address == null ? null : normalizeCity(address.getCity());
        if (StringUtils.hasText(city)) {
            for (String knownCity : CITY_PREFIX_MAP.keySet()) {
                if (city.contains(knownCity)) {
                    return knownCity;
                }
            }
            return city;
        }
        return fallbackCity(order == null ? null : order.getBuyerId());
    }

    private String normalizeCity(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String city = raw.trim();
        if (city.endsWith("市")) {
            city = city.substring(0, city.length() - 1);
        }
        return city;
    }

    private String fallbackCity(Long seed) {
        long safeSeed = seed == null ? 0L : Math.abs(seed);
        return FALLBACK_CITIES.get((int) (safeSeed % FALLBACK_CITIES.size()));
    }

    private String pickCarrierName(Long orderId) {
        long safeId = orderId == null ? 0L : Math.abs(orderId);
        return CARRIER_NAMES.get((int) (safeId % CARRIER_NAMES.size()));
    }

    private String buildTrackingNo(String originCity, Date now, Long orderId) {
        String prefix = CITY_PREFIX_MAP.getOrDefault(originCity, "HZ");
        String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(now);
        long safeId = orderId == null ? 0L : Math.abs(orderId);
        return prefix + timestamp + String.format("%03d", safeId % 1000);
    }
}
