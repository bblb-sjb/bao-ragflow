package com.alibaba.service;

import com.alibaba.model.User;
import com.alibaba.repository.UserRepository;
import com.alibaba.utils.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 用户服务类
 * 处理用户注册、登录等业务逻辑
 */
@Service
public class UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    @Autowired
    private UserRepository userRepository;


    /**
     * 注册新用户
     *
     * @param username 用户名
     * @param password 密码
     * @throws RuntimeException 如果用户名已存在
     */
    @Transactional
    public User registerUser(String username, String password) {
        // 检查用户名是否已存在
        if (userRepository.findByUsername(username).isPresent()) {
            throw new RuntimeException("Username already exists");
        }

        // 创建新用户
        User user = new User();
        user.setUsername(username);
        user.setPassword(PasswordUtil.encode(password)); // 加密密码
        user.setRole(User.Role.USER); // 默认角色为普通用户

        User savedUser = userRepository.save(user);
        logger.info("User registered successfully: {}", username);
        return savedUser;
    }

    /**
     * 验证用户登录
     *
     * @param username 用户名
     * @param password 密码
     * @return 用户对象，如果验证失败返回 null
     */
    public User validateUser(String username, String password) {
        Optional<User> userOpt = userRepository.findByUsername(username);
        
        if (userOpt.isEmpty()) {
            logger.warn("User not found: {}", username);
            return null;
        }

        User user = userOpt.get();
        
        // 验证密码
        if (!PasswordUtil.matches(password, user.getPassword())) {
            logger.warn("Invalid password for user: {}", username);
            return null;
        }

        logger.info("User authenticated successfully: {}", username);
        return user;
    }

    /**
     * 根据用户名查找用户
     *
     * @param username 用户名
     * @return 用户对象
     */
    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

}