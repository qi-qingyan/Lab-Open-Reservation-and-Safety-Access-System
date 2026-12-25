package com.lab.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lab.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    /**
     * 原子调整信用分，避免并发场景下“先读后写”丢失更新；结果始终钳制在 [0, 100]。
     * 找不到用户或用户已逻辑删除时影响行数为 0。
     */
    @Update("UPDATE t_user SET credit_score = LEAST(100, GREATEST(0, credit_score + #{delta})) WHERE id = #{userId} AND deleted = 0")
    int addCredit(@Param("userId") Long userId, @Param("delta") int delta);
}
