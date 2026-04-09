package com.cargoco.mapper;

import com.cargoco.entity.UserFeedback;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserFeedbackMapper {
    UserFeedback findById(@Param("id") Long id);
    int insert(UserFeedback feedback);
    int update(UserFeedback feedback);
    List<UserFeedback> findList(@Param("status") Integer status,
                                @Param("feedbackType") Integer feedbackType,
                                @Param("usernameKeyword") String usernameKeyword);
}
