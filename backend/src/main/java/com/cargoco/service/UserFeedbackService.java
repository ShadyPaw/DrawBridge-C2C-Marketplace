package com.cargoco.service;

import com.cargoco.common.PageResult;
import com.cargoco.entity.UserFeedback;

public interface UserFeedbackService {
    UserFeedback create(UserFeedback feedback);
    PageResult<UserFeedback> getList(Integer status, Integer feedbackType, String usernameKeyword, Integer pageNum, Integer pageSize);
    UserFeedback getById(Long id);
    UserFeedback handle(Long id, Integer status, String adminReply, Long handlerId);
}
