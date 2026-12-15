package com.aike.crm.mapper;

import com.aike.crm.entity.Quotation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface QuotationMapper extends BaseMapper<Quotation> {

    @Select("SELECT MAX(quotation_no) FROM quotation WHERE quotation_no LIKE CONCAT('BJ', #{datePrefix}, '%')")
    String selectMaxQuotationNoByDate(String datePrefix);
}