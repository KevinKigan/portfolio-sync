package com.homelab.portfoliosync.portfolio.model.json.actual_budget_review;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ActualBudgetSyncFile {
    List<ActualBudgetSync> actualBudgetSyncList = new ArrayList<>();
}
