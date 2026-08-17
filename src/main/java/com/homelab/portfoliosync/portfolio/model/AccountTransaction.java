package com.homelab.portfoliosync.portfolio.model;

import java.math.BigDecimal;

public record AccountTransaction(String type, BigDecimal amount, String date) {
}