package com.cargoco.controller;

import com.cargoco.common.Result;
import com.cargoco.service.AiCustomerServiceService;
import com.cargoco.vo.AiCustomerServiceChatVO;
import lombok.Data;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/ai/customer-service")
public class AiCustomerServiceController {

    private final AiCustomerServiceService aiCustomerServiceService;

    public AiCustomerServiceController(AiCustomerServiceService aiCustomerServiceService) {
        this.aiCustomerServiceService = aiCustomerServiceService;
    }

    @PostMapping("/chat")
    public Result<AiCustomerServiceChatVO> chat(@Valid @RequestBody ChatRequest request, HttpServletRequest httpServletRequest) {
        Long userId = (Long) httpServletRequest.getAttribute("userId");
        Integer role = (Integer) httpServletRequest.getAttribute("role");
        try {
            AiCustomerServiceChatVO response = aiCustomerServiceService.chat(
                    userId,
                    role,
                    request.getMessage(),
                    request.getOrderId(),
                    request.getScene()
            );
            return Result.success(response);
        } catch (SecurityException ex) {
            return Result.error(403, ex.getMessage());
        } catch (IllegalArgumentException ex) {
            return Result.error(400, ex.getMessage());
        } catch (RuntimeException ex) {
            return Result.error(ex.getMessage());
        }
    }

    @Data
    public static class ChatRequest {
        @NotBlank(message = "咨询内容不能为空")
        private String message;

        private Long orderId;

        private String scene;
    }
}
