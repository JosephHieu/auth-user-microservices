
# auth-user-microservices

Hệ thống Backend dựa trên kiến trúc Microservices xây dựng bằng **Java 21 & Spring Boot 3**, tích hợp Messaging Queue (RabbitMQ), Database Per Service (PostgreSQL), cùng các Pattern nâng cao như **Transactional Outbox** và **Idempotency với Redis**.

---

## Kiến trúc Hệ thống (Architecture Overview)

```text
                       +-------------------+
                       |      Postman      |
                       +---------+---------+
                                 |
                     HTTP / REST | (JWT Auth)
                                 v
        +------------------------+------------------------+
        |                                                 |
        v                                                 v
+------------------+                              +------------------+
|   Auth Service   |                              |   User Service   |
|   (Spring Boot)  |                              |   Spring Boot    |
+--------+---------+                              +--------+---------+
| PostgreSQL (Auth)|                              | PostgreSQL (User)|
| Redis (Idempotent|                              +------------------+
+--------+---------+                                       ^
         |                                                 |
         | (1. Write Outbox)                               | (3. Consume Event)
         v                                                 |
  +--------------+       (2. Publish Message)       +------+-------+
  | Outbox Table | -------------------------------> |   RabbitMQ   |
  +--------------+                                  +--------------+

```

### Luồng Hoạt động Đăng ký (Sign Up Flow):
1. Client gửi yêu cầu Đăng ký (`POST /api/v1/auth/signup`) tới **Auth Service**.
2. **Auth Service**:
   - Kiểm tra **Idempotency Key** qua Redis để tránh trùng lặp request.
   - Lưu thông tin Auth (`username`, `password_hash`) vào Database Auth.
   - Ghi Event `UserCreated` vào bảng `outbox_events` trong **cùng 1 Database Transaction**.
3. **Outbox Publisher/Scheduler** quét bảng `outbox_events` và phát Message tới **RabbitMQ**.
4. **User Service** (Consumer) lắng nghe Queue từ RabbitMQ, nhận Event và tạo thông tin chi tiết người dùng (`username`, `fullname`, `age`) vào Database User.


## Thiết kế Kỹ thuật & Design Patterns

### 1. Design Patterns áp dụng
* **Singleton Pattern**:
  * **Vị trí áp dụng**: Được quản lý mặc định trong Spring Container (IoC Context). Các Bean như `@Service`, `@Repository`, `JwtTokenProvider` đều chạy dưới dạng Singleton Scope.
  * **Khi nào sử dụng**: Cần duy nhất một instance trên toàn ứng dụng để dùng chung, giúp tối ưu hóa bộ nhớ RAM và tài nguyên khởi tạo.
* **Proxy Pattern**:
  * **Vị trí áp dụng**: Sử dụng qua Spring AOP (Dynamic Proxy) bọc quanh các phương thức đánh dấu `@Transactional` hoặc `@PreAuthorize`.
  * **Khi nào sử dụng**: Cần can thiệp/bổ sung các logic phụ trợ (mở/commit transaction, kiểm tra Token/Quyền) trước và sau khi thực thi hàm chính mà không làm sửa đổi code nghiệp vụ bên trong.

### 2. Lập trình Hướng đối tượng (OOP)
* **Inheritance & Polymorphism (Kế thừa & Đa hình)**: 
  * Áp dụng trong xử lý Exception tập trung (`@RestControllerAdvice`). Lớp cha `BaseCustomException` định nghĩa cấu trúc Response lỗi chung, các Exception con như `UserAlreadyExistsException` hay `InvalidTokenException` kế thừa và ghi đè HTTP Status Code / Message tương ứng.

### 3. Advanced Microservices Patterns
* **Transactional Outbox Pattern**:
  * **Mục đích**: Giải quyết bài toán **Dual-Write** (Lưu DB thành công nhưng push Queue thất bại). Đảm bảo tính nhất quán dữ liệu (Eventual Consistency) giữa Auth DB và RabbitMQ.
* **Idempotency với Redis**:
  * **Mục đích**: Ngăn chặn việc gửi trùng request (nhấn đăng ký liên tục) hoặc retry message trùng lặp. Mỗi request mang theo `Idempotency-Key` được lưu tạm trong Redis.


## So sánh: HTTP Direct Call vs. RabbitMQ (Message Queue)

| Tiêu chí | Gọi Trực Tiếp (REST / HTTP) | Gửi Qua Queue (RabbitMQ) |
| :--- | :--- | :--- |
| **Giao tiếp** | Synchronous (Đồng bộ) | Asynchronous (Bất đồng bộ) |
| **Độ phụ thuộc (Coupling)** | High - Auth Service cần biết chính xác URL/Port của User Service. | Low - Auth Service chỉ gửi Message tới Exchange của RabbitMQ. |
| **Khả năng chịu lỗi (Resilience)** | Khi User Service ngưng hoạt động, luồng SignUp lỗi ngay lập tức. | Khi User Service ngưng hoạt động, Message nằm chờ an toàn ở Queue và sẽ được xử lý khi service hoạt động lại. |
| **Thời gian phản hồi (Latency)** | Phải chờ User Service lưu xong DB mới trả response cho client. | Trả response ngay cho client sau khi ghi DB Auth + Outbox (nhanh hơn hẳn). |

---

## Công nghệ & Môi trường

* **Java 21 / Spring Boot 3.x**
* **Spring Security & JWT**: Authentication/Authorization, Access Token & Refresh Token.
* **Spring Data JPA & PostgreSQL**: Quản lý dữ liệu độc lập cho từng Service.
* **RabbitMQ**: Message Broker kết nối 2 Service.
* **Redis**: Cache & Xử lý Idempotency.
* **Docker & Docker Compose**: Bắt buộc chạy môi trường PostgreSQL, RabbitMQ, Redis.

---

## Hướng dẫn Khởi chạy Môi trường (Docker)

### 1. Khởi chạy Hạ tầng
Hệ thống yêu cầu các hạ tầng sau phải chạy trên Docker:

```bash
docker-compose up -d
