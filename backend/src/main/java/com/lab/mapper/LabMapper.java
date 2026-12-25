package com.lab.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lab.entity.Lab;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LabMapper extends BaseMapper<Lab> {

    @Select("SELECT * FROM t_lab WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    Lab selectByIdForUpdate(Long id);
}
