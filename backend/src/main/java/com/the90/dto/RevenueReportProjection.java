package com.the90.dto;

import java.time.Instant;

public interface RevenueReportProjection {
    Instant getPeriod();
    Long getRevenue();
}
