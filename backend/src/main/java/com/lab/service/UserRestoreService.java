package com.lab.service;

import com.lab.common.BizException;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 恢复被逻辑删除的账号。
 * 逻辑删除（deleted=1）的账号仍占用用户名唯一索引，无法直接重新注册，
 * 所以这里用原生 SQL 跳过逻辑删除过滤，把 deleted 改回 0 并重置密码。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserRestoreService {

    private final JdbcTemplate jdbc;
    private final UserMapper userMapper;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Transactional
    public Map<String, Object> restore(String username, String password, String realName, String dept) {
        if (username == null || username.isBlank()) {
            throw new BizException(400, "用户名不能为空");
        }
        String uname = username.trim();
        String pwd = (password == null || password.isBlank()) ? "123456" : password.trim();
        if (pwd.length() < 6) {
            throw new BizException(400, "密码至少 6 位");
        }

        List<Map<String, Object>> rows = jdbc.queryForList(
                "select id, deleted from t_user where username = ?", uname);

        if (!rows.isEmpty()) {
            Long id = ((Number) rows.get(0).get("id")).longValue();
            jdbc.update("update t_user set deleted = 0, status = 1, password = ?, real_name = ?, dept = ?, credit_score = 100 where id = ?",
                    encoder.encode(pwd),
                    realName == null || realName.isBlank() ? "恢复账号" : realName.trim(),
                    dept == null || dept.isBlank() ? null : dept.trim(),
                    id);
            log.info("已恢复账号 {}（id={}）", uname, id);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("username", uname);
            m.put("password", pwd);
            m.put("restored", true);
            return m;
        }

        // 完全没有记录，直接新建
        User u = new User();
        u.setUsername(uname);
        u.setPassword(encoder.encode(pwd));
        u.setRealName(realName == null || realName.isBlank() ? "恢复账号" : realName.trim());
        u.setRole("STUDENT");
        u.setDept(dept == null || dept.isBlank() ? null : dept.trim());
        u.setCreditScore(100);
        u.setStatus(1);
        u.setDeleted(0);
        u.setCreatedAt(LocalDateTime.now());
        userMapper.insert(u);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", uname);
        m.put("password", pwd);
        m.put("restored", false);
        return m;
    }

    /** 回收站：列出被逻辑删除的账号 */
    public List<Map<String, Object>> listDeleted() {
        return jdbc.queryForList(
                "select id, username, real_name as realName, role, dept, created_at as createdAt "
                        + "from t_user where deleted = 1 order by id desc");
    }

    /** 按 id 恢复 */
    @Transactional
    public boolean restoreById(Long id) {
        int n = jdbc.update("update t_user set deleted = 0, status = 1, credit_score = 100 where id = ?", id);
        return n > 0;
    }
}
