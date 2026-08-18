package com.homelab.portfoliosync.portfolio.model.json.actual_budget_review;

import java.math.BigDecimal;

import com.homelab.portfoliosync.portfolio.commons.enums.SyncStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ActualBudgetAccountSync {
    private String account;
    private BigDecimal actualBefore;
    private BigDecimal portfolioValue;
    private BigDecimal adjustment;
    private BigDecimal actualAfter;
    private SyncStatus status;
}
