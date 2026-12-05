package com.lab.service;

// ============================================================================
// 【注解版】UserScopeService —— 「教师只能管本班学生」的唯一实现
// 关键点：前端隐藏按钮只是体验，真正的拦截全在这里。
// 本文件仅用于阅读学习，不参与编译。
// ============================================================================

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import com.lab.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 【注解】数据范围控制策略（策略模式的思想，只是实现成了普通 Service）：
 *   管理员 / 院系管理员 → 全部
 *   教师               → 本班学生 + 自己
 *   学生               → 直接 403
 */
@Service
@RequiredArgsConstructor
public class UserScopeService {

    private final UserMapper userMapper;

    /** 【注解】是不是「管理员类」角色（ADMIN 与 DEPT 在数据范围上等价） */
    public boolean isAdmin(CurrentUser op) {
        return "ADMIN".equals(op.role()) || "DEPT".equals(op.role());
    }

    /** 【注解】是不是教师 */
    public boolean isTeacher(CurrentUser op) {
        return "TEACHER".equals(op.role());
    }

    /**
     * 【注解】按数据范围 + 关键字返回可见用户。
     * 做法很直白：先查全部，再在内存里过滤（数据量小，简单可靠）。
     * 数据量大时应改成 SQL 条件（WHERE role='STUDENT' AND dept=?），这里是为了可读性。
     */
    public List<User> visibleUsers(CurrentUser op, String keyword) {
        // 【注解】学生一律拒绝：用户管理只对教师/管理员开放
        if (!isAdmin(op) && !isTeacher(op)) {
            throw new BizException(403, "没有权限查看用户列表");
        }

        List<User> all = userMapper.selectList(new LambdaQueryWrapper<User>().orderByAsc(User::getId));
        // 【注解】查出操作人自己，为了拿他自己的 dept（班级）做比对
        User self = userMapper.selectById(op.id());
        List<User> result = new ArrayList<>();

        for (User u : all) {
            if (!isAdmin(op)) {
                // 【注解】教师分支：只保留「本班学生」和「自己」
                // 两个条件用 && 连接，缺一不可：
                //   1) 目标是学生（不能看到别的老师）
                //   2) 目标班级 == 自己的班级
                boolean ownStudent = "STUDENT".equals(u.getRole()) && self != null
                        && Objects.equals(self.getDept(), u.getDept());
                boolean isSelf = u.getId().equals(op.id());
                if (!ownStudent && !isSelf) {
                    continue;   // 其他一律跳过
                }
            }

            // 【注解】关键字搜索：姓名 / 用户名 / 班级 三个字段「或」匹配
            // 注意：搜索是在范围过滤「之后」做的，所以教师搜别班学生永远是 0 条
            if (keyword != null && !keyword.isBlank()) {
                String k = keyword.trim().toLowerCase();
                String name = u.getRealName() == null ? "" : u.getRealName().toLowerCase();
                String uname = u.getUsername() == null ? "" : u.getUsername().toLowerCase();
                String dept = u.getDept() == null ? "" : u.getDept().toLowerCase();
                if (!name.contains(k) && !uname.contains(k) && !dept.contains(k)) {
                    continue;
                }
            }

            // 【注解】安全细节：密码哈希绝不能返回给前端
            u.setPassword(null);
            result.add(u);
        }
        return result;
    }

    /**
     * 【注解】写操作的统一守卫：能不能动这个目标用户？
     * 调用方（改状态/改学分/重置密码/改班级/删除/导入）第一行都调它，
     * 所以「越权」在这一处被集中拦下，不用每个接口重复写。
     */
    public void assertCanManage(CurrentUser op, User target) {
        if (target == null) {
            throw new BizException(404, "用户不存在");
        }
        // 【注解】管理员：直接放行
        if (isAdmin(op)) {
            return;
        }
        // 【注解】既不是管理员也不是教师 → 403（例如学生想改别人）
        if (!isTeacher(op)) {
            throw new BizException(403, "没有权限管理该用户");
        }
        // 【注解】教师三条底线：
        //   1) 不能动管理员账号
        if ("ADMIN".equals(target.getRole()) || "DEPT".equals(target.getRole())) {
            throw new BizException(403, "教师不能管理管理员账号");
        }
        //   2) 只能动学生（不能动其他老师）
        if (!"STUDENT".equals(target.getRole())) {
            throw new BizException(403, "教师只能管理学生账号");
        }
        //   3) 只能动本班学生
        User self = userMapper.selectById(op.id());
        if (self == null || !Objects.equals(self.getDept(), target.getDept())) {
            throw new BizException(403, "只能管理本班学生（你所在的班级：" +
                    (self == null ? "未设置" : self.getDept()) + "）");
        }
    }

    /** 【注解】取教师的班级名；导入学生时用它作为默认归属班级 */
    public String teacherDept(CurrentUser op) {
        User self = userMapper.selectById(op.id());
        return self == null ? null : self.getDept();
    }
}

// ============================================================================
// 【为什么不在前端做权限就够了？】
// 前端拿到的 JSON 是能被 F12 修改、能被 Postman 直接调接口绕过的。
// 所以：前端只做「显示/隐藏」，后端必须做「拒绝」。
// 答辩时可以这样讲：这是我理解的「不可信客户端」原则。
// ============================================================================
