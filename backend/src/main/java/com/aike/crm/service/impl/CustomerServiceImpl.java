package com.aike.crm.service.impl;

import com.aike.crm.entity.Customer;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.service.CustomerService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

@Service
public class CustomerServiceImpl extends ServiceImpl<CustomerMapper, Customer> implements CustomerService {
}
