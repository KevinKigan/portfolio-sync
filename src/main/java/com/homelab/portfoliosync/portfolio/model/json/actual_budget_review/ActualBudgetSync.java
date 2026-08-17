package com.homelab.portfoliosync.portfolio.model.json.actual_budget_review;

import java.time.YearMonth;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ActualBudgetSync {
    private YearMonth month;
    private List<ActualBudgetAccountSync> actualBudgetAccountSyncList;
}
