# HealthDekho – Insurance Policy Management & AI Recommendation System

Spring Boot 3.5.7 (Java 21) + React (Vite) + PostgreSQL + Spring AI (Amazon Bedrock).

## Project structure

```
HealthDekho/
├── backend/                       Spring Boot REST API (port 8080)
│   ├── src/main/java/com/healthdekho/
│   │   ├── controller/            REST endpoints (thin: receive request -> call service)
│   │   ├── service/               Business logic + PremiumCalculator (all money/date rules)
│   │   ├── repository/            Spring Data JPA interfaces (database access)
│   │   ├── entity/                JPA entities = database tables, + enums
│   │   ├── dto/                   Java records sent to / received from the frontend
│   │   ├── ai/                    Spring AI client (the ONLY class that calls Bedrock)
│   │   ├── security/              JWT + Spring Security config
│   │   ├── exception/             Custom exceptions + GlobalExceptionHandler
│   │   └── config/                Swagger config
│   ├── src/main/resources/
│   │   ├── application.yml        Configuration (values come from environment / .env)
│   │   └── db/migration/          Flyway SQL: V1 = schema.sql, V2 = data.sql (unchanged)
│   └── .env.example               Copy to .env and fill in
└── frontend/                      React app (port 5173)
    └── src/
        ├── api/axiosClient.js     Axios + JWT token handling
        ├── context/AuthContext    Logged-in user shared with all pages
        ├── components/            NavBar, ProtectedRoute, Loading, Message
        └── pages/                 One file per screen
```

## Run locally

### 1. Database
Create an empty **UTF8** database named **healthdekho**. Flyway creates all tables and sample data automatically on the first start.

```sql
CREATE DATABASE healthdekho TEMPLATE template0 ENCODING 'UTF8'
    LOCALE_PROVIDER icu ICU_LOCALE 'en-US' LC_COLLATE 'C' LC_CTYPE 'C';
```
UTF8 matters on Windows: there PostgreSQL defaults to `WIN1252`, which cannot store characters such as `₹` that the AI writes in its answers. (AWS RDS uses UTF8 by default.)

### 2. Backend
```bash
cd backend
copy .env.example .env        # then edit .env: DB password, COMMON_PASSWORD, JWT secret, AWS keys
mvnw.cmd spring-boot:run      # Windows   (Mac/Linux: ./mvnw spring-boot:run)
```
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html (login via `/api/auth/login`, copy the token, click **Authorize**)
- Unit tests: `mvnw.cmd test`

### 3. Frontend
```bash
cd frontend
npm install
npm run dev
```
Open http://localhost:5173

## Demo logins

Every user logs in with the same password: the `COMMON_PASSWORD` value in `backend/.env`.

| User | Email | Notes |
|---|---|---|
| Rahul Sharma | rahul@gmail.com | Has HDK-2026-1001 (2 installments paid) |
| Priya Verma | priya@gmail.com | Has HDK-2026-1002 (1st installment paid late, with penalty) |
| Amit Kumar | amit@gmail.com | Has HDK-2026-1003 |
| Neha Singh | neha@gmail.com | No policies |
| Vikas Mehta | vikas@gmail.com | No policies |
| Admin | admin@healthdekho.com (`ADMIN_EMAIL`) | Not stored in the database; can search and pay for any policy |

## REST API

| Method | URL | Who | Feature |
|---|---|---|
| POST | /api/auth/login | public | FR-1 A Login |
| GET | /api/customers/me | logged in | Profile (pre-fills registration) |
| GET | /api/policies/my | customer | FR-1 B Dashboard |
| GET | /api/products/available | customer | FR-1 C Available products |
| GET | /api/products/{id} | customer | One product |
| POST | /api/recommendations | customer | FR-2 AI recommendations |
| GET | /api/policies/preview?productId=&startDate= | customer | FR-3 calculated values |
| POST | /api/policies | customer | FR-3 Register policy |
| GET | /api/policies/{policyNumber} | owner / admin | FR-4 A/B Details + schedule |
| POST | /api/payments | owner / admin | FR-4 C Pay installments |
| GET | /api/policies/search?policyNumber=&customerName=&dateOfBirth=&page=&size= | logged in | FR-5 Search |

## Business rules

