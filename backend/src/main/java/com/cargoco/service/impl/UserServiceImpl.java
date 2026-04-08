package com.cargoco.service.impl;

import com.cargoco.common.PageResult;
import com.cargoco.entity.User;
import com.cargoco.mapper.UserMapper;
import com.cargoco.service.UserService;
import com.cargoco.utils.JwtUtil;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserMapper userMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public Map<String, Object> login(String username, String password) {
        if (username != null) {
            username = username.trim();
        }
        User user = userMapper.findByUsername(username);
        if (user == null) {
            throw new RuntimeException("用户名不存在");
        }
        if (user.getStatus() == 0) {
            throw new RuntimeException("账号已被禁用，请联系管理员");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("密码错误");
        }

        User updateUser = new User();
        updateUser.setId(user.getId());
        updateUser.setLastLoginTime(new Date());
        userMapper.update(updateUser);

        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());

        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        user.setPassword(null);
        result.put("user", user);
        return result;
    }

    @Override
    public User register(User user) {
        if (user.getUsername() != null) {
            user.setUsername(user.getUsername().trim());
        }
        if (user.getPhone() != null) {
            user.setPhone(trimToNull(user.getPhone()));
        }
        user.setRealName(trimToNull(user.getRealName()));
        user.setIdCard(trimToNull(user.getIdCard()));

        if (user.getUsername() == null || user.getUsername().isEmpty()) {
            throw new RuntimeException("请输入用户名");
        }
        if (user.getPassword() == null || user.getPassword().trim().isEmpty()) {
            throw new RuntimeException("请输入密码");
        }
        if (user.getRealName() == null) {
            throw new RuntimeException("请输入真实姓名");
        }
        if (user.getIdCard() == null) {
            throw new RuntimeException("请输入身份证号");
        }

        if (userMapper.findByUsername(user.getUsername()) != null) {
            throw new RuntimeException("用户名已存在");
        }
        if (user.getPhone() != null && userMapper.findByPhone(user.getPhone()) != null) {
            throw new RuntimeException("手机号已被注册");
        }
        if (userMapper.findByIdCard(user.getIdCard()) != null) {
            throw new RuntimeException("该身份证号已完成绑定，请更换后重试");
        }

        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setStatus(1);
        user.setRole(0);
        user.setCreditScore(100);
        user.setUserLevel(1);
        if (user.getNickname() == null || user.getNickname().isEmpty()) {
            user.setNickname("用户" + System.currentTimeMillis() % 100000);
        }
        userMapper.insert(user);

        User identitySync = new User();
        identitySync.setId(user.getId());
        identitySync.setRealName(user.getRealName());
        identitySync.setIdCard(user.getIdCard());
        userMapper.update(identitySync);

        User savedUser = getUserById(user.getId());
        if (savedUser != null) {
            return savedUser;
        }

        user.setPassword(null);
        return user;
    }

    @Override
    public User getUserById(Long id) {
        User user = userMapper.findById(id);
        if (user != null) {
            user.setPassword(null);
        }
        return user;
    }

    @Override
    public User getUserByUsername(String username) {
        User user = userMapper.findByUsername(username);
        if (user != null) {
            user.setPassword(null);
        }
        return user;
    }

    @Override
    public User updateUser(User user) {
        user.setRealName(trimToNull(user.getRealName()));
        user.setIdCard(trimToNull(user.getIdCard()));
        if (user.getPhone() != null && user.getPhone().trim().isEmpty()) {
            user.setPhone(null);
        }
        if (user.getIdCard() != null) {
            User existed = userMapper.findByIdCard(user.getIdCard());
            if (existed != null && !existed.getId().equals(user.getId())) {
                throw new RuntimeException("璇ヨ韩浠借瘉鍙峰凡瀹屾垚缁戝畾锛岃鏇存崲鍚庨噸璇?");
            }
        }
        userMapper.update(user);
        return getUserById(user.getId());
    }

    @Override
    public void updatePassword(Long id, String oldPassword, String newPassword) {
        User user = userMapper.findById(id);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new RuntimeException("原密码错误");
        }
        userMapper.updatePassword(id, passwordEncoder.encode(newPassword));
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        userMapper.updateStatus(id, status);
    }

    @Override
    public PageResult<User> getUserList(String keyword, Integer status, Integer role, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<User> list = userMapper.findList(keyword, status, role);
        list.forEach(u -> u.setPassword(null));
        PageInfo<User> pageInfo = new PageInfo<>(list);
        return new PageResult<>(pageInfo.getTotal(), pageInfo.getList(), pageNum, pageSize);
    }

    @Override
    public Long countAll() {
        return userMapper.countAll();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
