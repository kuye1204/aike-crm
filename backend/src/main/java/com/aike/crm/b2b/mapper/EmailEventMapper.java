package com.aike.crm.b2b.mapper;

import com.aike.crm.b2b.EmailEvent;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface EmailEventMapper extends BaseMapper<EmailEvent> {

    @Select("SELECT * FROM crm_email_event WHERE id = #{id} FOR UPDATE")
    EmailEvent lockById(@Param("id") Long id);
}