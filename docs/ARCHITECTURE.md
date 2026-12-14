# 🏛️ ARCHITECTURE_PATTERNS.md — Thiết kế Hệ thống & Design Patterns

Tài liệu này mô tả chi tiết kiến trúc **Polyglot Microservices** và các mẫu thiết kế được áp dụng trong **TicketBlitz**.

---

## 1. Phân tách Polyglot Microservices (Java Spring Boot vs Node.js TypeScript)

- **Java 21 + Spring Boot 3.4 (`api-gateway`, `ticket-service`, `order-payment-service`):**
  - Đảm nhận các tác vụ **CPU-bound, giao dịch tài chính ACID và khóa phân tán chặt chẽ**: quản lý kho ghế, khóa tranh chấp bằng Redisson, xử lý Webhook thanh toán SePay, tính toán sổ cái Ví nội bộ bằng `BigDecimal` và `SELECT ... FOR UPDATE`.
- **Node.js 20 + TypeScript (`notification-service`):**
  - Đảm nhận các tác vụ **I/O-bound, kết nối thời gian thực số lượng lớn và lưu trữ tài liệu linh hoạt**: duy trì hàng nghìn kết nối **Socket.IO** đẩy trạng thái ghế đổi màu tức thì lên trình duyệt, tiêu thụ sự kiện từ **Apache Kafka** qua `kafkajs`, sinh ảnh vé QR bằng thư viện `qrcode` và lưu trữ lịch sử vé/thông báo vào **MongoDB**.

---

## 2. Luồng Xử lý Dữ liệu Memory-First (Redis $\rightarrow$ Kafka $\rightarrow$ PostgreSQL)

### 2.1. Ba lớp Key trên Redis (`ticket-service`)

1. **Distributed Technical Lock (Redisson):** `lock:seat:{eventId}:{seatCode}` — Xếp hàng tuần tự các request bấm cùng mili-giây vào một ghế (tối đa 5 giây, có Watchdog gia hạn).
2. **Hold Session Key (TTL Buffer):** `hold:seat:{eventId}:{seatCode}` $\rightarrow$ `{userId}:{orderId}` — Sống **360 giây (6 phút)** trên Redis trong khi UI đếm ngược **300 giây (5 phút)** (vùng đệm 60 giây chống trễ mạng/ngân hàng ở phút chót). Khi key tự hết hạn, **Redis Keyspace Notification** kích hoạt listener mở lại trạng thái ghế trên Redis Hash và bắn Kafka event `seat.released` sang `notification-service` để đẩy Socket.IO.
3. **Seat Map Read Cache (Redis Hash):** `event:seats:{eventId}` (`{seatCode}` $\rightarrow$ `AVAILABLE | LOCKED:{userId} | SOLD`) — Phục vụ đọc sơ đồ ghế < 1ms mà không chạm PostgreSQL.

### 2.2. Nguyên tắc "Chỉ ghi DB ở cuối luồng"

- Trong suốt các bước chọn ghế, giữ chỗ và tạo đơn hàng chờ thanh toán (`PENDING`), trạng thái ghế **chỉ nằm trên Redis**.
- Chỉ khi `order-payment-service` xác nhận tiền đã vào (từ SePay Webhook hoặc trừ thành công Ví nội bộ) và phát sự kiện `order.paid` qua **Apache Kafka**, `ticket-service` mới thực thi lệnh `UPDATE seats SET status = 'SOLD' ...` xuống PostgreSQL.

---

## 3. Saga Choreography & Hoàn tiền Tự động (Compensating Transaction)

```text
[Order Service - Java] ──(1. order.paid)──► [Kafka] ──► [Ticket Service - Java]
                                                               │
                                     ┌─────────────────────────┴─────────────────────────┐
                                     ▼ (rowsAffected == 1)                               ▼ (rowsAffected == 0 / Lỗi)
                           Chốt ghế SOLD trong DB                              Bắn event (2. ticket.failed)
                           Xóa hold:seat:... trên Redis                                  │
                           Bắn (3. ticket.issued)                                        ▼
                                     │                                         [Order & Payment - Java]
                                     ▼                                         Tự động hoàn tiền vào Ví nội bộ
                      [Notification Service - Node.js]                         (WalletRefundStrategy + Ledger)
                      Sinh mã QR + Lưu MongoDB                                 Bắn (3. payment.refunded)
                      Đẩy Socket.IO realtime tới Client
```

- **Idempotent Consumer đa ngôn ngữ:** Cả Java services (bảng `processed_events` PostgreSQL) và Node.js service (collection `processed_events` MongoDB) đều lưu `eventId` của Kafka message để đảm bảo mỗi sự kiện chỉ được xử lý đúng 1 lần.

---

## 4. Các Design Patterns Áp dụng

| Design Pattern                       | Service áp dụng                            | Mục đích & Lợi ích                                                                                                                                                      |
| :----------------------------------- | :----------------------------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Strategy Pattern**                 | `order-payment-service` (Java)             | `PaymentStrategy` (`SePayQrPaymentStrategy`, `InternalWalletPaymentStrategy`) & `RefundStrategy` (`WalletRefundStrategy`) giúp tách biệt kênh thanh toán và dễ mở rộng. |
| **Snapshot Pattern**                 | `order-payment-service` (Java)             | Chụp cứng tên sự kiện, mã ghế, hạng ghế, đơn giá vào `order_items` lúc tạo đơn để không bị ảnh hưởng nếu Admin sửa giá sau đó.                                          |
| **Saga Pattern (Choreography)**      | Toàn hệ thống qua Kafka                    | Đảm bảo tính nhất quán cuối cùng (Eventual Consistency) giữa `order_db` (PostgreSQL), `ticket_db` (PostgreSQL) và `notif_db` (MongoDB).                                 |
| **Optimistic & Pessimistic Locking** | `ticket-service` & `order-payment-service` | `@Version` trên `Seat` & `Order` chống bán trùng ghế; `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) trên `Wallet` chống âm số dư ví.                                    |
| **Observer / Pub-Sub Pattern**       | `notification-service` (Node.js)           | Lắng nghe Kafka topics và phát tán sự kiện theo room sự kiện (`event:{eventId}`) & room người dùng (`user:{userId}`) qua Socket.IO.                                     |
| **Factory / Builder Pattern**        | Java & Node.js Services                    | `TicketQrFactory` (sinh payload vé QR kèm chữ ký HMAC chống giả mạo) và `PageResponse<T>` chuẩn hóa phân trang xuyên suốt các service.                                  |
