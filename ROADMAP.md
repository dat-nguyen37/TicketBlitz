# 🗺️ ROADMAP.md — Kế hoạch Triển khai 6 Phases

Mỗi Phase sau khi hoàn thiện **bắt buộc** chạy Quality Gate (`./mvnw clean test-compile`, `cd notification-service && npm run build`, `cd frontend && npm run build`), sau đó `git commit` và `git push origin main` theo đúng quy định trong `AGENT.md`.

---

## Phase 1: Hạ tầng Docker, Observability Stack & Khung Polyglot Repo

- Khởi tạo Parent POM (Java 21, Spring Boot 3.4+) và 4 Java modules: `common-lib`, `api-gateway`, `ticket-service`, `order-payment-service`.
- Khởi tạo khung project **Node.js + TypeScript** cho `notification-service` (Express, KafkaJS, Socket.IO, Mongoose, `qrcode`, `prom-client`, Pino JSON logger).
- Viết `docker-compose.yml` tích hợp đầy đủ: PostgreSQL 16 (tạo sẵn 2 DB `ticket_db` và `order_db`), Redis 7 (bật AOF & `notify-keyspace-events Ex`), Apache Kafka (KRaft), MongoDB 7, **Prometheus** (scrape cả Java services lẫn Node.js service), **Loki**, **Promtail**, và **Grafana** (kèm dashboard JSON cấu hình sẵn).
- Xây dựng `common-lib` (`PageResponse<T>`, `ApiResponse<T>`, `GlobalExceptionHandler`, Kafka Event DTOs, TraceId filter) và **API Gateway** (Port 8080: JWT Filter, CORS, Rate Limiter, route sang cả Java services và Node.js WebSocket/REST).

## Phase 2: `ticket-service` (Java) — Sự kiện, Redis Memory-First Seat Map & Redisson Lock

- Tạo Flyway migration (`V1__init_ticket_schema.sql`) cho bảng `events`, `seat_tiers`, `seats` với đầy đủ Composite/Unique Indexes và `@Version`.
- Cấu hình `open-in-view=false`, `FetchType.LAZY` mặc định, viết các repository sử dụng `@EntityGraph`, JPQL Projection và `PageResponse<T>` (Zero N+1).
- Triển khai **Redis Seat Engine**:
  - Nạp sơ đồ ghế lên Redis Hash (`event:seats:{eventId}`).
  - Khóa ghế bằng **Redisson `RLock`** (`lock:seat:{eventId}:{seatCode}`) + tạo Hold Key (`hold:seat:{eventId}:{seatCode}` TTL 360s).
  - Lắng nghe **Redis Keyspace Expiration** để tự động nhả ghế hết hạn và bắn sự kiện `seat.released` lên Kafka.
- Tạo **Seed Data tự động**: **12 sự kiện** đa dạng và tổng cộng **~120 ghế** phân bổ qua các sự kiện với trạng thái thực tế (`AVAILABLE`, `SOLD`).

## Phase 3: `order-payment-service` (Java) — Đơn hàng Snapshot, SePay VietQR & Ví nội bộ

