# Spring Boot E-Commerce Microservices Architecture

A distributed **Spring Boot 3.3** microservices architecture featuring:
- **Service Discovery**: Netflix Eureka
- **API Gateway**: Spring Cloud Gateway
- **Auth Microservice**: Spring Security with JWT token generation and role management
- **Product Microservice**: Independent product catalog with MySQL persistence
- **Order Microservice**: Order placement, history, and status with **`RestTemplate`** inter-service communication to Product Service
- **MySQL Database**: Separate schema per microservice (`auth_db`, `product_db`, `order_db`)

---

## 🏛️ System Architecture

```mermaid
flowchart TD
    Client["Client / Postman / Frontend"] -->|Port 8080| Gateway["API Gateway\n(Spring Cloud Gateway)"]
    
    Gateway --> Discovery["Eureka Discovery Server\n(Port 8761)"]
    
    Gateway -->|/api/auth/**| AuthSvc["Auth Service\n(Port 8081)\nDatabase: auth_db"]
    Gateway -->|/api/products/**| ProductSvc["Product Service\n(Port 8082)\nDatabase: product_db"]
    Gateway -->|/api/orders/**| OrderSvc["Order Service\n(Port 8083)\nDatabase: order_db"]
    
    OrderSvc ==>|RestTemplate HTTP Calls\n(Deduct Stock / Verify Product)| ProductSvc
```

---

## 📦 Microservices Breakdown

| Service | Port | Database | Responsibilities |
|---------|------|----------|------------------|
| **`discovery-service`** | `8761` | None | Netflix Eureka Service Registry |
| **`api-gateway`** | `8080` | None | Single entry point routing requests to registered microservices |
| **`auth-service`** | `8081` | `auth_db` | User registration, login, JWT issuance, BCrypt password hashing |
| **`product-service`** | `8082` | `product_db` | Product catalog CRUD, stock reservation & restoration endpoints |
| **`order-service`** | `8083` | `order_db` | Order lifecycle, uses **`RestTemplate`** to verify and deduct stock from `product-service` |

---

## 🔄 How RestTemplate Communication Works

When a user places an order at `POST http://localhost:8080/api/orders`:

```
User -> API Gateway (8080) -> Order Service (8083)
                                  │
                                  ├─ [RestTemplate GET] ─────────► Product Service (8082)
                                  │  (Fetch product snapshot & check stock)
                                  │
                                  ├─ [RestTemplate PUT] ─────────► Product Service (8082)
                                  │  (Deduct stock with Auth Header forward)
                                  │
                                  └─ Save Order to MySQL `order_db`
```

1. **`RestTemplateConfig.java`**:
   Configured with `@LoadBalanced` so `RestTemplate` resolves logical Eureka service names:
   ```java
   @Bean
   @LoadBalanced
   public RestTemplate restTemplate() {
       return new RestTemplate();
   }
   ```
2. **`ProductServiceClient.java`**:
   Invokes `http://product-service/api/products/{id}` and `http://product-service/api/products/{id}/deduct-stock?quantity=...` while forwarding the authorization token.

---

## 🛢️ Database Configuration (MySQL)

Each microservice has its own independent database schema:
- **`auth-service`**: `jdbc:mysql://localhost:3306/auth_db`
- **`product-service`**: `jdbc:mysql://localhost:3306/product_db`
- **`order-service`**: `jdbc:mysql://localhost:3306/order_db`

All connection URLs include `createDatabaseIfNotExist=true` so you don't need to create them manually. 
To adjust username or password, edit `application.properties` in each service folder:
```properties
spring.datasource.username=root
spring.datasource.password=YOUR_PASSWORD
```

---

## 🚦 Startup Order

For the services to discover each other cleanly, start them in this sequence:

1. **`discovery-service`** (`port 8761`):
   ```bash
   cd discovery-service
   mvn spring-boot:run
   ```
   *Dashboard accessible at: `http://localhost:8761`*

2. **`auth-service`** (`port 8081`):
   ```bash
   cd auth-service
   mvn spring-boot:run
   ```

3. **`product-service`** (`port 8082`):
   ```bash
   cd product-service
   mvn spring-boot:run
   ```

4. **`order-service`** (`port 8083`):
   ```bash
   cd order-service
   mvn spring-boot:run
   ```

5. **`api-gateway`** (`port 8080`):
   ```bash
   cd api-gateway
   mvn spring-boot:run
   ```

---

## 🔑 Default Credentials

- **Admin Account**: `admin` / `admin123`
- **User Account**: `user` / `user123`

---

## 🧪 Testing with cURL (All via Gateway Port 8080)

### 1. Login to obtain JWT Token
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"usernameOrEmail": "user", "password": "user123"}'
```

### 2. View Products
```bash
curl -X GET http://localhost:8080/api/products
```

### 3. Place Order (Order Service calls Product Service via RestTemplate)
```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <USER_JWT_TOKEN>" \
  -d '{
    "shippingAddress": "100 Innovation Way, Silicon Valley, CA",
    "items": [
      { "productId": 1, "quantity": 1 }
    ]
  }'
```

### 4. View User Orders
```bash
curl -X GET http://localhost:8080/api/orders/my-orders \
  -H "Authorization: Bearer <USER_JWT_TOKEN>"
```

### 5. Cancel Order (Restores Stock via RestTemplate)
```bash
curl -X PUT http://localhost:8080/api/orders/1/cancel \
  -H "Authorization: Bearer <USER_JWT_TOKEN>"
```
