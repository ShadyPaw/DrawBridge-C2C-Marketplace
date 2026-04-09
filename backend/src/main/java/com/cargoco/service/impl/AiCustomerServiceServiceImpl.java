package com.cargoco.service.impl;

import com.cargoco.entity.CreditTransactionRiskEvent;
import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;
import com.cargoco.service.AiCustomerServiceService;
import com.cargoco.service.BailianCompatibleChatClient;
import com.cargoco.service.CreditTransactionRiskEventService;
import com.cargoco.service.OrderService;
import com.cargoco.vo.AiCustomerServiceChatVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AiCustomerServiceServiceImpl implements AiCustomerServiceService {

    private static final Logger log = LoggerFactory.getLogger(AiCustomerServiceServiceImpl.class);
    private static final int ADMIN_ROLE = 1;
    private static final String SYSTEM_PROMPT =
            "你是交易平台客服助手，只能依据提供的业务事实和规则回答。"
                    + "不得编造订单状态、退款结果、物流进度或平台政策。"
                    + "如果无法从现有事实确认，请明确说明无法确认。"
                    + "你的职责是解释与引导，不能承诺会直接修改订单、退款或物流真实状态。"
                    + "语气请简洁、友好、面向普通用户，优先使用中文，并在结尾尽量给出下一步建议。";

    private final OrderService orderService;
    private final CreditTransactionRiskEventService creditTransactionRiskEventService;
    private final BailianCompatibleChatClient bailianCompatibleChatClient;
    private final ObjectMapper objectMapper;

    public AiCustomerServiceServiceImpl(OrderService orderService,
                                        CreditTransactionRiskEventService creditTransactionRiskEventService,
                                        BailianCompatibleChatClient bailianCompatibleChatClient,
                                        ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.creditTransactionRiskEventService = creditTransactionRiskEventService;
        this.bailianCompatibleChatClient = bailianCompatibleChatClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public AiCustomerServiceChatVO chat(Long userId, Integer role, String message, Long orderId, String scene) {
        if (!StringUtils.hasText(message)) {
            throw new IllegalArgumentException("咨询内容不能为空");
        }

        String normalizedMessage = message.trim();
        String normalizedScene = StringUtils.hasText(scene) ? scene.trim() : "";
        IssueType issueType = detectIssueType(normalizedMessage, normalizedScene);
        OrderInfo order = loadOrderContext(userId, role, orderId);
        CreditTransactionRiskEvent riskEvent = orderId == null ? null : creditTransactionRiskEventService.findLatestByOrderId(orderId);

        LinkedHashMap<String, Object> relatedStatus = buildRelatedStatus(issueType, normalizedScene, order, riskEvent);
        List<String> suggestions = buildSuggestions(issueType, order, riskEvent);
        String skeletonAnswer = buildSkeletonAnswer(issueType, normalizedMessage, order, riskEvent, suggestions);
        String answer = polishWithAiIfPossible(normalizedMessage, issueType, relatedStatus, suggestions, skeletonAnswer);

        AiCustomerServiceChatVO response = new AiCustomerServiceChatVO();
        response.setAnswer(answer);
        response.setSuggestions(suggestions);
        response.setRelatedStatus(relatedStatus.isEmpty() ? null : relatedStatus);
        return response;
    }

    private String polishWithAiIfPossible(String message,
                                          IssueType issueType,
                                          Map<String, Object> relatedStatus,
                                          List<String> suggestions,
                                          String skeletonAnswer) {
        if (!bailianCompatibleChatClient.isConfigured()) {
            return skeletonAnswer;
        }

        try {
            String prompt = "用户问题：\n" + message
                    + "\n\n问题类型：\n" + issueType.code
                    + "\n\n业务答案骨架：\n" + skeletonAnswer
                    + "\n\n当前业务状态摘要(JSON)：\n" + toJsonSafely(relatedStatus)
                    + "\n\n下一步建议(JSON)：\n" + toJsonSafely(suggestions)
                    + "\n\n请在不编造事实的前提下，把这段说明润色成自然、简洁、友好的客服回复。";
            String polished = bailianCompatibleChatClient.chat(SYSTEM_PROMPT, prompt);
            return StringUtils.hasText(polished) ? polished.trim() : skeletonAnswer;
        } catch (Exception ex) {
            log.warn("AI customer service fallback to skeleton answer: {}", ex.getMessage());
            return skeletonAnswer;
        }
    }

    private OrderInfo loadOrderContext(Long userId, Integer role, Long orderId) {
        if (orderId == null) {
            return null;
        }

        OrderInfo order = orderService.getDetail(orderId);
        if (order == null) {
            throw new IllegalArgumentException("订单不存在或已删除");
        }

        boolean accessible = isAdmin(role)
                || (userId != null && (userId.equals(order.getBuyerId()) || userId.equals(order.getSellerId())));
        if (!accessible) {
            throw new SecurityException("当前账号无权查看该订单的客服上下文");
        }
        return order;
    }

    private boolean isAdmin(Integer role) {
        return role != null && role == ADMIN_ROLE;
    }

    private IssueType detectIssueType(String message, String scene) {
        String text = message == null ? "" : message.toLowerCase(Locale.ROOT);
        String normalizedScene = scene == null ? "" : scene.toLowerCase(Locale.ROOT);

        if (containsAny(normalizedScene, "refund", "退款") || containsAny(text, "退款", "退钱", "退款中", "退款申请", "退货")) {
            return IssueType.REFUND_RULE;
        }
        if (containsAny(normalizedScene, "logistics", "物流") || containsAny(text, "物流", "发货", "快递", "运单", "揽收", "签收")) {
            return IssueType.LOGISTICS_STATUS;
        }
        if (containsAny(normalizedScene, "risk", "风控") || containsAny(text, "风控", "风险", "拦截", "限制", "审核", "校验")) {
            return IssueType.RISK_EXPLANATION;
        }
        if (containsAny(normalizedScene, "order", "订单") || containsAny(text, "订单", "下单", "取消", "状态", "待支付", "待发货", "待收货")) {
            return IssueType.ORDER_STATUS;
        }
        return IssueType.OTHER;
    }

    private boolean containsAny(String text, String... keywords) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private LinkedHashMap<String, Object> buildRelatedStatus(IssueType issueType,
                                                             String scene,
                                                             OrderInfo order,
                                                             CreditTransactionRiskEvent riskEvent) {
        LinkedHashMap<String, Object> status = new LinkedHashMap<>();
        status.put("issueType", issueType.code);
        if (StringUtils.hasText(scene)) {
            status.put("scene", scene);
        }

        if (order != null) {
            status.put("orderId", order.getId());
            status.put("orderNo", order.getOrderNo());
            status.put("orderStatus", order.getOrderStatus());
            status.put("orderStatusText", orderStatusText(order.getOrderStatus()));
            status.put("refundStatusText", refundStatusText(order));

            OrderDemoLogistics logistics = order.getDemoLogistics();
            if (logistics != null) {
                status.put("logisticsStage", logistics.getLogisticsStage());
                status.put("logisticsStatusText", logisticsStatusText(logistics.getLogisticsStage()));
                if (order.getOrderStatus() != null && (order.getOrderStatus() == 2 || order.getOrderStatus() == 3)) {
                    status.put("carrierName", logistics.getCarrierName());
                    status.put("trackingNo", logistics.getTrackingNo());
                    status.put("originCity", logistics.getOriginCity());
                    status.put("destinationCity", logistics.getDestinationCity());
                }
            } else if (order.getOrderStatus() != null) {
                status.put("logisticsStatusText", buildLogisticsVisibilityHint(order));
            }
        }

        if (riskEvent != null) {
            status.put("riskAction", riskEvent.getRiskAction());
            status.put("riskReasonCode", riskEvent.getRiskReasonCode());
            status.put("riskReasonText", riskEvent.getRiskReasonText());
            status.put("riskLevel", riskEvent.getRiskLevel());
            status.put("finalComplianceScore", riskEvent.getFinalComplianceScore());
            Map<String, Object> riskFeatures = parseRiskFeatures(riskEvent.getFeatureSnapshotJson());
            if (!riskFeatures.isEmpty()) {
                status.put("riskFeatures", riskFeatures);
            }
        }

        return status;
    }

    private String buildSkeletonAnswer(IssueType issueType,
                                       String message,
                                       OrderInfo order,
                                       CreditTransactionRiskEvent riskEvent,
                                       List<String> suggestions) {
        String explanation;
        switch (issueType) {
            case ORDER_STATUS:
                explanation = buildOrderAnswer(message, order);
                break;
            case REFUND_RULE:
                explanation = buildRefundAnswer(order);
                break;
            case LOGISTICS_STATUS:
                explanation = buildLogisticsAnswer(order);
                break;
            case RISK_EXPLANATION:
                explanation = buildRiskAnswer(order, riskEvent);
                break;
            default:
                explanation = buildFallbackAnswer(order);
                break;
        }

        if (!suggestions.isEmpty()) {
            explanation += " 下一步建议：" + String.join("；", suggestions) + "。";
        }
        return explanation;
    }

    private String buildOrderAnswer(String message, OrderInfo order) {
        if (order == null) {
            if (containsAny(message, "取消", "撤销")) {
                return "通常只有待支付订单可以直接取消；如果订单已经支付，就不能直接取消，而是需要走退款申请流程。你如果提供订单号，我可以结合真实状态进一步解释。";
            }
            return "我可以先按平台规则解释订单状态：待支付可以直接取消，已支付后会进入待发货，卖家发货后进入待收货，确认收货后交易完成。你如果提供订单号，我可以结合真实状态说明。";
        }

        Integer status = order.getOrderStatus();
        if (containsAny(message, "取消", "撤销")) {
            if (status != null && status == 0) {
                return "这笔订单当前是待支付状态，按现有规则可以直接取消。";
            }
            if (status != null && status == 1) {
                return "这笔订单当前是已支付 / 待发货状态，所以不能再直接取消；按现有规则需要走退款申请流程。";
            }
            if (status != null && status == 2) {
                return "这笔订单当前已经发货，不能再直接取消；如果需要终止交易，需要先看是否符合退款处理流程。";
            }
            if (status != null && status == 5) {
                return "这笔订单当前已经在退款处理中，所以不会再走取消订单流程，后续要等卖家处理退款结果。";
            }
            if (status != null && (status == 3 || status == 4 || status == 6)) {
                return "这笔订单当前状态是" + orderStatusText(status) + "，已经不属于可直接取消的阶段。";
            }
        }

        return "这笔订单当前状态是“" + orderStatusText(status) + "”。" + buildOrderStatusExplanation(order);
    }

    private String buildRefundAnswer(OrderInfo order) {
        if (order == null) {
            return "退款规则上，已支付订单需要由买家发起退款申请，再等待卖家处理；如果订单还没支付，通常直接取消订单更合适。";
        }

        Integer status = order.getOrderStatus();
        if (status != null && status == 5) {
            return "这笔订单当前显示“退款中”，表示退款申请已经提交，正在等待卖家处理。系统现在只会保留真实退款状态解释，不会自动替你审批。";
        }
        if (status != null && status == 6) {
            return "这笔订单当前已经退款完成，交易已经关闭，商品会回到在售状态。";
        }
        if (status != null && status == 1) {
            return "这笔订单当前是已支付 / 待发货状态，按现有规则仍可以由买家发起退款申请，再等待卖家处理。";
        }
        if (status != null && status == 0) {
            return "这笔订单当前还没支付，一般不需要走退款流程，直接取消订单更合适。";
        }
        return "这笔订单当前状态是“" + orderStatusText(status) + "”，是否还能继续退款需要结合当前状态判断。";
    }

    private String buildLogisticsAnswer(OrderInfo order) {
        if (order == null) {
            return "物流解释需要结合订单状态看：卖家还没发货时不会展示完整物流；退款处理中也不会展示完整物流；发货后才会看到运单和物流进度。";
        }

        Integer status = order.getOrderStatus();
        if (status != null && status == 1) {
            return "这笔订单当前是已支付 / 待发货状态，卖家还没有发货，所以现在看不到完整物流信息。";
        }
        if (status != null && status == 5) {
            return "这笔订单当前在退款处理中，按现有页面规则不会展示完整物流信息。";
        }
        if (order.getDemoLogistics() == null) {
            return "这笔订单目前还没有可展示的物流记录，建议稍后重新进入订单详情页再看。";
        }

        return "这笔订单当前物流状态是“" + logisticsStatusText(order.getDemoLogistics().getLogisticsStage()) + "”。当前可见物流信息以订单详情页中的真实状态为准。";
    }

    private String buildRiskAnswer(OrderInfo order, CreditTransactionRiskEvent riskEvent) {
        if (riskEvent == null) {
            if (order != null) {
                return "当前这笔订单没有查到可解释的风控结果记录，我没法确认更具体的拦截或提醒原因。一般会结合实名认证、交易金额、历史成交和举报等因素综合判断。";
            }
            return "风控解释必须基于具体交易事实，我目前没有拿到你的订单或交易上下文，所以不能确认具体原因。一般会结合实名认证、交易金额、历史成交和举报等因素综合判断。";
        }

        StringBuilder answer = new StringBuilder();
        answer.append("当前链路记录到的风控结果是“").append(emptyToDefault(riskEvent.getRiskAction(), "UNKNOWN")).append("”");
        if (StringUtils.hasText(riskEvent.getRiskReasonText())) {
            answer.append("，原因说明是“").append(riskEvent.getRiskReasonText()).append("”");
        }
        if (riskEvent.getFinalComplianceScore() != null) {
            answer.append("，对应的综合分数是 ").append(riskEvent.getFinalComplianceScore());
        }
        answer.append("。这只是对结果的解释，不会直接修改订单或风控真实状态。");
        return answer.toString();
    }

    private String buildFallbackAnswer(OrderInfo order) {
        if (order != null) {
            return "我现在更适合帮助解释订单状态、退款规则、物流状态和风控结果。你这边已经关联了订单，我可以继续围绕这几个方向做说明。";
        }
        return "我现在主要能帮助解释订单状态、退款规则、物流状态和风控结果。你可以直接提问，或者带上订单号让我结合真实状态说明。";
    }

    private List<String> buildSuggestions(IssueType issueType, OrderInfo order, CreditTransactionRiskEvent riskEvent) {
        LinkedHashSet<String> suggestions = new LinkedHashSet<>();
        switch (issueType) {
            case ORDER_STATUS:
                addOrderSuggestions(suggestions, order);
                break;
            case REFUND_RULE:
                addRefundSuggestions(suggestions, order);
                break;
            case LOGISTICS_STATUS:
                addLogisticsSuggestions(suggestions, order);
                break;
            case RISK_EXPLANATION:
                addRiskSuggestions(suggestions, riskEvent);
                break;
            default:
                suggestions.add("提供订单号，我可以结合真实状态继续说明");
                suggestions.add("前往订单详情页查看当前状态");
                break;
        }
        if (suggestions.isEmpty()) {
            suggestions.add("前往订单详情页查看当前状态");
        }
        List<String> limited = new ArrayList<>(suggestions);
        return limited.size() > 3 ? limited.subList(0, 3) : limited;
    }

    private void addOrderSuggestions(LinkedHashSet<String> suggestions, OrderInfo order) {
        if (order == null) {
            suggestions.add("提供订单号，我可以结合真实状态说明");
            suggestions.add("前往订单详情页查看当前状态");
            return;
        }
        Integer status = order.getOrderStatus();
        if (status != null && status == 0) {
            suggestions.add("去订单列表取消订单");
            suggestions.add("如果继续交易，请先完成支付");
            return;
        }
        if (status != null && status == 1) {
            suggestions.add("去订单详情页申请退款");
            suggestions.add("等待卖家处理或发货");
            suggestions.add("查看交易通知");
            return;
        }
        if (status != null && status == 2) {
            suggestions.add("查看订单详情页物流进度");
            suggestions.add("收到商品后再确认收货");
            suggestions.add("查看交易通知");
            return;
        }
        if (status != null && status == 5) {
            suggestions.add("等待卖家处理");
            suggestions.add("查看交易通知");
            suggestions.add("去订单详情页核对退款原因");
            return;
        }
        suggestions.add("前往订单详情页查看当前状态");
        suggestions.add("查看交易通知");
    }

    private void addRefundSuggestions(LinkedHashSet<String> suggestions, OrderInfo order) {
        if (order == null) {
            suggestions.add("去订单详情页申请退款");
            suggestions.add("等待卖家处理");
            suggestions.add("查看交易通知");
            return;
        }
        Integer status = order.getOrderStatus();
        if (status != null && status == 1) {
            suggestions.add("去订单详情页申请退款");
            suggestions.add("提交后等待卖家处理");
            suggestions.add("查看交易通知");
            return;
        }
        if (status != null && status == 5) {
            suggestions.add("等待卖家处理");
            suggestions.add("查看交易通知");
            suggestions.add("去订单详情页查看退款原因");
            return;
        }
        if (status != null && status == 6) {
            suggestions.add("去订单详情页确认退款完成时间");
            suggestions.add("查看交易通知");
            suggestions.add("如仍想购买，可返回商品页重新下单");
            return;
        }
        if (status != null && status == 0) {
            suggestions.add("这笔订单更适合直接取消");
            suggestions.add("前往订单列表处理");
            return;
        }
        suggestions.add("前往订单详情页查看当前状态");
        suggestions.add("查看交易通知");
    }

    private void addLogisticsSuggestions(LinkedHashSet<String> suggestions, OrderInfo order) {
        if (order == null) {
            suggestions.add("提供订单号，我可以结合真实物流状态说明");
            suggestions.add("前往订单详情页查看物流信息");
            return;
        }
        Integer status = order.getOrderStatus();
        if (status != null && status == 1) {
            suggestions.add("联系卖家确认发货");
            suggestions.add("稍后再到订单详情页查看物流");
            suggestions.add("查看交易通知");
            return;
        }
        if (status != null && status == 5) {
            suggestions.add("等待卖家处理退款");
            suggestions.add("查看交易通知");
            suggestions.add("去订单详情页核对退款状态");
            return;
        }
        suggestions.add("前往订单详情页查看物流进度");
        suggestions.add("查看交易通知");
        if (status != null && status == 2) {
            suggestions.add("收到商品后再确认收货");
        }
    }

    private void addRiskSuggestions(LinkedHashSet<String> suggestions, CreditTransactionRiskEvent riskEvent) {
        if (riskEvent == null) {
            suggestions.add("提供订单号，我可以结合真实风控结果说明");
            suggestions.add("重新核对订单和账号信息");
            return;
        }
        if ("REAL_NAME_REQUIRED".equalsIgnoreCase(riskEvent.getRiskReasonCode())) {
            suggestions.add("先完成实名认证");
            suggestions.add("重新核对订单信息后再尝试");
            return;
        }
        if ("CONFIRM".equalsIgnoreCase(riskEvent.getRiskAction())) {
            suggestions.add("重新核对交易信息");
            suggestions.add("确认后再继续当前交易");
            return;
        }
        if ("BLOCK".equalsIgnoreCase(riskEvent.getRiskAction())) {
            suggestions.add("重新核对账号和交易信息");
            suggestions.add("稍后再尝试发起交易");
            return;
        }
        suggestions.add("前往订单详情页查看当前状态");
        suggestions.add("查看交易通知");
    }

    private String buildOrderStatusExplanation(OrderInfo order) {
        Integer status = order.getOrderStatus();
        if (status == null) {
            return "当前状态暂时无法确认。";
        }
        switch (status) {
            case 0:
                return "订单刚创建，还没有支付，所以可以继续付款，也可以直接取消。";
            case 1:
                return "买家已经完成支付，接下来要等卖家发货；如果不想继续交易，需要走退款申请。";
            case 2:
                return "卖家已经发货，当前主要看物流进度，收到商品后再确认收货。";
            case 3:
                return "买家已经确认收货，交易流程已经走完。";
            case 4:
                return "订单已经取消，不会再继续履约。";
            case 5:
                return "退款申请已经提交，当前要等待卖家处理。";
            case 6:
                return "退款已经完成，本次交易已经关闭。";
            default:
                return "当前状态暂时无法确认。";
        }
    }

    private String buildLogisticsVisibilityHint(OrderInfo order) {
        Integer status = order.getOrderStatus();
        if (status == null) {
            return "暂无物流信息";
        }
        if (status == 1) {
            return "卖家尚未发货，暂不展示完整物流";
        }
        if (status == 5) {
            return "退款处理中，暂不展示完整物流";
        }
        return "暂无物流信息";
    }

    private String refundStatusText(OrderInfo order) {
        if (order == null || order.getOrderStatus() == null) {
            return "未关联退款状态";
        }
        switch (order.getOrderStatus()) {
            case 5:
                return "退款处理中";
            case 6:
                return "已退款";
            case 1:
                return "可申请退款";
            default:
                return "当前无退款处理";
        }
    }

    private String orderStatusText(Integer status) {
        if (status == null) {
            return "未知状态";
        }
        switch (status) {
            case 0:
                return "待支付";
            case 1:
                return "已支付 / 待发货";
            case 2:
                return "待收货";
            case 3:
                return "交易完成";
            case 4:
                return "已取消";
            case 5:
                return "退款中";
            case 6:
                return "已退款";
            default:
                return "未知状态";
        }
    }

    private String logisticsStatusText(Integer stage) {
        if (stage == null) {
            return "暂无物流信息";
        }
        switch (stage) {
            case 0:
                return "运单已生成";
            case 1:
                return "等待揽收";
            case 2:
                return "包裹已揽收";
            case 3:
                return "运输中";
            case 4:
                return "到达目的地城市";
            case 5:
                return "派送中";
            case 6:
                return "已送达，等待确认收货";
            default:
                return "暂无物流信息";
        }
    }

    private Map<String, Object> parseRiskFeatures(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() { });
        } catch (Exception ex) {
            log.debug("Failed to parse risk feature snapshot: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }

    private String toJsonSafely(Object data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception ex) {
            log.debug("Failed to serialize AI customer service prompt data: {}", ex.getMessage());
            return "{}";
        }
    }

    private String emptyToDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value : defaultValue;
    }

    private enum IssueType {
        ORDER_STATUS("order_status"),
        REFUND_RULE("refund_rule"),
        LOGISTICS_STATUS("logistics_status"),
        RISK_EXPLANATION("risk_explanation"),
        OTHER("other");

        private final String code;

        IssueType(String code) {
            this.code = code;
        }
    }
}
