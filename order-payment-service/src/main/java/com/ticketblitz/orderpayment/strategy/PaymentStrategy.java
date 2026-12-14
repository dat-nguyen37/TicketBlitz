package com.ticketblitz.orderpayment.strategy;

import com.ticketblitz.orderpayment.domain.Order;
import com.ticketblitz.orderpayment.domain.Payment;
import com.ticketblitz.orderpayment.domain.PaymentMethod;

public interface PaymentStrategy {

    PaymentMethod supportedMethod();

    Payment initiate(Order order);
}
