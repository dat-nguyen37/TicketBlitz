package com.ticketblitz.common.event;

public final class KafkaTopics {

    public static final String SEAT_HELD = "seat.held";
    public static final String SEAT_RELEASED = "seat.released";
    public static final String ORDER_PAID = "order.paid";
    public static final String TICKET_ISSUED = "ticket.issued";
    public static final String TICKET_FAILED = "ticket.failed";
    public static final String PAYMENT_REFUNDED = "payment.refunded";

    private KafkaTopics() {
    }
}
