# 🤖 AGENT.md — Quy chuẩn Kỹ thuật & Luật Vận hành Dự án TicketBlitz

Tài liệu này là bộ luật gốc bắt buộc cho mọi tác vụ phát triển mã nguồn trong dự án **TicketBlitz** (Polyglot Microservices: Java 21 Spring Boot + Node.js TypeScript). Mọi thay đổi đều phải tuân thủ nghiêm ngặt các quy tắc dưới đây.

---

## 1. Cấu trúc Thư mục Chuẩn (Maven Multi-Module + Node.js Service + React SPA)

```text
ticketblitz-platform/
├── pom.xml                          # Parent POM (Java 21, Spring Boot 3.4+, dependencyManagement)
├── docker-compose.yml               # Postgres, Redis, Kafka (KRaft), Mongo, Prometheus, Loki, Grafana
├── .env.example                     # Mẫu cấu hình biến môi trường (SePay, JWT, DB, Redis, Kafka)
├── monitoring/                      # Cấu hình Prometheus, Loki, Promtail, Grafana Dashboards
├── common-lib/                      # Java Shared DTOs, Kafka Events, PageResponse<T>, Exception, TraceId
├── api-gateway/                     # Java Spring Cloud Gateway (8080): JWT Filter, Rate Limit, CORS
├── ticket-service/                  # Java Spring Boot (8081): Events, Redisson Lock, Redis Hash, Ticket DB
├── order-payment-service/           # Java Spring Boot (8082): Orders, SePay Webhook, Wallet Ledger, Order DB
├── notification-service/            # Node.js 20 + TypeScript (8083): KafkaJS, Socket.IO, QR Ticket, MongoDB
└── frontend/                        # React 19 + TypeScript + Vite + Tailwind + TanStack Query
```

---

## 2. Luật Tối ưu Database, Index, Query & Phân trang (BẮT BUỘC 100%)

Để tránh hoàn toàn các lỗi hiệu năng ở các dự án trước, **tuyệt đối tuân thủ 5 quy tắc sau** trên cả Java (PostgreSQL) và Node.js (MongoDB):

### 2.1. Chống lỗi N+1 Query (Zero N+1 Policy)
- **Java / JPA:**
  - Mọi quan hệ `@ManyToOne`, `@OneToMany`, `@ManyToMany` bắt buộc khai báo `fetch = FetchType.LAZY`. Cấm tuyệt đối `FetchType.EAGER`.
  - Cấm gọi getter của collection lazy trong vòng lặp `for` / `stream().map(...)`.
  - Bắt buộc dùng `@EntityGraph(attributePaths = {...})` hoặc `LEFT JOIN FETCH` cho quan hệ `@ManyToOne` / `@OneToOne`, và `@BatchSize(size = 50)` hoặc truy vấn gom `WHERE parent_id IN (:ids)` cho danh sách con phân trang.
  - Cấu hình `spring.jpa.properties.hibernate.default_batch_fetch_size=50` và `spring.jpa.open-in-view=false` trên tất cả Java services.
- **Node.js / Mongoose (`notification-service`):**
  - Cấm truy vấn `Model.findOne()` / `Model.findById()` bên trong vòng lặp `for` hoặc `Promise.all(items.map(...))`. Dùng `.lean()` cho toàn bộ truy vấn đọc danh sách để giảm overhead của Mongoose Document.

### 2.2. Bắt buộc Phân trang (Mandatory Pagination)
- **Cấm trả về mảng không giới hạn** cho mọi API lấy danh sách trên cả Java và Node.js (`GET /events`, `GET /orders`, `GET /wallet/transactions`, `GET /admin/withdrawals`, `GET /notifications`, `GET /my-tickets`).
- Mọi endpoint danh sách bắt buộc nhận `page` (mặc định `0`), `size` (mặc định `12` hoặc `20`, giới hạn tối đa `max = 100`), `sort` và trả về cấu trúc JSON thống nhất `PageResponse<T>` trên toàn hệ thống (kể cả `notification-service` bằng Node.js):
  ```json
  {
    "items": [],
    "page": 0,
    "size": 12,
    "totalElements": 100,
    "totalPages": 9,
    "hasNext": true
  }
  ```
- Ngoại lệ duy nhất: Sơ đồ ghế của 1 sự kiện cụ thể (`GET /events/{eventId}/seats`) được đọc trực tiếp từ **Redis Hash** (`HGETALL event:seats:{eventId}`).

### 2.3. Quy tắc Đánh Index (Flyway SQL & MongoDB Indexes)
- **PostgreSQL (Flyway `V1__init_schema.sql`):**
  - `events`: `INDEX idx_events_status_start_time (status, start_time)`, `INDEX idx_events_category_status (category, status)`.
  - `seats`: `UNIQUE INDEX uq_seats_event_code (event_id, seat_code)`, `INDEX idx_seats_event_status (event_id, status)`.
  - `orders`: `UNIQUE INDEX uq_orders_code (order_code)`, `INDEX idx_orders_user_created (user_id, created_at DESC)`, `INDEX idx_orders_status_created (status, created_at DESC)`.
  - `order_items`: `INDEX idx_order_items_order_id (order_id)`.
  - `wallets`: `UNIQUE INDEX uq_wallets_user_id (user_id)`.
  - `wallet_transactions`: `UNIQUE INDEX uq_wallet_tx_idempotency (idempotency_key)`, `INDEX idx_wallet_tx_wallet_created (wallet_id, created_at DESC)`.
  - `withdrawal_requests`: `INDEX idx_withdraw_status_created (status, created_at DESC)`, `INDEX idx_withdraw_user_created (user_id, created_at DESC)`.
  - `processed_events`: `UNIQUE INDEX uq_processed_event_id (event_id)`.
