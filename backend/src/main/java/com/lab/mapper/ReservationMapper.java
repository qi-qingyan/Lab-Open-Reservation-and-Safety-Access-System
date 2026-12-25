package com.lab.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lab.entity.Reservation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ReservationMapper extends BaseMapper<Reservation> {

    /**
     * 锁定并返回同一实验室、同一天仍有效（PENDING/APPROVED）的其他预约。
     * 用当前读避免 MySQL RR 下旧快照漏看并发插入的预约，用于审批通过前的冲突复查。
     */
    @Select("SELECT * FROM t_reservation WHERE lab_id = #{labId} AND reserve_date = #{day} "
            + "AND status IN ('PENDING', 'APPROVED') AND id <> #{excludeId} FOR UPDATE")
    List<Reservation> selectActiveOverlappingForUpdate(@Param("labId") Long labId,
                                                       @Param("day") String day,
                                                       @Param("excludeId") Long excludeId);
}
