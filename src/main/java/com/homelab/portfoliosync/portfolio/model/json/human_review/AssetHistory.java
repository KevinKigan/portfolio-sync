package com.homelab.portfoliosync.portfolio.model.json.human_review;

import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AssetHistory {
    private String uuid;
    private String name;
    private String currency;
    private String isin;
    private List<AssetMonthlySnapshot> assetMonthlySnapshots;
}
