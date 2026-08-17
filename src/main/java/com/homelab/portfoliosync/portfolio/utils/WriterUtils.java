package com.homelab.portfoliosync.portfolio.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

import com.homelab.portfoliosync.portfolio.helpers.ActualBudgetHelper;
import com.homelab.portfoliosync.portfolio.helpers.CurrencyConverter;
import com.homelab.portfoliosync.portfolio.helpers.CurrencyConverterImpl;
import com.homelab.portfoliosync.portfolio.model.Security;
import com.homelab.portfoliosync.portfolio.model.actual_budget.ActualAccount;
import com.homelab.portfoliosync.portfolio.model.actual_budget.ActualAccountsResponse;
import com.homelab.portfoliosync.portfolio.model.actual_budget.ActualAdjustmentResponse;
import com.homelab.portfoliosync.portfolio.model.enums.ExecutionMode;
import com.homelab.portfoliosync.portfolio.model.enums.SyncStatus;
import com.homelab.portfoliosync.portfolio.model.json.AssetsByAccount.Accounts;
import com.homelab.portfoliosync.portfolio.model.json.AssetsByAccount.Assets;
import com.homelab.portfoliosync.portfolio.model.json.actual_budget_review.ActualBudgetAccountSync;
import com.homelab.portfoliosync.portfolio.model.json.actual_budget_review.ActualBudgetSync;
import com.homelab.portfoliosync.portfolio.model.json.human_review.AssetHistory;
import com.homelab.portfoliosync.portfolio.model.json.human_review.AssetMonthlySnapshot;

public class WriterUtils {

    public static ExecutionMode executionMode = ExecutionMode.PREVIEW;

    public static void addNewActualBudgetSync(List<ActualBudgetSync> actualBudgetSyncList, List<Security> assets,
            ActualAccountsResponse actualAccountsResponse) {
        addNewActualBudgetSync(actualBudgetSyncList, null, assets, actualAccountsResponse);
    }

    public static void addNewActualBudgetSync(List<ActualBudgetSync> actualBudgetSyncList,
            ActualBudgetSync actualBudgetSync, List<Security> assets, ActualAccountsResponse actualAccountsResponse) {
        if (actualBudgetSync == null) {
            actualBudgetSync = new ActualBudgetSync();
        } else {
            actualBudgetSyncList.remove(actualBudgetSync);
        }
        actualBudgetSync.setMonth(YearMonth.now().minusMonths(1));
        actualBudgetSync
                .setActualBudgetAccountSyncList(addNewActualBudgetAccountSyncRegisters(actualBudgetSyncList, assets,
                        actualAccountsResponse));
        actualBudgetSyncList.add(actualBudgetSync);
    }

    public static List<ActualBudgetAccountSync> addNewActualBudgetAccountSyncRegisters(
            List<ActualBudgetSync> actualBudgetSyncList, List<Security> assets,
            ActualAccountsResponse actualAccountsResponse) {

        List<ActualBudgetAccountSync> accountSyncList = new ArrayList<>();
        HashMap<Accounts, BigDecimal> accountValues = getValuesByAccount(assets);

        for (Accounts account : Accounts.values()) {
            // Estamos aqui. hay que añadir actualAccountsResponse a los campos que faltan
            // en el accountSync
            ActualAccount actualAccount = actualAccountsResponse.accounts().stream()
                    .filter(actualAccountStrm -> account.getName().equals(
                            actualAccountStrm.name()))
                    .findFirst().orElse(null);
            BigDecimal actualBefore = new BigDecimal(0);
            if (actualAccount != null) {
                actualBefore = actualAccount.balance();
            }

            BigDecimal portfolioValue = accountValues.get(account);
            BigDecimal adjustment = portfolioValue.subtract(actualBefore);

            ActualBudgetAccountSync accountSync = new ActualBudgetAccountSync();
            accountSync.setAccount(account.getName());
            accountSync.setActualAfter(actualBefore.add(adjustment));
            accountSync.setActualBefore(actualBefore);
            accountSync.setAdjustment(adjustment);
            accountSync.setPortfolioValue(portfolioValue);
            if (executionMode == ExecutionMode.PREVIEW) {
                accountSync.setStatus(SyncStatus.PREVIEW);
            } else if (executionMode == ExecutionMode.APPLY) {
                ActualBudgetHelper helper = new ActualBudgetHelper();
                ActualAdjustmentResponse actualAdjustmentResponse = helper.buildAccountSync(
                        actualAccount.id(), portfolioValue, YearMonth.now().minusMonths(-1));
                accountSync.setStatus(SyncStatus.APPLIED);
            }

            accountSyncList.add(accountSync);

        }
        return accountSyncList;
    }

    private static HashMap<Accounts, BigDecimal> getValuesByAccount(List<Security> assets) {
        List<Security> assetsCopy = List.copyOf(assets);
        HashMap<Accounts, BigDecimal> valuesByAccount = new HashMap<>();
        for (Accounts account : List.of(Accounts.values())) {
            List<String> assetsEnum = List.of(Assets.values()).stream()
                    .filter(assetEnum -> assetEnum.getAccount().getName().equals(account.getName()))
                    .map(Assets::getName)
                    .toList();

            BigDecimal performanceAccount = BigDecimal.valueOf(
                    assetsCopy.stream()
                            .filter(asset -> assetsEnum.contains(asset.name()))
                            .mapToDouble(asset -> {
                                CurrencyConverter currencyConverter = new CurrencyConverterImpl();
                                return currencyConverter.convert(
                                        asset.lastPrice().multiply(asset.shares()),
                                        asset.currency(),
                                        "EUR").setScale(2, RoundingMode.HALF_UP)
                                        .doubleValue();
                            })

                            .sum());
            valuesByAccount.put(account, performanceAccount);

        }
        return valuesByAccount;
    }

    public static void addNewAssetMonthlySnapshot(Security asset, AssetHistory assetHistory) {
        YearMonth month = YearMonth.now().minusMonths(1);

        List<AssetMonthlySnapshot> snapshots = assetHistory.getAssetMonthlySnapshots();

        AssetMonthlySnapshot snapshot = snapshots.stream()
                .filter(history -> Objects.equals(history.getMonth(), month))
                .findFirst()
                .orElseGet(() -> {
                    AssetMonthlySnapshot newSnapshot = new AssetMonthlySnapshot();
                    newSnapshot.setMonth(month);
                    snapshots.add(newSnapshot);
                    return newSnapshot;
                });

        snapshot.setShares(asset.shares());
        snapshot.setPrice(asset.lastPrice());
        snapshot.setValue(asset.lastPrice().multiply(asset.shares()).setScale(2, RoundingMode.HALF_UP));
    }

    public static AssetHistory addNewAssetHistory(Security asset, List<AssetHistory> assetHistoryList) {
        AssetHistory assetHistory = new AssetHistory();
        assetHistory.setCurrency(asset.currency());
        assetHistory.setIsin(asset.isin());
        assetHistory.setUuid(asset.uuid());
        assetHistory.setName(asset.name());
        assetHistory.setAssetMonthlySnapshots(new ArrayList<>());
        assetHistoryList.add(assetHistory);
        return assetHistory;
    }
}
