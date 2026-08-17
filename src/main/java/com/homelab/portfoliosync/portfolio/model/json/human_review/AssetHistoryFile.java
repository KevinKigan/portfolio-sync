package com.homelab.portfoliosync.portfolio.model.json.human_review;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AssetHistoryFile {
    private List<AssetHistory> assetHistory = new ArrayList<>();
}