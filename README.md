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
│   │   └── config/                Swagger + AWS credentials config
│   ├── src/main/resources/
│   │   ├── application.yml        Common configuration
│   │   ├── application-local.yml  Local profile (default): localhost DB, Flyway, backend/.env
│   │   ├── application-prod.yml   AWS profile: Secrets Manager, no Flyway, ddl-auto=validate
│   │   └── db/migration/          Flyway SQL: V1 = schema.sql, V2 = data.sql (unchanged)
│   ├── docs/optional-migrations/  Proposed schema changes - NEVER run automatically
│   └── .env.example               Copy to .env and fill in (local only)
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
|---|---|---|---|
| GET | /actuator/health | public | Health check for Elastic Beanstalk → `{"status":"UP"}` |
| POST | /api/auth/login | public | FR-1 A Login |
| GET | /api/customers/me | logged in | Profile (pre-fills registration) |
| GET | /api/policies/my | customer | FR-1 B Dashboard |
| GET | /api/products/available | customer | FR-1 C Available products |
| GET | /api/products/{id} | customer | One product |
| POST | /api/recommendations | customer | FR-2 AI recommendations |
| GET | /api/policies/preview?productId=&startDate= | customer | FR-3 calculated values |
| POST | /api/policies | customer | FR-3 Register policy |
| GET | /api/policies/{policyNumber} | owner / admin | FR-4 A/B Details + schedule |
| POST | /api/payments | owner / admin | FR-4 C Pay installments (send `idempotencyKey` to make retries safe) |
| GET | /api/payments?policyNumber= | owner / admin | FR-4 Payment history |
| GET | /api/policies/search?policyNumber=&customerName=&dateOfBirth=&page=&size= | logged in | FR-5 Search |

## Business rules

| Rule | Where in code |
|---|---|
| Age = completed years (`Period.between`) | `PremiumCalculator.calculateAge` |
| Maturity date = start date + term − 1 day (inclusive), e.g. 2026-11-20 + 20 years → 2046-11-19 | `PremiumCalculator.calculateMaturityDate` |
| Total premium = premium × installments per year × term | `PremiumCalculator.calculateTotalPremium` |
| Installment N due = start + (N-1) × 1/3/6/12 months; grace = due + 1 month | `PremiumCalculator.calculateDueDate / calculateGracePeriodEnd` |
| Late (after grace end) → penalty 10% of the **outstanding** premium, charged once, never on a paid installment. e.g. 1250 premium, 500 paid → penalty 75, still due 825 | `PremiumCalculator.penaltyFor` |
| One policy per customer per product → HTTP 409 (service check + DB `UNIQUE(customer_id, product_id)` for simultaneous requests) | `PolicyService.validateRegistration`, `GlobalExceptionHandler.handleDataIntegrity` |
| Policy number `HDK-<year>-<12 random hex>` from a UUID (safe for simultaneous registrations) | `PolicyService.generatePolicyNumber` |
| Entry age must be within product min/max | `PolicyService.validateRegistration` |
| Start date: today or future, never past | `PolicyRegistrationRequest` (`@FutureOrPresent`) + service |
| Pay oldest installment first; several selected → each paid in full; partial only for one | `PaymentService.validateSelection` |
| Penalty is collected first, then premium; can't pay more than outstanding | `PaymentService.payInstallment` |
| Same payment request sent twice (same `idempotencyKey`) → processed once; payment rows are never updated (`@Immutable`) | `PaymentService.makePayment` |
| OVERDUE is worked out from today's date (stored status can be stale) | `PremiumInstallment.getCurrentStatus` |
| Policy is FULLY_PAID only when every installment is PAID | `PolicyService.calculatePaymentStatus` |
| AI only ranks/explains; invented products, duplicates and incomplete answers are dropped (max 3); AI failure → 503, nothing saved | `RecommendationService.recommend` |

## How it works (request flow)

**Every request:** React page → `axiosClient` adds `Authorization: Bearer <token>` → `JwtAuthFilter` checks the token and sets the logged-in user → `SecurityConfig` checks the role → Controller → Service (rules + calculations) → Repository (SQL via JPA) → PostgreSQL. The service converts entities to DTO records, which go back as JSON. Any exception is turned into a clean JSON error by `GlobalExceptionHandler`.

**Login (FR-1 A):** The database has no password column. Every user logs in with the same password, `COMMON_PASSWORD` from `.env`. `AuthService` checks it, then decides the role: the `ADMIN_EMAIL` from `.env` is the ADMIN, any email in the `customers` table is a CUSTOMER, anything else is refused (401). `JwtService` creates a token holding the email + role, signed with `JWT_SECRET`; React stores it in `localStorage`. On every request `JwtAuthFilter` reads the email and role back from the token.

**Registration (FR-3):** the page loads `/customers/me` and `/policies/preview` (backend calculates maturity and total). On submit, `PolicyService.registerPolicy` validates (age, duplicate, dates), builds the policy and all installments, and saves them in one `@Transactional` call (cascade).

**Payment (FR-4):** `PaymentService.makePayment` locks the policy row (`SELECT ... FOR UPDATE`) so the same installment can't be paid twice at once, validates the selection, applies the penalty, splits the amount into penalty and premium, updates the installment and inserts a `premium_payments` row (the history). It all runs in one transaction.

