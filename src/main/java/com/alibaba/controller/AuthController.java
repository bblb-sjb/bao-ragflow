package com.alibaba.controller;

import com.alibaba.model.User;
import com.alibaba.service.UserService;
import com.alibaba.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证控制器
 * 处理用户注册和登录
 */
@RestController
@RequestMapping("/api/v1/users")
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private JwtUtils jwtUtils;

    /**
     * 用户注册
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        try {
            // 参数验证
            if (request.username() == null || request.username().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("code", 400, "message", "Username cannot be empty"));
            }
            if (request.password() == null || request.password().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("code", 400, "message", "Password cannot be empty"));
            }

            // 注册用户
            User user = userService.registerUser(request.username(), request.password());

            // 生成 Token
            String token = jwtUtils.generateToken(
                    user.getUsername(), 
                    user.getId(), 
                    user.getRole().name()
            );

            return ResponseEntity.ok(Map.of(
                    "code", 200,
                    "message", "Registration successful",
                    "data", Map.of(
                            "token", token,
                            "user", Map.of(
                                    "id", user.getId(),
                                    "username", user.getUsername(),
                                    "role", user.getRole().name()
                            )
                    )
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("code", 500, "message", "Internal server error"));
        }
    }

    /**
     * 用户登录
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        try {
            // 参数验证
            if (request.username() == null || request.username().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("code", 400, "message", "Username cannot be empty"));
            }
            if (request.password() == null || request.password().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("code", 400, "message", "Password cannot be empty"));
            }

            // 验证用户
            User user = userService.validateUser(request.username(), request.password());
            if (user == null) {
                return ResponseEntity.status(401)
                        .body(Map.of("code", 401, "message", "Invalid username or password"));
            }

            // 生成 Token
            String token = jwtUtils.generateToken(
                    user.getUsername(), 
                    user.getId(), 
                    user.getRole().name()
            );

            return ResponseEntity.ok(Map.of(
                    "code", 200,
                    "message", "Login successful",
                    "data", Map.of(
                            "token", token,
                            "user", Map.of(
                                    "id", user.getId(),
                                    "username", user.getUsername(),
                                    "role", user.getRole().name()
                            )
                    )
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("code", 500, "message", "Internal server error"));
        }
    }

    // 请求 DTO
    record RegisterRequest(String username, String password) {}
    record LoginRequest(String username, String password) {}
}