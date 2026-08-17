package com.homelab.portfoliosync.portfolio.model.json;

import lombok.Getter;

public final class AssetsByAccount {

    @Getter
    public enum Assets {
        NASDAQ_100("NASDAQ 100", Accounts.MY_INVESTOR_INVERSIONES),
        AI("AI", Accounts.MY_INVESTOR_INVERSIONES),
        MSCI_JAPAN("MSCI JAPAN", Accounts.MY_INVESTOR_INVERSIONES),
        GOLD("GOLD", Accounts.MY_INVESTOR_INVERSIONES),
        BITCOIN("Bitcoin", Accounts.CRIPTO),
        MSCI_WORLD_S("MSCI World S", Accounts.MY_INVESTOR_INVERSIONES),
        EMERGING_MARKETS_S("Emerging Markets S", Accounts.MY_INVESTOR_INVERSIONES),
        SMALL_CAP("SMALL CAP", Accounts.MY_INVESTOR_INVERSIONES),
        MSCI_WORLD_VALUE("MSCI World Value", Accounts.TRADE_REPUBLIC),
        SP_500_ISHARES("S&P 500 IShares", Accounts.MY_INVESTOR_INVERSIONES);

        private final String name;
        private final Accounts account;

        Assets(String name, Accounts account) {
            this.name = name;
            this.account = account;
        }
    }

    @Getter
    public enum Accounts {
        MY_INVESTOR_INVERSIONES("MyInvestor - Inversiones"),
        MY_INVESTOR_FOND_EMERGENCIA("MyInvestor - Fond. Emerg."),
        TRADE_REPUBLIC("TR - ETF's"),
        CRIPTO("Criptomonedas");

        private final String name;

        Accounts(String name) {
            this.name = name;
        }
    }
}