- **MongoDB (`notification-service` — Mongoose Schema Indexes):**
  - `notifications`: Compound index `{ userId: 1, createdAt: -1 }`, `{ userId: 1, isRead: 1 }`.
  - `e_tickets`: Unique index `{ ticketCode: 1 }`, `{ eventId: 1, seatCode: 1 }`, compound index `{ userId: 1, createdAt: -1 }`.
  - `processed_events`: Unique index `{ eventId: 1 }` (chống xử lý trùng Kafka message ở Node.js).

### 2.4. Query Tối ưu (Projection & Conditional Update)
- Các màn hình danh sách ngoài trang chủ (`EventSummaryResponse`) dùng **JPQL Constructor Projection**, chỉ `SELECT` các cột hiển thị trên Card.
- Cập nhật trạng thái ghế cuối luồng dùng **Conditional Update** nguyên tử:
  `UPDATE seats SET status = 'SOLD', sold_to_user_id = :userId, version = version + 1 WHERE event_id = :eventId AND seat_code = :seatCode AND status = 'AVAILABLE'`.

---

## 3. Quy chuẩn Thiết kế Code & Giao diện

### 3.1. Backend Polyglot Standards (SOLID & Clean Architecture)
- **Java Services:** Phân tách rõ `controller` $\rightarrow$ `service` (Interface + Impl) $\rightarrow$ `repository` $\rightarrow$ `domain/entity`. Tiền tệ bắt buộc dùng `BigDecimal` (`NUMERIC(15, 2)`).
- **Node.js Service (`notification-service`):** Viết bằng **TypeScript strict mode** (`"strict": true`), phân tách rõ `routes/` $\rightarrow$ `controllers/` $\rightarrow$ `services/` $\rightarrow$ `repositories/` $\rightarrow$ `models/` & `kafka/consumers/`. Dùng chung chuẩn Kafka JSON schema với Java services (`eventId`, `eventType`, `traceId`, `timestamp`, `payload`).
- **Observability đồng nhất:** Cả Java services (Micrometer + Actuator) và Node.js service (`prom-client`) đều mở endpoint `/actuator/prometheus` (hoặc `/metrics`) cho Prometheus scrape và xuất log JSON có `service`, `level`, `traceId`, `message` cho Promtail/Loki.

### 3.2. Frontend (Giao diện Sản phẩm Hoàn chỉnh — KHÔNG làm trang test thô)
- Xây dựng giao diện thương mại hoàn chỉnh, thẩm mỹ cao, responsive (nền tối sang trọng kiểu sự kiện/concert kết hợp điểm nhấn màu rõ ràng cho trạng thái ghế: Xanh trống, Vàng đang giữ, Xám đã bán, Tím ghế của bạn).
- **Tuyệt đối không** tạo các nút bấm kiểu "Test Webhook", "Simulate Kafka", hay form debug thô kệch trên giao diện người dùng. Mọi luồng phải vận hành tự nhiên như sản phẩm thực tế.
- Riêng luồng thanh toán VietQR cung cấp nút *"Xác nhận đã chuyển khoản (SePay Sandbox)"* ở trang Checkout khi chạy môi trường dev để người dùng trải nghiệm trọn vẹn luồng tiền về mà không cần chuyển tiền thật.

---

## 4. Quy tắc Kiểm thử Build & Git Workflow (BẮT BUỘC SAU MỖI PHASE)

- Đảm bảo `.gitignore` ở gốc dự án loại trừ đầy đủ: `target/`, `node_modules/`, `dist/`, `.env`, `.idea/`, `.vscode/`, `*.log`, `*.jar`.
- **Cổng kiểm soát trước khi Commit (Quality Gate):** Tuyệt đối KHÔNG commit khi code chưa build sạch. Trước mỗi lần commit, bắt buộc chạy và đảm bảo pass 100%:
  1. **Java Backend:** `./mvnw clean test-compile` (và `./mvnw test` ở phase có test).
  2. **Node.js Notification Service:** `cd notification-service && npm run build` (pass `tsc` không lỗi).
  3. **Frontend:** `cd frontend && npm run build` (pass `tsc` và Vite bundle).
- **Quy trình Commit & Push:**
  1. Chạy `git status` kiểm tra sạch sẽ.
  2. Tạo commit theo chuẩn **Conventional Commits** bằng tiếng Anh súc tích, đúng phạm vi Phase vừa hoàn thành (ví dụ: `feat(notification): implement nodejs kafka consumer and socketio realtime push`).
  3. Chạy `git push origin main` ngay sau khi commit thành công.