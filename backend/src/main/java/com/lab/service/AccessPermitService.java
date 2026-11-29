package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.entity.AccessPermit;
import com.lab.mapper.AccessPermitMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 凭证查询（供门禁服务使用，避免循环依赖） */
@Service
@RequiredArgsConstructor
public class AccessPermitService {

    private final AccessPermitMapper permitMapper;

    public AccessPermit findByNo(String permitNo) {
        return permitMapper.selectOne(new LambdaQueryWrapper<AccessPermit>()
                .eq(AccessPermit::getPermitNo, permitNo));
    }
}