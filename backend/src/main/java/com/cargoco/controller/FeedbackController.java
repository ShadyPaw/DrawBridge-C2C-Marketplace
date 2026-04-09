package com.cargoco.controller;

import com.cargoco.common.Result;
import com.cargoco.entity.UserFeedback;
import com.cargoco.service.UserFeedbackService;
import lombok.Data;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    private final UserFeedbackService userFeedbackService;

    public FeedbackController(UserFeedbackService userFeedbackService) {
        this.userFeedbackService = userFeedbackService;
    }

    @Data
    public static class CreateFeedbackRequest {
        @NotNull(message = "反馈类型不能为空")
        @Min(value = 1, message = "反馈类型不合法")
        @Max(value = 4, message = "反馈类型不合法")
        private Integer feedbackType;

        @NotBlank(message = "反馈内容不能为空")
        @Size(min = 10, max = 300, message = "反馈内容长度需控制在10到300字之间")
        private String content;

        @Size(max = 100, message = "联系方式不能超过100个字符")
        private String contact;

        @Size(max = 255, message = "来源页面路径不能超过255个字符")
        private String pagePath;

        @Size(max = 3, message = "最多上传3张反馈图片")
        private List<String> imageUrls;
    }

    @PostMapping("/create")
    public Result<UserFeedback> create(@Valid @RequestBody CreateFeedbackRequest request, HttpServletRequest httpServletRequest) {
        try {
            Long userId = (Long) httpServletRequest.getAttribute("userId");
            String username = (String) httpServletRequest.getAttribute("username");
            if (userId == null || username == null) {
                return Result.error("请先登录");
            }

            UserFeedback feedback = new UserFeedback();
            feedback.setUserId(userId);
            feedback.setUsername(username);
            feedback.setFeedbackType(request.getFeedbackType());
            feedback.setContent(request.getContent());
            feedback.setContact(request.getContact());
            feedback.setPagePath(request.getPagePath());
            feedback.setImageUrlList(request.getImageUrls() == null ? Collections.emptyList() : request.getImageUrls());
            return Result.success("反馈已提交，请等待管理员处理", userFeedbackService.create(feedback));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
}
