package com.cargoco.service.impl;

import com.cargoco.entity.User;
import com.cargoco.mapper.UserMapper;
import com.cargoco.utils.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class UserServiceImplTest {

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    @DisplayName("注册缺少真实姓名时失败")
    public void shouldFailRegisterWhenRealNameMissing() {
        User user = new User();
        user.setUsername("new_user");
        user.setPassword("123456");
        user.setIdCard("420101199001019999");

        RuntimeException exception = assertThrows(RuntimeException.class, () -> userService.register(user));

        assertEquals("请输入真实姓名", exception.getMessage());
        verify(userMapper, never()).insert(any());
    }

    @Test
    @DisplayName("注册身份证号重复时失败")
    public void shouldFailRegisterWhenIdCardDuplicated() {
        User user = new User();
        user.setUsername("new_user");
        user.setPassword("123456");
        user.setRealName("测试用户");
        user.setIdCard("420101199001019999");

        User existing = new User();
        existing.setId(10L);
        when(userMapper.findByIdCard("420101199001019999")).thenReturn(existing);

        RuntimeException exception = assertThrows(RuntimeException.class, () -> userService.register(user));

        assertEquals("该身份证号已完成绑定，请更换后重试", exception.getMessage());
        verify(userMapper, never()).insert(any());
    }

    @Test
    @DisplayName("注册成功时写入实名字段")
    public void shouldPersistRealNameFieldsWhenRegistering() {
        User user = new User();
        user.setUsername("new_user");
        user.setPassword("123456");
        user.setRealName("测试用户");
        user.setIdCard("420101199001019999");

        doAnswer(invocation -> {
            User arg = invocation.getArgument(0);
            arg.setId(100L);
            return 1;
        }).when(userMapper).insert(any(User.class));

        User registered = userService.register(user);

        assertEquals("测试用户", registered.getRealName());
        assertEquals("420101199001019999", registered.getIdCard());
        verify(userMapper).insert(any(User.class));
    }
}