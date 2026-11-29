package com.lab.security;

/** 当前登录用户（从 JWT 解出，放 ThreadLocal） */
public record CurrentUser(Long id, String username, String role) {
}