- Tạo Flyway migration (`V1__init_order_payment_schema.sql`) cho bảng `orders`, `order_items`, `payments`, `wallets`, `wallet_transactions`, `withdrawal_requests`, `processed_events` với đầy đủ Index.
- Triển khai **Payment Strategy**:
  - `SePayQrPaymentStrategy`: Sinh mã VietQR động kèm nội dung `TB{orderCode}`, endpoint `POST /api/payments/sepay/webhook` xác thực API Key và `Idempotency-Key`.
  - `InternalWalletPaymentStrategy`: Trừ tiền trực tiếp từ ví nội bộ bằng `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) và ghi sổ cái `wallet_transactions`.
- Triển khai **Saga Choreography & Auto-Refund**: Bắn `order.paid` lên Kafka; lắng nghe `ticket.failed` để tự động hoàn tiền vào Ví nội bộ (`WalletRefundStrategy`); API xem lịch sử ví phân trang, tạo và duyệt yêu cầu rút tiền.
- Tạo **Seed Data**: 3 tài khoản người dùng mẫu (1 Admin, 2 User có sẵn số dư ví và lịch sử giao dịch/đơn hàng mẫu).

## Phase 4: `notification-service` (Node.js TypeScript) — Socket.IO Realtime & Vé điện tử QR

- Triển khai Kafka Consumer bằng **KafkaJS** (kèm Idempotency check trong MongoDB `processed_events`) lắng nghe các topic `seat.held`, `seat.released`, `ticket.issued`, `payment.refunded`.
- Thiết lập **Socket.IO Server** phân room theo sự kiện (`event:{eventId}`) và người dùng (`user:{userId}`) để đẩy cập nhật sơ đồ ghế và thông báo hoàn tiền/xuất vé theo thời gian thực.
- Sinh mã vé điện tử QR (Base64 PNG qua thư viện `qrcode`) kèm chữ ký HMAC-SHA256 chống giả mạo, lưu vào MongoDB (đã đánh Compound Index) và cung cấp API phân trang chuẩn `PageResponse<T>`: `GET /api/notifications/my-tickets` và `GET /api/notifications`.
- Expose `/metrics` (`prom-client`) và JSON structured logs có gắn `traceId` để Prometheus và Loki giám sát đồng bộ với các service Java.

## Phase 5: Frontend Web Application (`frontend/`) — Giao diện Sản phẩm Hoàn chỉnh

- Khởi tạo React 19 + TypeScript + Vite + Tailwind CSS + TanStack Query + `socket.io-client`.
- Thiết kế giao diện sự kiện chuyên nghiệp, thẩm mỹ cao, responsive đầy đủ 5 phân hệ (không làm trang debug thô):
  1. **Trang Khám phá Sự kiện:** Banner nổi bật, tìm kiếm, lọc theo danh mục/trạng thái, phân trang mượt mà.
  2. **Trang Sơ đồ Ghế Tương tác:** Hiển thị sơ đồ ghế theo khu vực (VIP, Standard, Economy), cập nhật màu ghế realtime qua Socket.IO từ Node.js service, chọn ghế khóa ngay lập tức, đồng hồ đếm ngược `05:00`.
  3. **Trang Thanh toán Đa kênh (Checkout):** Chi tiết đơn hàng Snapshot, chọn thanh toán bằng **Số dư Ví nội bộ** hoặc **Chuyển khoản SePay VietQR** (mã QR động, nút copy nhanh và nút xác nhận giao dịch SePay Sandbox khi chạy dev).
  4. **Trang Vé của tôi & Ví điện tử:** Danh sách vé điện tử kèm mã QR check-in, số dư ví, sổ cái biến động số dư phân trang, form gửi yêu cầu rút tiền về ngân hàng.
  5. **Trang Quản trị (Admin Dashboard):** Thống kê doanh thu, quản lý sự kiện/ghế (có khóa bảo vệ không cho sửa ghế đang giữ trên Redis), và duyệt yêu cầu rút tiền.

## Phase 6: Kiểm thử Tích hợp, Tối ưu Query & Hoàn thiện Observability

- Viết Unit & Integration Test cho các luồng quan trọng:
  - Test tranh chấp khóa ghế đồng thời (20 luồng bấm cùng lúc vào 1 ghế $\rightarrow$ chỉ 1 luồng thành công).
  - Test chống N+1 query (Hibernate Statistics `queryExecutionCount` cố định trên các API phân trang).
  - Test luồng Saga hoàn tiền tự động vào ví nội bộ khi `ticket.failed` và Node.js sinh vé QR khi `ticket.issued`.
- Rà soát lại toàn bộ Dashboard Grafana (hiển thị metrics của cả Java services và Node.js `notification-service`, kèm Loki logs theo `traceId`).
