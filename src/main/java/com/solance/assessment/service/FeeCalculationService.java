package com.solance.assessment.service;

import com.solance.assessment.api.model.FeeQuoteResponse;
import org.springframework.stereotype.Service;

import static com.solance.assessment.exception.ErrorCode.INVALID_AMOUNT;

/**
 * Calculates payment fees for domestic and cross-currency (FX) payments.
 *
 * <h3>Domestic payments (same currency or toCurrency is null/blank):</h3>
 *
 * <ul>
 *   <li>Flat fee: {@value #FLAT_FEE_MINOR_UNITS} minor units (e.g., 5.00 EUR)
 *   <li>Total = amount + flat fee
 * </ul>
 *
 * <h3>FX payments (different source and target currencies):</h3>
 *
 * <ul>
 *   <li>Percentage-based fee: {@value #FX_FEE_PERCENTAGE}% of the amount
 *   <li>Exchange rate fetched from {@link FxRateProvider}
 *   <li>Converted amount = amount x rate (rounded)
 *   <li>Rate valid for {@value #RATE_VALID_FOR_SECONDS} seconds
 * </ul>
 */
@Service
public class FeeCalculationService {

    static final long FLAT_FEE_MINOR_UNITS = 500L;
    static final double FX_FEE_PERCENTAGE = 0.22;
    static final int RATE_VALID_FOR_SECONDS = 45;

    private final FxRateProvider fxRateProvider;

    // TODO: inject FxRateProvider via constructor injection
    public FeeCalculationService(
            FxRateProvider fxRateProvider
    ) {
        this.fxRateProvider = fxRateProvider;

    }

    /**
     * Calculate fees for a payment.
     *
     * @param amount       payment amount in minor units (must be positive)
     * @param fromCurrency source currency code (e.g., "EUR")
     * @param toCurrency   target currency code — null or blank for domestic payments
     * @return fee calculation result
     * @throws com.solance.assessment.exception.PaymentException with INVALID_AMOUNT if amount is not
     *                                                           positive or causes arithmetic overflow
     * @throws com.solance.assessment.exception.PaymentException with INVALID_CURRENCY if the FX
     *                                                           currency pair is not supported
     */
    public FeeQuoteResponse calculateFee(long amount, String fromCurrency, String toCurrency) {
        // TODO: Implement this method
        //
        if (amount <= 0) {
            throw new com.solance.assessment.exception.PaymentException(com.solance.assessment.exception.ErrorCode.INVALID_AMOUNT, "Amount must be greater than zero");
        }

        boolean isDomestic = toCurrency == null || toCurrency.equals(fromCurrency) || toCurrency.isBlank();


        if (isDomestic) {
            return FeeQuoteResponse.builder()
                    .feeAmount(FLAT_FEE_MINOR_UNITS)
                    .totalAmount(Math.addExact(amount, FLAT_FEE_MINOR_UNITS))
                    .build();
        } else {
            long fee = Math.round(amount * FX_FEE_PERCENTAGE / 100.0);
            long total = Math.addExact(amount, fee);
            java.util.Optional<Double> rate = fxRateProvider.getRate(fromCurrency, toCurrency);
            if (rate.isEmpty()) {
                throw new com.solance.assessment.exception.PaymentException(com.solance.assessment.exception.ErrorCode.INVALID_CURRENCY, "No Rate Found for exchange currency pair");
            }
            long convertedAmount = Math.round(amount * rate.get());

            return FeeQuoteResponse.builder()
                    .feeAmount(fee)
                    .totalAmount(total)
                    .convertedAmount(convertedAmount)
                    .exchangeRate(rate.get())
                    .toCurrency(toCurrency)
                    .feePercentage(FX_FEE_PERCENTAGE)
                    .rateValidForSeconds(RATE_VALID_FOR_SECONDS)
                    .rateRefreshedAt(java.time.Instant.now())
                    .build();
        }
    }
}
