package com.lab.controller;

import com.lab.common.BizException;
import com.lab.security.CurrentUser;

import java.util.Set;

/** 控制器里复用的角色判断 */
final class Permission {
    private Permission() {
    }

    static CurrentUser staff() {
        CurrentUser u = com.lab.security.UserContext.require();
        if (!Set.of("TEACHER", "ADMIN", "DEPT").contains(u.role())) {
            throw new BizException(403, "需要教师或管理员权限");
        }
        return u;
    }

    static CurrentUser admin() {
        CurrentUser u = com.lab.security.UserContext.require();
        if (!Set.of("ADMIN", "DEPT").contains(u.role())) {
            throw new BizException(403, "需要管理员权限");
        }
        return u;
    }
}