*Retry protection (idempotency):* the browser creates a UUID for each payment attempt and sends it as `idempotencyKey`. Every transaction reference of that attempt is `TXN-<key>-<installment no.>`. Before paying, the service (still holding the policy lock) looks for references with that prefix; if they exist, it returns the original receipts and charges nothing. The existing `UNIQUE(transaction_reference)` rule is the final safety net, so no schema change was needed. The page keeps the same key after a network/server error and makes a new one after a success or a rejected request. *Limitation:* requests sent without a key (e.g. from Swagger) get a random key, so they are not retry-protected.

**AI (FR-2):** Java first filters the products (active, not owned, age-eligible). `RecommendationAiClient` sends the customer inputs and that list to Bedrock, and Spring AI converts the JSON answer into `List<AiSuggestion>`. The service keeps only valid, unique codes from that list (max 3), saves them to `policy_recommendations`, and returns them with a rank.

*Audit trail (within the existing table):* `customer_goal` stores goals + preferred term + preferred type, `customer_age` the age, `ai_model` the Bedrock model id, `created_at` the time. The request id, rank, prompt version (`RecommendationAiClient.PROMPT_VERSION`) and model version (only if Bedrock reports it - never guessed) are returned by the API and written to the log as `AUDIT recommendation: ...`. Registering from a recommendation sends its `recommendationId`; the backend checks it belongs to the customer and product and logs `AUDIT recommendation selected: ...`. Storing these extra fields in the database needs new columns - see the **not applied** proposal in `backend/docs/optional-migrations/PROPOSAL_recommendation_audit.sql`.

## Java 21 features used

- **Records** for all DTOs (`dto/*`)
- **Switch expressions** (`PremiumFrequency.installmentsPerYear`, `InstallmentResponse.from`)
- **Pattern matching with instanceof** (`GlobalExceptionHandler.handleValidation`)
- **Text blocks** (`"""`) for AI prompts and JPQL
- **java.time**: `LocalDate`, `Period`, `YearMonth` (premium period)
- **BigDecimal** for all money; **Optional** for lookups; **Streams/Collectors** (`toSet`, `toMap`, `groupingBy`)

## Configuration profiles

| | `local` (default) | `prod` (`SPRING_PROFILES_ACTIVE=prod`) |
|---|---|---|
| Database | localhost:5432/healthdekho from `backend/.env` | Company RDS; credentials from AWS Secrets Manager |
| Schema | Flyway creates it (V1 + V2), Hibernate `ddl-auto: none` | **Flyway off**, Hibernate `ddl-auto: validate` (checks, never changes), `sql.init.mode: never` |
| Port | 8080 | `${PORT:5000}` (Elastic Beanstalk) |
| `.env` file | loaded | not used |
| CORS | http://localhost:5173 | `CORS_ALLOWED_ORIGINS` (required) |

Missing essential configuration stops the application at startup with a clear message (the values are never printed): unreadable secret, missing `SPRING_DATASOURCE_*` / `CORS_ALLOWED_ORIGINS`, `JWT_SECRET` shorter than 32 characters, or no login password.

## Deploying to AWS (Elastic Beanstalk + CloudFront)

### Backend - Elastic Beanstalk (Java 21)
1. Build: `cd backend` → `mvnw.cmd -DskipTests package` → upload `target/healthdekho-backend-1.0.0.jar`.
2. Environment properties:

| Variable | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `AWS_REGION` | `ap-south-1` |
| `SECRET_NAME` | `prod/capstone` |
| `CORS_ALLOWED_ORIGINS` | the CloudFront URL, e.g. `https://d123abc.cloudfront.net` |
| `BEDROCK_CONVERSE_MODEL` | `global.anthropic.claude-haiku-4-5-20251001-v1:0` |
| `INSURANCE_ADMIN_PASSWORD` *or* `COMMON_PASSWORD` | the common login password (`COMMON_PASSWORD` wins if both are set) |
| `JWT_SECRET` | a new random string of 32+ characters (never reuse the local one) |
| `ADMIN_EMAIL` | optional, default `admin@healthdekho.com` |

`COMMON_PASSWORD` and `JWT_SECRET` may instead be added as keys to the `prod/capstone` secret - every key of the secret becomes a configuration property.

3. The secret `prod/capstone` (JSON) provides `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, and optionally `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`. It is loaded by Spring Cloud AWS (`spring.config.import: aws-secretsmanager:...`) **before** the datasource is created.
4. Credentials:
   - The secret is always read with the AWS default credentials chain → the **EC2 instance role** needs `secretsmanager:GetSecretValue` on `prod/capstone`. (No circular dependency: no key from the secret is needed to read the secret.)
   - Bedrock uses the keys from the secret if they are present, otherwise the instance role (`config/AwsCredentialsConfig`). Without keys, the role needs `bedrock:InvokeModel` for the Claude Haiku 4.5 inference profile and its foundation model.
5. Health check path: `/actuator/health` (returns `{"status":"UP"}`, or 503 if the database is unreachable).
6. Production never runs migrations: Flyway is disabled. The schema must already match `schema.sql`; `ddl-auto=validate` stops startup if it does not.

### Frontend - S3 + CloudFront
1. Leave `VITE_API_URL` empty → the app calls `/api` on its own domain. Run `npm run build` and upload `dist/` to S3.
2. CloudFront: default behavior → S3; behavior `/api/*` → the Elastic Beanstalk environment (allow all HTTP methods, forward the `Authorization` header, caching disabled).
3. For React routes such as `/dashboard`, add CloudFront custom error responses 403 and 404 → `/index.html` with status 200.

(If you cannot route `/api/*` through CloudFront, set `VITE_API_URL=https://<backend-url>/api` before building.)

Out of scope: claims (FE-1). The `insurance_claims` table exists in the schema, but no code uses it.
