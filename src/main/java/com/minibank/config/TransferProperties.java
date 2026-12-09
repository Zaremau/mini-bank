package com.minibank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@ConfigurationProperties(prefix = "minibank.transfer")
public class TransferProperties {

    private BigDecimal largeTransferThreshold;
    private BigDecimal maxTransferAmount;
    private int hourlyTransferLimit;

    public BigDecimal getLargeTransferThreshold() {
        return largeTransferThreshold;
    }

    public void setLargeTransferThreshold(BigDecimal largeTransferThreshold) {
        this.largeTransferThreshold = largeTransferThreshold;
    }

    public BigDecimal getMaxTransferAmount() {
        return maxTransferAmount;
    }

    public void setMaxTransferAmount(BigDecimal maxTransferAmount) {
        this.maxTransferAmount = maxTransferAmount;
    }

    public int getHourlyTransferLimit() {
        return hourlyTransferLimit;
    }

    public void setHourlyTransferLimit(int hourlyTransferLimit) {
        this.hourlyTransferLimit = hourlyTransferLimit;
    }
}
