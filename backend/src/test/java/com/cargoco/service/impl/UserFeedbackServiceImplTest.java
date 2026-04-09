package com.cargoco.service.impl;

import com.cargoco.entity.UserFeedback;
import com.cargoco.mapper.UserFeedbackMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserFeedbackServiceImplTest {

    @Mock
    private UserFeedbackMapper userFeedbackMapper;

    private UserFeedbackServiceImpl userFeedbackService;

    @BeforeEach
    void setUp() {
        userFeedbackService = new UserFeedbackServiceImpl(userFeedbackMapper, new ObjectMapper());
    }

    @Test
    @DisplayName("create should persist feedback with default pending status and image json")
    void shouldCreateFeedbackWithNormalizedImages() {
        UserFeedback feedback = new UserFeedback();
        feedback.setUserId(101L);
        feedback.setUsername("demo_user");
        feedback.setFeedbackType(2);
        feedback.setContent("这个订单页在提交地址后偶尔会卡住，麻烦帮忙看一下。");
        feedback.setContact("demo@example.com");
        feedback.setPagePath("/order/123");
        feedback.setImageUrlList(Arrays.asList("/uploads/feedback/a.png", "/uploads/feedback/b.png"));

        doAnswer(invocation -> {
            UserFeedback inserted = invocation.getArgument(0);
            inserted.setId(9001L);
            return 1;
        }).when(userFeedbackMapper).insert(any(UserFeedback.class));

        when(userFeedbackMapper.findById(9001L)).thenAnswer(invocation -> {
            UserFeedback stored = new UserFeedback();
            stored.setId(9001L);
            stored.setUserId(feedback.getUserId());
            stored.setUsername(feedback.getUsername());
            stored.setFeedbackType(feedback.getFeedbackType());
            stored.setContent(feedback.getContent());
            stored.setContact(feedback.getContact());
            stored.setPagePath(feedback.getPagePath());
            stored.setImageUrls("[\"/uploads/feedback/a.png\",\"/uploads/feedback/b.png\"]");
            stored.setStatus(0);
            return stored;
        });

        UserFeedback created = userFeedbackService.create(feedback);

        ArgumentCaptor<UserFeedback> captor = ArgumentCaptor.forClass(UserFeedback.class);
        verify(userFeedbackMapper).insert(captor.capture());
        UserFeedback inserted = captor.getValue();
        assertEquals(0, inserted.getStatus());
        assertEquals("[\"/uploads/feedback/a.png\",\"/uploads/feedback/b.png\"]", inserted.getImageUrls());
        assertNotNull(inserted.getCreateTime());
        assertNotNull(inserted.getUpdateTime());
        assertEquals(2, created.getImageUrlList().size());
    }

    @Test
    @DisplayName("create should reject invalid content and too many images")
    void shouldRejectInvalidFeedbackPayload() {
        UserFeedback tooShort = new UserFeedback();
        tooShort.setUserId(101L);
        tooShort.setUsername("demo_user");
        tooShort.setFeedbackType(1);
        tooShort.setContent("太短了");
        tooShort.setImageUrlList(Collections.emptyList());

        assertThrows(RuntimeException.class, () -> userFeedbackService.create(tooShort));

        UserFeedback tooManyImages = new UserFeedback();
        tooManyImages.setUserId(101L);
        tooManyImages.setUsername("demo_user");
        tooManyImages.setFeedbackType(1);
        tooManyImages.setContent("页面连续刷新时会出现空白状态，点击返回后才能恢复正常。");
        tooManyImages.setImageUrlList(Arrays.asList("1.png", "2.png", "3.png", "4.png"));

        assertThrows(RuntimeException.class, () -> userFeedbackService.create(tooManyImages));
    }

    @Test
    @DisplayName("handle should update status reply and handler metadata")
    void shouldHandleFeedback() {
        UserFeedback current = new UserFeedback();
        current.setId(1201L);
        current.setStatus(0);

        UserFeedback handled = new UserFeedback();
        handled.setId(1201L);
        handled.setStatus(2);
        handled.setAdminReply("已定位并修复，请刷新后重试");
        handled.setHandlerId(88L);

        when(userFeedbackMapper.findById(1201L)).thenReturn(current, handled);

        UserFeedback result = userFeedbackService.handle(1201L, 2, "已定位并修复，请刷新后重试", 88L);

        ArgumentCaptor<UserFeedback> captor = ArgumentCaptor.forClass(UserFeedback.class);
        verify(userFeedbackMapper).update(captor.capture());
        UserFeedback updated = captor.getValue();
        assertEquals(2, updated.getStatus());
        assertEquals("已定位并修复，请刷新后重试", updated.getAdminReply());
        assertEquals(Long.valueOf(88L), updated.getHandlerId());
        assertNotNull(updated.getHandleTime());
        assertNotNull(updated.getUpdateTime());
        assertEquals(2, result.getStatus());
    }
}
