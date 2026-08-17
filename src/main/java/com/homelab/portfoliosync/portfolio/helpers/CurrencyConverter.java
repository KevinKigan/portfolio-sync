package com.homelab.portfoliosync.portfolio.helpers;

import java.math.BigDecimal;

public interface CurrencyConverter {

    BigDecimal convert(
            BigDecimal amount,
            String fromCurrency,
            String toCurrency);
}
