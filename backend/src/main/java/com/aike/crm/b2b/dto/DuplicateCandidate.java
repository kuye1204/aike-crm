package com.aike.crm.b2b.dto;

import com.aike.crm.entity.Customer;

import java.util.List;

public record DuplicateCandidate(Customer customer, List<String> reasons, String risk) {
}
