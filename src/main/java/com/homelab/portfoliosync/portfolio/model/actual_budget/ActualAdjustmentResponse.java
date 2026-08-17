package com.homelab.portfoliosync.portfolio.model.actual_budget;

import java.math.BigDecimal;

public record ActualAdjustmentResponse(
                String accountId,
                BigDecimal actualBefore,
                BigDecimal portfolioValue,
                BigDecimal previousAdjustment,
                BigDecimal adjustment,
                BigDecimal actualAfter,
                boolean applied,
                String operation,
                String reason) {
}