| Rule | Where in code |
|---|---|
| Age = completed years (`Period.between`) | `PremiumCalculator.calculateAge` |
| Maturity date = start date + term | `PremiumCalculator.calculateMaturityDate` |
| Total premium = premium × installments per year × term | `PremiumCalculator.calculateTotalPremium` |
| Installment N due = start + (N-1) × 1/3/6/12 months; grace = due + 1 month | `PremiumCalculator.calculateDueDate / calculateGracePeriodEnd` |
| Late (after grace end) → penalty 10% of the full installment premium, charged once | `PremiumCalculator.penaltyFor` |
| One policy per customer per product (DB `UNIQUE(customer_id, product_id)`) | `PolicyService.validateRegistration`, `ProductService.findAvailableProducts` |
| Entry age must be within product min/max | `PolicyService.validateRegistration` |
| Start date: today or future, never past | `PolicyRegistrationRequest` (`@FutureOrPresent`) + service |
| Pay oldest installment first; several selected → each paid in full; partial only for one | `PaymentService.validateSelection` |
| Penalty is collected first, then premium; can't pay more than outstanding | `PaymentService.payInstallment` |
| OVERDUE is worked out from today's date (stored status can be stale) | `PremiumInstallment.getCurrentStatus` |
| Policy is FULLY_PAID only when every installment is PAID | `PolicyService.calculatePaymentStatus` |
| AI only ranks/explains; products not in our eligible list are dropped; AI failure → error, nothing saved | `RecommendationService.recommend` |

## How it works (request flow)

**Every request:** React page → `axiosClient` adds `Authorization: Bearer <token>` → `JwtAuthFilter` checks the token and sets the logged-in user → `SecurityConfig` checks the role → Controller → Service (rules + calculations) → Repository (SQL via JPA) → PostgreSQL. The service converts entities to DTO records, which go back as JSON. Any exception is turned into a clean JSON error by `GlobalExceptionHandler`.

**Login (FR-1 A):** The database has no password column. Every user logs in with the same password, `COMMON_PASSWORD` from `.env`. `AuthService` checks it, then decides the role: the `ADMIN_EMAIL` from `.env` is the ADMIN, any email in the `customers` table is a CUSTOMER, anything else is refused (401). `JwtService` creates a token holding the email + role, signed with `JWT_SECRET`; React stores it in `localStorage`. On every request `JwtAuthFilter` reads the email and role back from the token.

**Registration (FR-3):** the page loads `/customers/me` and `/policies/preview` (backend calculates maturity and total). On submit, `PolicyService.registerPolicy` validates (age, duplicate, dates), builds the policy and all installments, and saves them in one `@Transactional` call (cascade).

**Payment (FR-4):** `PaymentService.makePayment` locks the policy row (`SELECT ... FOR UPDATE`) so the same installment can't be paid twice at once, validates the selection, applies the penalty, splits the amount into penalty and premium, updates the installment and inserts a `premium_payments` row (the history). It all runs in one transaction.

**AI (FR-2):** Java first filters the products (active, not owned, age-eligible). `RecommendationAiClient` sends the customer inputs and that list to Bedrock, and Spring AI converts the JSON answer into `List<AiSuggestion>`. The service keeps only codes that exist in the list, saves them to `policy_recommendations`, and returns them.

## Java 21 features used

- **Records** for all DTOs (`dto/*`)
- **Switch expressions** (`PremiumFrequency.installmentsPerYear`, `InstallmentResponse.from`)
- **Pattern matching with instanceof** (`GlobalExceptionHandler.handleValidation`)
- **Text blocks** (`"""`) for AI prompts and JPQL
- **java.time**: `LocalDate`, `Period`, `YearMonth` (premium period)
- **BigDecimal** for all money; **Optional** for lookups; **Streams/Collectors** (`toSet`, `toMap`, `groupingBy`)

## Deploying to AWS (later)

- Database: Amazon RDS for PostgreSQL 17 → set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.
- Backend: build with `mvnw.cmd package` and run the jar (Elastic Beanstalk / App Runner / EC2). Give the server an IAM role with `bedrock:InvokeModel` and leave the AWS keys empty.
- Frontend: set `VITE_API_URL` to the backend URL, run `npm run build`, and host `dist/` on S3 + CloudFront. Set `CORS_ALLOWED_ORIGINS` on the backend to the frontend URL.

Out of scope: claims (FE-1). The `insurance_claims` table exists in the schema, but no code uses it.
