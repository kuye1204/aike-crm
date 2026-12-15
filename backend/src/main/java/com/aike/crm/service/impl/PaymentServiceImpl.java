package com.aike.crm.service.impl;

import com.aike.crm.entity.Payment;
import com.aike.crm.mapper.PaymentMapper;
import com.aike.crm.service.PaymentService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

@Service
public class PaymentServiceImpl extends ServiceImpl<PaymentMapper, Payment> implements PaymentService {
}
