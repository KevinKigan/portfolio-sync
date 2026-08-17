package com.homelab.portfoliosync.portfolio.model;

import java.math.BigDecimal;

public record Security(
        String uuid,
        String name,
        String currency,
        String isin,
        String ticker,
        BigDecimal lastPrice,
        BigDecimal shares) {
}