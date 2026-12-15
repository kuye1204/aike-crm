package com.aike.crm.service.impl;
import com.aike.crm.entity.Quotation;
import com.aike.crm.mapper.QuotationMapper;
import com.aike.crm.service.QuotationService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.UUID;
@Service
public class QuotationServiceImpl extends ServiceImpl<QuotationMapper, Quotation> implements QuotationService {
 @Override public boolean save(Quotation quotation) {
  if(quotation.getQuotationNo()==null || quotation.getQuotationNo().isBlank())
   quotation.setQuotationNo("BJ"+LocalDate.now().toString().replace("-","")+UUID.randomUUID().toString().replace("-","").substring(0,12));
  return super.save(quotation);
 }
}
