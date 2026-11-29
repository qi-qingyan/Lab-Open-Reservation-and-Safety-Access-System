package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.entity.AccessPermit;
import com.lab.mapper.AccessPermitMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PermitService {

    private final AccessPermitMapper permitMapper;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 考试通过后签发准入凭证（有效期 30 天） */
    public AccessPermit issue(Long userId, Long labId) {
        AccessPermit existing = permitMapper.selectOne(new LambdaQueryWrapper<AccessPermit>()
                .eq(AccessPermit::getUserId, userId)
                .eq(AccessPermit::getLabId, labId)
                .eq(AccessPermit::getStatus, "VALID")
                .gt(AccessPermit::getExpireAt, LocalDateTime.now())
                .last("limit 1"));
        if (existing != null) {
            return existing;
        }
        AccessPermit permit = new AccessPermit();
        permit.setUserId(userId);
        permit.setLabId(labId);
        permit.setPermitNo(randomNo());
        permit.setStatus("VALID");
        permit.setCreatedAt(LocalDateTime.now());
        permit.setExpireAt(LocalDateTime.now().plusDays(30));
        permitMapper.insert(permit);
        return permit;
    }

    private String randomNo() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder("P");
        for (int i = 0; i < 11; i++) {
            sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
        }
        return sb.toString();
    }

    public boolean hasValid(Long userId, Long labId) {
        Long n = permitMapper.selectCount(new LambdaQueryWrapper<AccessPermit>()
                .eq(AccessPermit::getUserId, userId)
                .eq(AccessPermit::getLabId, labId)
                .eq(AccessPermit::getStatus, "VALID")
                .gt(AccessPermit::getExpireAt, LocalDateTime.now()));
        return n != null && n > 0;
    }

    public AccessPermit requireValid(Long userId, Long labId) {
        AccessPermit p = permitMapper.selectOne(new LambdaQueryWrapper<AccessPermit>()
                .eq(AccessPermit::getUserId, userId)
                .eq(AccessPermit::getLabId, labId)
                .eq(AccessPermit::getStatus, "VALID")
                .gt(AccessPermit::getExpireAt, LocalDateTime.now())
                .last("limit 1"));
        if (p == null) {
            throw new BizException(403, "该实验室需要先通过安全考试并取得准入凭证");
        }
        return p;
    }

    public List<AccessPermit> listByUser(Long userId) {
        return permitMapper.selectList(new LambdaQueryWrapper<AccessPermit>()
                .eq(AccessPermit::getUserId, userId)
                .orderByDesc(AccessPermit::getId));
    }

    public AccessPermit findByNo(String permitNo) {
        return permitMapper.selectOne(new LambdaQueryWrapper<AccessPermit>()
                .eq(AccessPermit::getPermitNo, permitNo));
    }
}