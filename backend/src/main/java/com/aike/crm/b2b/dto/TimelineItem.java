package com.aike.crm.b2b.dto;

import java.time.LocalDateTime;

public record TimelineItem(String type, LocalDateTime at, String title, String detail, String actor) {
}
