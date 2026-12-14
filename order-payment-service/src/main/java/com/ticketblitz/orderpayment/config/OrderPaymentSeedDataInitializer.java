package com.ticketblitz.orderpayment.config;

import com.ticketblitz.orderpayment.domain.Order;
import com.ticketblitz.orderpayment.domain.OrderItem;
import com.ticketblitz.orderpayment.domain.OrderStatus;
import com.ticketblitz.orderpayment.domain.Payment;
import com.ticketblitz.orderpayment.domain.PaymentMethod;
import com.ticketblitz.orderpayment.domain.PaymentStatus;
import com.ticketblitz.orderpayment.domain.User;
import com.ticketblitz.orderpayment.domain.UserRole;
import com.ticketblitz.orderpayment.domain.Wallet;
import com.ticketblitz.orderpayment.domain.WalletTransaction;
import com.ticketblitz.orderpayment.domain.WalletTransactionType;
import com.ticketblitz.orderpayment.domain.WithdrawalRequest;
import com.ticketblitz.orderpayment.domain.WithdrawalStatus;
import com.ticketblitz.orderpayment.repository.OrderRepository;
import com.ticketblitz.orderpayment.repository.PaymentRepository;
import com.ticketblitz.orderpayment.repository.UserRepository;
import com.ticketblitz.orderpayment.repository.WalletRepository;
import com.ticketblitz.orderpayment.repository.WalletTransactionRepository;
import com.ticketblitz.orderpayment.repository.WithdrawalRequestRepository;
import com.ticketblitz.orderpayment.security.PasswordHasher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Seeds 3 sample accounts (1 Admin + 2 Users) with wallets, ledger history,
 * sample orders, and a pending withdrawal request when the database is empty.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderPaymentSeedDataInitializer implements ApplicationRunner {

    public static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    public static final UUID USER_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    public static final UUID USER_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final WithdrawalRequestRepository withdrawalRequestRepository;
    private final PasswordHasher passwordHasher;
    private final TransactionTemplate transactionTemplate;

    @Value("${ticketblitz.seed.enabled:true}")
    private boolean seedEnabled;

    @Override
    public void run(ApplicationArguments args) {
        if (!seedEnabled || userRepository.count() > 0) {
            return;
        }
        transactionTemplate.executeWithoutResult(status -> seed());
        log.info("Seeded 3 sample accounts (admin + 2 users) with wallets, transactions, and orders");
    }

    private void seed() {
        Instant now = Instant.now();

        // 1. Admin account
        User admin = userRepository.save(User.builder()
                .id(ADMIN_ID)
                .email("admin@ticketblitz.vn")
                .passwordHash(passwordHasher.hash("Admin@123"))
                .fullName("TicketBlitz Admin")
                .phone("0901000001")
                .role(UserRole.ADMIN)
                .build());

        Wallet adminWallet = walletRepository.save(Wallet.builder()
                .id(UUID.randomUUID())
                .userId(admin.getId())
                .balance(bd(10_000_000))
                .currency("VND")
                .build());

        walletTransactionRepository.save(WalletTransaction.builder()
                .id(UUID.randomUUID())
                .wallet(adminWallet)
                .type(WalletTransactionType.DEPOSIT)
                .amount(bd(10_000_000))
                .balanceBefore(bd(0))
                .balanceAfter(bd(10_000_000))
                .referenceId("SEED-ADMIN-DEP")
                .description("Initial admin wallet top-up")
                .idempotencyKey("SEED:ADMIN:DEPOSIT")
                .build());

        // 2. User 1: Minh Nguyen
        User user1 = userRepository.save(User.builder()
                .id(USER_1_ID)
                .email("minh.nguyen@ticketblitz.vn")
                .passwordHash(passwordHasher.hash("User@123"))
                .fullName("Nguyen Van Minh")
                .phone("0902000002")
                .role(UserRole.USER)
                .build());

        Wallet wallet1 = walletRepository.save(Wallet.builder()
                .id(UUID.randomUUID())
                .userId(user1.getId())
                .balance(bd(4_500_000))
                .currency("VND")
                .build());

        Order order1 = Order.builder()
                .id(UUID.randomUUID())
                .orderCode("SEED88001A")
                .userId(user1.getId())
                .eventId(UUID.nameUUIDFromBytes("neon-horizon-live-tour".getBytes()))
                .eventName("Neon Horizon Live Tour")
                .eventVenue("My Dinh National Stadium")
                .eventStartTime(now.plus(20, ChronoUnit.DAYS))
                .status(OrderStatus.ISSUED)
                .paymentMethod(PaymentMethod.INTERNAL_WALLET)
                .totalAmount(bd(2_500_000))
                .paidAt(now.minus(2, ChronoUnit.DAYS))
                .build();
        order1.setItems(List.of(OrderItem.builder()
                .id(UUID.randomUUID())
                .order(order1)
                .seatCode("A1")
                .tierName("VIP")
                .unitPrice(bd(2_500_000))
                .build()));
        orderRepository.save(order1);

        paymentRepository.save(Payment.builder()
                .id(UUID.randomUUID())
                .order(order1)
                .userId(user1.getId())
                .paymentMethod(PaymentMethod.INTERNAL_WALLET)
                .amount(bd(2_500_000))
                .status(PaymentStatus.SUCCESS)
                .idempotencyKey("SEED:PAY:" + order1.getOrderCode())
                .paidAt(now.minus(2, ChronoUnit.DAYS))
                .build());

        WithdrawalRequest pendingWithdrawal = withdrawalRequestRepository.save(WithdrawalRequest.builder()
                .id(UUID.randomUUID())
                .userId(user1.getId())
                .wallet(wallet1)
                .amount(bd(1_000_000))
                .bankName("Vietcombank")
                .bankAccountNumber("0123456789")
                .bankAccountName("NGUYEN VAN MINH")
                .status(WithdrawalStatus.PENDING)
                .build());

        walletTransactionRepository.saveAll(List.of(
                WalletTransaction.builder()
                        .id(UUID.randomUUID())
                        .wallet(wallet1)
                        .type(WalletTransactionType.DEPOSIT)
                        .amount(bd(8_000_000))
                        .balanceBefore(bd(0))
                        .balanceAfter(bd(8_000_000))
                        .referenceId("SEED-U1-DEP")
                        .description("Bank transfer top-up via VietQR")
                        .idempotencyKey("SEED:U1:DEPOSIT")
                        .build(),
                WalletTransaction.builder()
                        .id(UUID.randomUUID())
                        .wallet(wallet1)
                        .type(WalletTransactionType.PAYMENT)
                        .amount(bd(2_500_000))
                        .balanceBefore(bd(8_000_000))
                        .balanceAfter(bd(5_500_000))
                        .referenceId(order1.getOrderCode())
                        .description("Payment for order " + order1.getOrderCode() + " (Neon Horizon Live Tour)")
                        .idempotencyKey("SEED:U1:PAY1")
                        .build(),
                WalletTransaction.builder()
                        .id(UUID.randomUUID())
                        .wallet(wallet1)
                        .type(WalletTransactionType.WITHDRAWAL)
                        .amount(bd(1_000_000))
                        .balanceBefore(bd(5_500_000))
                        .balanceAfter(bd(4_500_000))
                        .referenceId(pendingWithdrawal.getId().toString())
                        .description("Withdrawal request to Vietcombank - 0123456789")
                        .idempotencyKey("SEED:U1:WITHDRAW1")
                        .build()
        ));

        // 3. User 2: Lan Tran
        User user2 = userRepository.save(User.builder()
                .id(USER_2_ID)
                .email("lan.tran@ticketblitz.vn")
                .passwordHash(passwordHasher.hash("User@123"))
                .fullName("Tran Thi Lan")
                .phone("0903000003")
                .role(UserRole.USER)
                .build());

        Wallet wallet2 = walletRepository.save(Wallet.builder()
                .id(UUID.randomUUID())
                .userId(user2.getId())
                .balance(bd(3_200_000))
                .currency("VND")
                .build());

        Order order2 = Order.builder()
                .id(UUID.randomUUID())
                .orderCode("SEED88002B")
                .userId(user2.getId())
                .eventId(UUID.nameUUIDFromBytes("sunset-echoes-music-festival".getBytes()))
                .eventName("Sunset Echoes Music Festival")
                .eventVenue("Phu Tho Indoor Arena")
                .eventStartTime(now.plus(35, ChronoUnit.DAYS))
                .status(OrderStatus.ISSUED)
                .paymentMethod(PaymentMethod.SEPAY_QR)
                .totalAmount(bd(1_800_000))
                .paidAt(now.minus(1, ChronoUnit.DAYS))
                .build();
        order2.setItems(List.of(OrderItem.builder()
                .id(UUID.randomUUID())
                .order(order2)
                .seatCode("A2")
                .tierName("VIP")
                .unitPrice(bd(1_800_000))
                .build()));
        orderRepository.save(order2);

        paymentRepository.save(Payment.builder()
                .id(UUID.randomUUID())
                .order(order2)
                .userId(user2.getId())
                .paymentMethod(PaymentMethod.SEPAY_QR)
                .amount(bd(1_800_000))
                .status(PaymentStatus.SUCCESS)
                .idempotencyKey("SEED:PAY:" + order2.getOrderCode())
                .transferContent("TB" + order2.getOrderCode())
                .paidAt(now.minus(1, ChronoUnit.DAYS))
                .build());

        Order refundedOrder = Order.builder()
                .id(UUID.randomUUID())
                .orderCode("SEED88003C")
                .userId(user2.getId())
                .eventId(UUID.nameUUIDFromBytes("galaxy-arena-esports-finals".getBytes()))
                .eventName("Galaxy Arena Esports Finals")
                .eventVenue("Thanh Xuan Gymnasium")
                .eventStartTime(now.plus(28, ChronoUnit.DAYS))
                .status(OrderStatus.REFUNDED)
                .paymentMethod(PaymentMethod.SEPAY_QR)
                .totalAmount(bd(1_200_000))
                .paidAt(now.minus(3, ChronoUnit.DAYS))
                .build();
        refundedOrder.setItems(List.of(OrderItem.builder()
                .id(UUID.randomUUID())
                .order(refundedOrder)
                .seatCode("A4")
                .tierName("VIP")
                .unitPrice(bd(1_200_000))
                .build()));
        orderRepository.save(refundedOrder);

        paymentRepository.save(Payment.builder()
                .id(UUID.randomUUID())
                .order(refundedOrder)
                .userId(user2.getId())
                .paymentMethod(PaymentMethod.SEPAY_QR)
                .amount(bd(1_200_000))
                .status(PaymentStatus.REFUNDED)
                .idempotencyKey("SEED:PAY:" + refundedOrder.getOrderCode())
                .transferContent("TB" + refundedOrder.getOrderCode())
                .paidAt(now.minus(3, ChronoUnit.DAYS))
                .build());

        walletTransactionRepository.saveAll(List.of(
                WalletTransaction.builder()
                        .id(UUID.randomUUID())
                        .wallet(wallet2)
                        .type(WalletTransactionType.DEPOSIT)
                        .amount(bd(2_000_000))
                        .balanceBefore(bd(0))
                        .balanceAfter(bd(2_000_000))
                        .referenceId("SEED-U2-DEP")
                        .description("Initial wallet deposit")
                        .idempotencyKey("SEED:U2:DEPOSIT")
                        .build(),
                WalletTransaction.builder()
                        .id(UUID.randomUUID())
                        .wallet(wallet2)
                        .type(WalletTransactionType.REFUND)
                        .amount(bd(1_200_000))
                        .balanceBefore(bd(2_000_000))
                        .balanceAfter(bd(3_200_000))
                        .referenceId(refundedOrder.getOrderCode())
                        .description("Auto-refund for order " + refundedOrder.getOrderCode() + ": Seat already sold")
                        .idempotencyKey("SEED:U2:REFUND1")
                        .build()
        ));
    }

    private BigDecimal bd(long amount) {
        return BigDecimal.valueOf(amount).setScale(2);
    }
}
