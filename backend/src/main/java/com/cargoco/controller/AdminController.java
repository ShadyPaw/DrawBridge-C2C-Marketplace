package com.cargoco.controller;

import com.cargoco.common.PageResult;
import com.cargoco.common.Result;
import com.cargoco.entity.*;
import com.cargoco.service.*;
import com.cargoco.vo.AdminOrderDetailVO;
import com.cargoco.vo.UserVO;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserService userService;
    private final ProductService productService;
    private final OrderService orderService;
    private final ReportService reportService;
    private final NoticeService noticeService;
    private final UserFeedbackService userFeedbackService;
    private final CategoryService categoryService;
    private final RiskInferenceService riskInferenceService;
    private final DataInitService dataInitService;
    private final CreditRecordService creditRecordService;
    private final OrderDemoLogisticsService orderDemoLogisticsService;
    private final CreditTransactionRiskEventService creditTransactionRiskEventService;

    public AdminController(UserService userService,
                           ProductService productService,
                           OrderService orderService,
                           ReportService reportService,
                           NoticeService noticeService,
                           UserFeedbackService userFeedbackService,
                           CategoryService categoryService,
                           RiskInferenceService riskInferenceService,
                           DataInitService dataInitService,
                           CreditRecordService creditRecordService,
                           OrderDemoLogisticsService orderDemoLogisticsService,
                           CreditTransactionRiskEventService creditTransactionRiskEventService) {
        this.userService = userService;
        this.productService = productService;
        this.orderService = orderService;
        this.reportService = reportService;
        this.noticeService = noticeService;
        this.userFeedbackService = userFeedbackService;
        this.categoryService = categoryService;
        this.riskInferenceService = riskInferenceService;
        this.dataInitService = dataInitService;
        this.creditRecordService = creditRecordService;
        this.orderDemoLogisticsService = orderDemoLogisticsService;
        this.creditTransactionRiskEventService = creditTransactionRiskEventService;
    }

    @PostMapping("/init-data")
    public Result<?> initData() {
        dataInitService.initCommunityData();
        return Result.success("社区生态数据初始化成功", null);
    }

    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        Map<String, Object> data = new HashMap<>();
        data.put("userCount", userService.countAll());
        data.put("productCount", productService.countAll());
        data.put("orderCount", orderService.countAll());
        data.put("pendingAudit", productService.countByStatus(0));
        data.put("pendingReport", reportService.countByStatus(0));
        data.put("completedOrders", orderService.countByStatus(3));
        return Result.success(data);
    }

    @GetMapping("/user/list")
    public Result<PageResult<UserVO>> userList(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) Integer status,
                                               @RequestParam(defaultValue = "1") Integer pageNum,
                                               @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<User> pageResult = userService.getUserList(keyword, status, null, pageNum, pageSize);
        List<UserVO> voList = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (User user : pageResult.getList()) {
            UserVO vo = new UserVO();
            BeanUtils.copyProperties(user, vo);
            float registerDays = (float) ((now - user.getCreateTime().getTime()) / (1000 * 60 * 60 * 24));
            float productCount = (float) productService.getByUserId(user.getId()).size();
            float reportCount = 0.0f;
            float score = riskInferenceService.predictRiskScore(registerDays, productCount, reportCount, 300.0f);
            vo.setRiskScore(score);
            voList.add(vo);
        }
        return Result.success(new PageResult<>(pageResult.getTotal(), voList, pageResult.getPageNum(), pageResult.getPageSize()));
    }

    @PutMapping("/user/status/{id}")
    public Result<?> updateUserStatus(@PathVariable Long id, @RequestParam Integer status) {
        userService.updateStatus(id, status);
        return Result.success(status == 0 ? "已禁用" : "已启用", null);
    }

    @GetMapping("/product/list")
    public Result<PageResult<Product>> productList(@RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer auditStatus,
                                                   @RequestParam(defaultValue = "1") Integer pageNum,
                                                   @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(productService.getList(keyword, null, null, auditStatus, null, null, null, null, null, pageNum, pageSize));
    }

    @PutMapping("/product/audit/{id}")
    public Result<?> auditProduct(@PathVariable Long id, @RequestBody Map<String, Object> params, HttpServletRequest request) {
        Long adminId = (Long) request.getAttribute("userId");
        Integer auditStatus = Integer.parseInt(params.get("auditStatus").toString());
        String auditRemark = (String) params.get("auditRemark");
        productService.audit(id, auditStatus, auditRemark, adminId);
        return Result.success(auditStatus == 1 ? "审核通过" : "审核拒绝", null);
    }

    @DeleteMapping("/product/delete/{id}")
    public Result<?> deleteProduct(@PathVariable Long id) {
        productService.delete(id);
        return Result.success("商品删除成功", null);
    }

    @GetMapping("/order/list")
    public Result<PageResult<OrderInfo>> orderList(@RequestParam(required = false) Integer orderStatus,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(defaultValue = "1") Integer pageNum,
                                                   @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(orderService.getAllOrders(orderStatus, keyword, pageNum, pageSize));
    }

    @DeleteMapping("/order/delete/{id}")
    public Result<?> deleteOrder(@PathVariable Long id) {
        orderService.deleteOrder(id);
        return Result.success("订单删除成功", null);
    }

    @GetMapping("/order/detail/{id}")
    public Result<AdminOrderDetailVO> orderDetail(@PathVariable Long id) {
        OrderInfo order = orderService.getAdminDetail(id);
        if (order == null) {
            return Result.error(404, "Order not found");
        }

        AdminOrderDetailVO detail = new AdminOrderDetailVO();
        BeanUtils.copyProperties(order, detail);

        Product product = order.getProductId() == null ? null : productService.getById(order.getProductId());
        detail.setProductStatus(product == null ? null : product.getProductStatus());
        detail.setLogisticsSummary(buildLogisticsSummary(order));
        detail.setRiskSummary(buildRiskSummary(order.getId()));
        return Result.success(detail);
    }

    @GetMapping("/report/list")
    public Result<PageResult<Report>> reportList(@RequestParam(required = false) Integer handleStatus,
                                                 @RequestParam(required = false) Integer targetType,
                                                 @RequestParam(defaultValue = "1") Integer pageNum,
                                                 @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(reportService.getList(handleStatus, targetType, pageNum, pageSize));
    }

    @PutMapping("/report/handle/{id}")
    public Result<Report> handleReport(@PathVariable Long id, @RequestBody Map<String, Object> params, HttpServletRequest request) {
        Long adminId = (Long) request.getAttribute("userId");
        Integer handleStatus = Integer.parseInt(params.get("handleStatus").toString());
        String handleResult = (String) params.get("handleResult");
        Report handled = reportService.handle(id, handleStatus, handleResult, adminId);
        return Result.success("处理成功", handled);
    }

    @GetMapping("/risk-audit/list")
    public Result<PageResult<CreditRecord>> riskAuditList(@RequestParam(required = false) String requestId,
                                                          @RequestParam(defaultValue = "1") Integer pageNum,
                                                          @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(creditRecordService.getRiskAuditList(requestId, pageNum, pageSize));
    }

    @GetMapping("/notice/list")
    public Result<PageResult<Notice>> noticeList(@RequestParam(required = false) Integer type,
                                                 @RequestParam(defaultValue = "1") Integer pageNum,
                                                 @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(noticeService.getAll(1, pageNum, pageSize));
    }

    @GetMapping("/feedback/list")
    public Result<PageResult<UserFeedback>> feedbackList(@RequestParam(required = false) Integer status,
                                                         @RequestParam(required = false) Integer feedbackType,
                                                         @RequestParam(required = false) String usernameKeyword,
                                                         @RequestParam(defaultValue = "1") Integer pageNum,
                                                         @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(userFeedbackService.getList(status, feedbackType, usernameKeyword, pageNum, pageSize));
    }

    @GetMapping("/feedback/{id}")
    public Result<UserFeedback> feedbackDetail(@PathVariable Long id) {
        UserFeedback feedback = userFeedbackService.getById(id);
        if (feedback == null) {
            return Result.error(404, "反馈不存在");
        }
        return Result.success(feedback);
    }

    @PostMapping("/feedback/handle")
    public Result<UserFeedback> handleFeedback(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        try {
            Long handlerId = (Long) request.getAttribute("userId");
            Long id = params.get("id") == null ? null : Long.valueOf(params.get("id").toString());
            Integer status = params.get("status") == null ? null : Integer.valueOf(params.get("status").toString());
            String adminReply = params.get("adminReply") == null ? null : params.get("adminReply").toString();
            return Result.success("处理成功", userFeedbackService.handle(id, status, adminReply, handlerId));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/notice/add")
    public Result<Notice> addNotice(@RequestBody Notice notice, HttpServletRequest request) {
        Long adminId = (Long) request.getAttribute("userId");
        notice.setType(1);
        notice.setSenderId(adminId);
        return Result.success("发布成功", noticeService.add(notice));
    }

    @PutMapping("/notice/update")
    public Result<Notice> updateNotice(@RequestBody Notice notice) {
        Notice existing = notice.getId() == null ? null : noticeService.getById(notice.getId());
        if (existing == null) {
            return Result.error(404, "公告不存在");
        }
        if (!Integer.valueOf(1).equals(existing.getType())) {
            return Result.error("交易通知不允许在公告管理中编辑");
        }
        notice.setType(1);
        return Result.success("更新成功", noticeService.update(notice));
    }

    @DeleteMapping("/notice/delete/{id}")
    public Result<?> deleteNotice(@PathVariable Long id) {
        Notice existing = noticeService.getById(id);
        if (existing == null) {
            return Result.error(404, "公告不存在");
        }
        if (!Integer.valueOf(1).equals(existing.getType())) {
            return Result.error("交易通知不允许在公告管理中删除");
        }
        noticeService.delete(id);
        return Result.success("删除成功", null);
    }

    @PostMapping("/category/add")
    public Result<Category> addCategory(@RequestBody Category category) {
        return Result.success("添加成功", categoryService.add(category));
    }

    @PutMapping("/category/update")
    public Result<Category> updateCategory(@RequestBody Category category) {
        return Result.success("更新成功", categoryService.update(category));
    }

    @DeleteMapping("/category/delete/{id}")
    public Result<?> deleteCategory(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.success("删除成功", null);
    }
    private AdminOrderDetailVO.LogisticsSummary buildLogisticsSummary(OrderInfo order) {
        AdminOrderDetailVO.LogisticsSummary summary = new AdminOrderDetailVO.LogisticsSummary();
        if (order == null || order.getId() == null) {
            return summary;
        }

        OrderDemoLogistics logistics = orderDemoLogisticsService.getByOrderId(order.getId());
        if (logistics == null) {
            return summary;
        }

        summary.setExists(true);
        summary.setLogisticsStage(logistics.getLogisticsStage());
        summary.setLogisticsStatusText(resolveLogisticsStatusText(logistics.getLogisticsStage()));
        summary.setOriginCity(logistics.getOriginCity());
        summary.setDestinationCity(logistics.getDestinationCity());
        summary.setLastAdvancedAt(logistics.getLastAdvancedAt());
        summary.setCreateTime(logistics.getCreateTime());
        if (order.getShipTime() != null) {
            summary.setCarrierName(logistics.getCarrierName());
            summary.setTrackingNo(logistics.getTrackingNo());
        }
        return summary;
    }

    private AdminOrderDetailVO.RiskSummary buildRiskSummary(Long orderId) {
        AdminOrderDetailVO.RiskSummary summary = new AdminOrderDetailVO.RiskSummary();
        CreditTransactionRiskEvent event = creditTransactionRiskEventService.findLatestByOrderId(orderId);
        if (event == null) {
            return summary;
        }

        summary.setHasFinalRiskEvent(true);
        summary.setRequestId(event.getRequestId());
        summary.setRiskAction(event.getRiskAction());
        summary.setRiskReasonCode(event.getRiskReasonCode());
        summary.setRiskReasonText(event.getRiskReasonText());
        summary.setFinalComplianceScore(event.getFinalComplianceScore());
        summary.setRiskLevel(event.getRiskLevel());
        summary.setCreateTime(event.getCreateTime());
        return summary;
    }

    private String resolveLogisticsStatusText(Integer stage) {
        if (stage == null) {
            return "No logistics yet";
        }
        switch (stage) {
            case 0:
                return "Waybill created";
            case 1:
                return "Waiting for pickup";
            case 2:
                return "Picked up";
            case 3:
                return "In transit";
            case 4:
                return "Reached destination city";
            case 5:
                return "Out for delivery";
            case 6:
                return "Delivered, awaiting receipt";
            default:
                return "No logistics yet";
        }
    }
}
