package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.entity.CreditLog;
import com.lab.entity.User;
import com.lab.mapper.CreditLogMapper;
import com.lab.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CreditService {

    private final UserMapper userMapper;
    private final CreditLogMapper creditLogMapper;

    @Value("${lab.credit.min-to-reserve:60}")
    private int minToReserve;

    /** 调整信用分（可为负），并记录原因 */
    @Transactional
    public int change(Long userId, int delta, String reason) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        int score = Math.max(0, Math.min(100, user.getCreditScore() + delta));
        user.setCreditScore(score);
        userMapper.updateById(user);

        CreditLog log = new CreditLog();
        log.setUserId(userId);
        log.setDelta(delta);
        log.setReason(reason);
        log.setCreatedAt(LocalDateTime.now());
        creditLogMapper.insert(log);
        return score;
    }

    public void ensureCanReserve(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        if (user.getCreditScore() < minToReserve) {
            throw new BizException(403, "信用分不足（" + user.getCreditScore() + " < " + minToReserve + "），暂不能预约");
        }
    }

    public java.util.List<CreditLog> logs(Long userId) {
        return creditLogMapper.selectList(new LambdaQueryWrapper<CreditLog>()
                .eq(CreditLog::getUserId, userId)
                .orderByDesc(CreditLog::getId)
                .last("limit 50"));
    }
}