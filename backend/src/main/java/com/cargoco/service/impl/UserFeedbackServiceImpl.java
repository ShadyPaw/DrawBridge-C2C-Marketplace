package com.cargoco.service.impl;

import com.cargoco.common.PageResult;
import com.cargoco.entity.UserFeedback;
import com.cargoco.mapper.UserFeedbackMapper;
import com.cargoco.service.UserFeedbackService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserFeedbackServiceImpl implements UserFeedbackService {

    private final UserFeedbackMapper userFeedbackMapper;
    private final ObjectMapper objectMapper;

    public UserFeedbackServiceImpl(UserFeedbackMapper userFeedbackMapper, ObjectMapper objectMapper) {
        this.userFeedbackMapper = userFeedbackMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public UserFeedback create(UserFeedback feedback) {
        validateCreate(feedback);

        feedback.setContent(feedback.getContent().trim());
        feedback.setContact(trimToNull(feedback.getContact()));
        feedback.setPagePath(trimToNull(feedback.getPagePath()));
        feedback.setImageUrlList(normalizeImageUrls(feedback.getImageUrlList()));
        feedback.setImageUrls(writeImageUrls(feedback.getImageUrlList()));
        feedback.setStatus(0);
        feedback.setCreateTime(new Date());
        feedback.setUpdateTime(new Date());
        userFeedbackMapper.insert(feedback);
        return getById(feedback.getId());
    }

    @Override
    public PageResult<UserFeedback> getList(Integer status, Integer feedbackType, String usernameKeyword, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<UserFeedback> list = userFeedbackMapper.findList(status, feedbackType, trimToNull(usernameKeyword));
        list.forEach(this::hydrateImageUrls);
        PageInfo<UserFeedback> pageInfo = new PageInfo<>(list);
        return new PageResult<>(pageInfo.getTotal(), pageInfo.getList(), pageNum, pageSize);
    }

    @Override
    public UserFeedback getById(Long id) {
        UserFeedback feedback = userFeedbackMapper.findById(id);
        if (feedback == null) {
            return null;
        }
        return hydrateImageUrls(feedback);
    }

    @Override
    public UserFeedback handle(Long id, Integer status, String adminReply, Long handlerId) {
        if (id == null) {
            throw new RuntimeException("反馈编号不能为空");
        }
        if (handlerId == null) {
            throw new RuntimeException("处理人不能为空");
        }
        if (status == null || status < 0 || status > 3) {
            throw new RuntimeException("反馈状态不合法");
        }

        UserFeedback current = userFeedbackMapper.findById(id);
        if (current == null) {
            throw new RuntimeException("反馈不存在");
        }

        String normalizedReply = trimToNull(adminReply);
        if (normalizedReply != null && normalizedReply.length() > 1000) {
            throw new RuntimeException("处理备注不能超过1000个字符");
        }

        UserFeedback update = new UserFeedback();
        update.setId(id);
        update.setStatus(status);
        update.setAdminReply(normalizedReply);
        update.setHandlerId(handlerId);
        update.setHandleTime(new Date());
        update.setUpdateTime(new Date());
        userFeedbackMapper.update(update);
        return getById(id);
    }

    private void validateCreate(UserFeedback feedback) {
        if (feedback == null) {
            throw new RuntimeException("反馈内容不能为空");
        }
        if (feedback.getUserId() == null) {
            throw new RuntimeException("用户信息不能为空");
        }
        if (trimToNull(feedback.getUsername()) == null) {
            throw new RuntimeException("用户名不能为空");
        }
        if (feedback.getFeedbackType() == null || feedback.getFeedbackType() < 1 || feedback.getFeedbackType() > 4) {
            throw new RuntimeException("反馈类型不合法");
        }
        String content = trimToNull(feedback.getContent());
        if (content == null || content.length() < 10 || content.length() > 300) {
            throw new RuntimeException("反馈内容长度需控制在10到300字之间");
        }
        String contact = trimToNull(feedback.getContact());
        if (contact != null && contact.length() > 100) {
            throw new RuntimeException("联系方式不能超过100个字符");
        }
        String pagePath = trimToNull(feedback.getPagePath());
        if (pagePath != null && pagePath.length() > 255) {
            throw new RuntimeException("来源页面路径不能超过255个字符");
        }
        normalizeImageUrls(feedback.getImageUrlList());
    }

    private List<String> normalizeImageUrls(List<String> imageUrlList) {
        if (imageUrlList == null || imageUrlList.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> normalized = imageUrlList.stream()
                .map(this::trimToNull)
                .filter(url -> url != null)
                .distinct()
                .collect(Collectors.toList());
        if (normalized.size() > 3) {
            throw new RuntimeException("最多上传3张反馈图片");
        }
        return normalized;
    }

    private String writeImageUrls(List<String> imageUrlList) {
        try {
            return objectMapper.writeValueAsString(imageUrlList == null ? Collections.emptyList() : imageUrlList);
        } catch (Exception e) {
            throw new RuntimeException("反馈图片保存失败");
        }
    }

    private UserFeedback hydrateImageUrls(UserFeedback feedback) {
        if (feedback == null) {
            return null;
        }
        if (trimToNull(feedback.getImageUrls()) == null) {
            feedback.setImageUrlList(new ArrayList<>());
            return feedback;
        }
        try {
            feedback.setImageUrlList(objectMapper.readValue(feedback.getImageUrls(), new TypeReference<List<String>>() {}));
        } catch (Exception e) {
            feedback.setImageUrlList(new ArrayList<>());
        }
        return feedback;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
