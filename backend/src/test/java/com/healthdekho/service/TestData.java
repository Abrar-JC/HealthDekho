package com.healthdekho.service;

import com.healthdekho.entity.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Small helper that builds sample objects for the unit tests (no database needed).
 */
public final class TestData {

    private TestData() {
    }

    public static Customer customer(Long id, String name, LocalDate dateOfBirth, String email) {
        Customer customer = new Customer();
        customer.setCustomerId(id);
        customer.setCustomerName(name);
        customer.setDateOfBirth(dateOfBirth);
        customer.setEmail(email);
        customer.setPhoneNumber("9876543210");
        customer.setAddress("Delhi");
        return customer;
    }

    public static InsuranceProduct product(Long id, String code, int termYears, PremiumFrequency frequency,
                                           String premium, int minAge, int maxAge) {
        InsuranceProduct product = new InsuranceProduct();
        product.setProductId(id);
        product.setProductCode(code);
        product.setPolicyName(code + " Plan");
        product.setPolicyType("HEALTH");
        product.setPolicyTermYears(termYears);
        product.setSumInsured(new BigDecimal("500000"));
        product.setPremiumFrequency(frequency);
        product.setPremiumAmount(new BigDecimal(premium));
        product.setMinEntryAge(minAge);
        product.setMaxEntryAge(maxAge);
        product.setActive(true);
        return product;
    }

    /**
     * A policy with installments 1..installmentCount (installment ids are 1, 2, 3, ...).
     * Installment 1 is due on the start date, then one every month.
     */
    public static CustomerPolicy policy(Long id, String policyNumber, Customer customer, InsuranceProduct product,
                                        LocalDate startDate, int installmentCount) {
        CustomerPolicy policy = new CustomerPolicy();
        policy.setPolicyId(id);
        policy.setPolicyNumber(policyNumber);
        policy.setCustomer(customer);
        policy.setProduct(product);
        policy.setPolicyStartDate(startDate);
        policy.setPolicyMaturityDate(PremiumCalculator.calculateMaturityDate(startDate, product.getPolicyTermYears()));
        policy.setPolicyTermYears(product.getPolicyTermYears());
        policy.setPremiumFrequency(product.getPremiumFrequency());
        policy.setPremiumAmount(product.getPremiumAmount());
        policy.setSumInsured(product.getSumInsured());
        policy.setTotalPremiumPayable(product.getPremiumAmount().multiply(BigDecimal.valueOf(installmentCount)));
        policy.setPolicyStatus(PolicyStatus.ACTIVE);

        for (int number = 1; number <= installmentCount; number++) {
            LocalDate dueDate = startDate.plusMonths(number - 1);
            PremiumInstallment installment = new PremiumInstallment();
            installment.setInstallmentId((long) number);
            installment.setInstallmentNumber(number);
            installment.setDueDate(dueDate);
            installment.setGracePeriodEndDate(PremiumCalculator.calculateGracePeriodEnd(dueDate));
            installment.setPremiumAmount(product.getPremiumAmount());
            policy.addInstallment(installment);
        }
        return policy;
    }

    /** Marks an installment as fully paid. */
    public static void markPaid(PremiumInstallment installment) {
        installment.setAmountPaid(installment.getPremiumAmount());
        installment.setPaymentStatus(PaymentStatus.PAID);
    }
}
