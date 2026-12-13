# 🎟️ TicketBlitz — Event Ticketing & Distributed Wallet Platform

**TicketBlitz** là nền tảng quản lý và phân phối vé sự kiện trực tuyến được xây dựng theo kiến trúc **Polyglot Microservices & Event-Driven** (kết hợp **Java 21 Spring Boot** và **Node.js TypeScript**), hỗ trợ giữ chỗ thời gian thực, thanh toán tự động qua **SePay VietQR**, quản lý **Ví nội bộ (Internal Ledger)** và giám sát tập trung.

---

## 🏗️ Kiến trúc Tổng quan (System Overview)

```text
                        ┌─────────────────────────────────────────┐
                        │   React 19 + TypeScript (Web Portal)    │
                        └────────────────────┬────────────────────┘
                                             │ HTTP / REST + Socket.IO (WebSocket)
                                             ▼
                        ┌─────────────────────────────────────────┐
                        │     API Gateway (Spring Cloud Gateway)  │
                        │                 :8080                   │
                        └──────┬─────────────┬─────────────┬──────┘
                               │             │             │
              ┌────────────────┘             │             └────────────────┐
              ▼                              ▼                              ▼
┌──────────────────────────┐   ┌──────────────────────────┐   ┌──────────────────────────┐
│      Ticket Service      │   │  Order & Payment Service │   │   Notification Service   │
│   (Java 21 / Spring)     │   │   (Java 21 / Spring)     │   │  (Node.js / TypeScript)  │
│          :8081           │   │          :8082           │   │          :8083           │
└────────────┬─────────────┘   └────────────┬─────────────┘   └────────────┬─────────────┘
             │                              │                              │
             │        ┌─────────────────────┴─────────────────────┐        │
             └───────►│         Apache Kafka (Event Bus)          │◄───────┘
                      └─────────────────────┬─────────────────────┘
                                            │
         ┌──────────────────────────────────┼──────────────────────────────────┐
         ▼                                  ▼                                  ▼
┌─────────────────┐                ┌─────────────────┐                ┌─────────────────┐
│     Redis 7     │                │   PostgreSQL    │                │     MongoDB     │
│ (Lock & Cache)  │                │ (ticket & order)│                │ (Notifications) │
└─────────────────┘                └─────────────────┘                └─────────────────┘
```

---

## 🧩 Danh sách Services & Tech Stack

| Module / Service | Port | Công nghệ chính | Lưu trữ | Trách nhiệm |
| :--- | :--- | :--- | :--- | :--- |
| `api-gateway` | `8080` | Java 21, Spring Cloud Gateway, Redis | Redis | Định tuyến, xác thực JWT, Rate Limiting |
| `ticket-service` | `8081` | Java 21, Spring Boot 3.4, Redisson | PostgreSQL (`ticket_db`), Redis | Quản lý sự kiện, sơ đồ ghế, khóa/giữ chỗ |
| `order-payment-service` | `8082` | Java 21, Spring Boot 3.4, Spring Kafka | PostgreSQL (`order_db`) | Đơn hàng, SePay VietQR Webhook, Ví nội bộ |
| `notification-service` | `8083` | Node.js 20, TypeScript, Express, KafkaJS, Socket.IO, `qrcode` | MongoDB (`notif_db`) | Đẩy trạng thái ghế realtime, sinh vé QR, thông báo |
| `frontend` | `5173` | React 19, TypeScript, Vite, Tailwind CSS | — | Giao diện đặt vé, thanh toán, ví và quản trị |
| `monitoring` | `3000` / `9090` | Prometheus, Grafana, Loki, Promtail | — | Thu thập metrics, gom log tập trung và cảnh báo |

---

## 📋 Yêu cầu Môi trường (Prerequisites)
- **Java Development Kit (JDK):** 21+
- **Node.js:** 20+ (kèm `npm`)
- **Docker & Docker Compose:** v2.20+

---

## 🚀 Hướng dẫn Cài đặt & Chạy Hệ thống (Quick Start)

### Bước 1: Cấu hình biến môi trường
```bash
cp .env.example .env
```

### Bước 2: Khởi chạy hạ tầng (Databases, Redis, Kafka, Observability)
```bash
docker compose up -d
```

### Bước 3: Khởi chạy các Java Microservices
```bash
# 1. API Gateway
./mvnw -pl api-gateway spring-boot:run

# 2. Ticket Service
./mvnw -pl ticket-service spring-boot:run

# 3. Order & Payment Service
./mvnw -pl order-payment-service spring-boot:run
```

### Bước 4: Khởi chạy Node.js Notification Service
```bash
cd notification-service
npm install
npm run dev
```

### Bước 5: Khởi chạy Frontend
```bash
cd frontend
npm install
npm run dev
```

---

## 🔗 Địa chỉ Truy cập & Tài khoản Mặc định

### Endpoints
- **Web Application:** `http://localhost:5173`
- **API Gateway:** `http://localhost:8080`
- **Grafana (Metrics & Loki Logs):** `http://localhost:3000` (`admin` / `admin123`)
- **Prometheus:** `http://localhost:9090`

### Tài khoản Dữ liệu Mẫu (Seed Data)
- **Quản trị viên (Admin):** `admin@ticketblitz.vn` / `Admin@123`
- **Người dùng 1 (Số dư ví: 2.500.000đ):** `user1@ticketblitz.vn` / `User@123`
- **Người dùng 2 (Số dư ví: 500.000đ):** `user2@ticketblitz.vn` / `User@123`

---

## 📚 Tài liệu Kỹ thuật Liên quan
- [`ARCHITECTURE_PATTERNS.md`](./ARCHITECTURE_PATTERNS.md) — Chi tiết luồng xử lý dữ liệu, Polyglot Microservices, Saga Choreography và Design Patterns.
- [`DECISIONS.md`](./DECISIONS.md) — Nhật ký các quyết định kiến trúc (ADR).
- [`ROADMAP.md`](./ROADMAP.md) — Lộ trình triển khai các giai đoạn phát triển.
- [`AGENT.md`](./AGENT.md) — Quy chuẩn mã nguồn, tối ưu truy vấn DB và quy trình Git.