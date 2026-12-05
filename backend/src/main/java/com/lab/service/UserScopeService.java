package com.lab.service;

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
 * 用户数据范围控制。
 *
 * 规则：
 *  - 管理员 / 院系管理员：可查看与操作全部用户；
 *  - 教师：只能查看与操作「自己所在班级（dept）的学生」，外加自己；
 *  - 学生：不能进入用户管理。
 */
@Service
@RequiredArgsConstructor
public class UserScopeService {

    private final UserMapper userMapper;

    public boolean isAdmin(CurrentUser op) {
        return "ADMIN".equals(op.role()) || "DEPT".equals(op.role());
    }

    public boolean isTeacher(CurrentUser op) {
        return "TEACHER".equals(op.role());
    }

    /** 按数据范围 + 关键字（姓名/用户名/班级）查询可见用户 */
    public List<User> visibleUsers(CurrentUser op, String keyword) {
        if (!isAdmin(op) && !isTeacher(op)) {
            throw new BizException(403, "没有权限查看用户列表");
        }

        List<User> all = userMapper.selectList(new LambdaQueryWrapper<User>().orderByAsc(User::getId));
        User self = userMapper.selectById(op.id());
        List<User> result = new ArrayList<>();

        for (User u : all) {
            if (!isAdmin(op)) {
                // 教师：本班学生 + 自己
                boolean ownStudent = "STUDENT".equals(u.getRole()) && self != null
                        && Objects.equals(self.getDept(), u.getDept());
                boolean isSelf = u.getId().equals(op.id());
                if (!ownStudent && !isSelf) {
                    continue;
                }
            }
            if (keyword != null && !keyword.isBlank()) {
                String k = keyword.trim().toLowerCase();
                String name = u.getRealName() == null ? "" : u.getRealName().toLowerCase();
                String uname = u.getUsername() == null ? "" : u.getUsername().toLowerCase();
                String dept = u.getDept() == null ? "" : u.getDept().toLowerCase();
                if (!name.contains(k) && !uname.contains(k) && !dept.contains(k)) {
                    continue;
                }
            }
            u.setPassword(null);
            result.add(u);
        }
        return result;
    }

    /** 校验操作人是否有权管理目标用户，无权则抛 403 */
    public void assertCanManage(CurrentUser op, User target) {
        if (target == null) {
            throw new BizException(404, "用户不存在");
        }
        if (isAdmin(op)) {
            return;
        }
        if (!isTeacher(op)) {
            throw new BizException(403, "没有权限管理该用户");
        }
        if ("ADMIN".equals(target.getRole()) || "DEPT".equals(target.getRole())) {
            throw new BizException(403, "教师不能管理管理员账号");
        }
        if (!"STUDENT".equals(target.getRole())) {
            throw new BizException(403, "教师只能管理学生账号");
        }
        User self = userMapper.selectById(op.id());
        if (self == null || !Objects.equals(self.getDept(), target.getDept())) {
            throw new BizException(403, "只能管理本班学生（你所在的班级：" +
                    (self == null ? "未设置" : self.getDept()) + "）");
        }
    }

    /** 教师的班级名（导入时作为默认班级） */
    public String teacherDept(CurrentUser op) {
        User self = userMapper.selectById(op.id());
        return self == null ? null : self.getDept();
    }
}
