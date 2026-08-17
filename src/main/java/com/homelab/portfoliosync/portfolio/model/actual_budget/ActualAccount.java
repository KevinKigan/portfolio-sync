package com.homelab.portfoliosync.portfolio.model.actual_budget;

import java.math.BigDecimal;

public record ActualAccount(
        String id,
        String name,
        boolean offbudget,
        boolean closed,
        BigDecimal balance) {
}
