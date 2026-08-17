package com.homelab.portfoliosync.portfolio.model.json.human_review;

import java.math.BigDecimal;
import java.time.YearMonth;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AssetMonthlySnapshot {
    private YearMonth month;
    private BigDecimal shares;
    private BigDecimal price;
    private BigDecimal value;
}
