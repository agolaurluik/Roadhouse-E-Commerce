<a id="readme-top"></a>

<div align="center">
  <h1>Roadhouse Strings</h1>
  <p>
    A full-stack guitar shop web app with customer checkout and admin tools.
  </p>
  <p>
    Browse products, add items to cart, pay with Stripe, track orders, and manage store data from the admin dashboard.
  </p>
  <p>
    <a href="#quick-start-docker-recommended"><strong>Quick Start</strong></a>
    ·
    <a href="#usage-guide"><strong>Usage Guide</strong></a>
    ·
    <a href="#entity-relationship-diagram-simplified"><strong>ER Diagram</strong></a>
  </p>
</div>

## Table of Contents

- [Project Overview](#project-overview)
- [Built With](#built-with)
- [⚠️ Configuration Required Before Running](#-configuration-required-before-running)
- [Configuration Guide](#configuration-guide)
- [Quick Start (Docker Recommended)](#quick-start-docker-recommended)
- [Local Development (Without Docker)](#local-development-without-docker)
- [Usage Guide](#usage-guide)
- [Load Testing](#load-testing)
- [Testing](#testing)
- [Project Structure](#project-structure)
- [Troubleshooting](#troubleshooting)

## Project Overview

Roadhouse Strings is an e-commerce platform focused on guitars and accessories.

What is included:

- Customer storefront (product browsing, filtering, cart, checkout, order history)
- Account features (email/password login, OAuth, password reset, optional 2FA)
- Admin dashboard (products, categories, brands, orders, users, reviews, contact messages)
- Backend integrations (PostgreSQL, RabbitMQ, MailPit, Stripe)

## Built With

- Frontend: React 19 + TypeScript + Vite
- Backend: Java 21 + Spring Boot 3
- Database: PostgreSQL 16
- Messaging: RabbitMQ
- Email testing: MailPit
- Payments: Stripe (test mode)
- Containers: Docker Compose

## Rate Limiting

The app uses layered rate limits so the first checks are specific to the caller, while endpoint limits stay as a last line of defense.

- **Per-IP limits** apply first, especially on `/api/auth/login` and `/api/auth/register`, to slow repeated failed attempts from the same source.
- **Per-user/session limits** apply next, so a single browser session or signed-in user cannot spam requests too quickly.
- **Endpoint limits** apply last and are shared across all callers for broad protection on public API routes.

## Load Testing

Load testing is a way to see how the app behaves when many people use it at the same time. Instead of sending one request over and over, I run a realistic user journey in a loop, usually browse products, add items to a cart, and try checkout, so the results reflect real usage.

- **Concurrency** means how many virtual users are active at once.
- **Response time** shows how long requests take, and this project stops once p90 response time goes above 5 seconds.
- **Success rate** shows how many journeys finished correctly, so we can tell whether the app is still usable under load.
- **Load-test reports** are saved in `backend/logs/load-tests/`, and the latest report is also copied to the repo root for easy review.

Latest copied report: [multi-scenario-load-test-2026-03-30T19-40-26-620Z.md](multi-scenario-load-test-2026-03-30T19-40-26-620Z.md)

Load test results can vary depending on the host device. Bottlenecks happen because of limited CPU, RAM, storage speed and capacity, unstable wifi, potential overheating under heavy workloads.

A solution to these bottlenecks is to host the store on a cloud server, where resources can be managed much more easily based on current needs.

## Testing

Backend automated tests are run with Maven from the `backend` directory.

- Run all backend tests:

```bash
cd backend && ./mvnw test
```

- Run only the checkout E2E integration test:

```bash
cd backend && ./mvnw -Dtest=CheckoutE2EIntegrationTest test
```
For any other tests change the name of the test after ```-Dtest={TEST_NAME_HERE}```

## ⚠️ Configuration Required Before Running

**Important:** This project requires environment configuration before running. Whether you use Docker or local development, you must:

1. **Create `.env` files** with API keys and secrets
2. **Set up external service accounts** (Google Cloud, Stripe, reCAPTCHA)
3. **Generate encryption keys** for the backend

→ **[Jump to Configuration Guide](#configuration-guide)** to set up your `.env` files first, then return here to start the project.

## Entity Relationship Diagram (Simplified)

For a complete schema-level ERD with PK/FK attributes, cardinality, and modality, see [ERD_DETAILED.md](ERD_DETAILED.md).

```mermaid
erDiagram
    USER ||--o{ CART : owns
    CART ||--|{ CART_ITEM : contains
    PRODUCT ||--o{ CART_ITEM : appears_in

    USER ||--o{ ORDER : places
    ORDER ||--|{ ORDER_ITEM : contains
    PRODUCT ||--o{ ORDER_ITEM : purchased_as

    ORDER ||--|| PAYMENT : paid_by
    ORDER ||--o{ REFUND : has

    CATEGORY ||--o{ PRODUCT : groups
    BRAND ||--o{ PRODUCT : makes

    USER ||--o{ PRODUCT_REVIEW : writes
    PRODUCT ||--o{ PRODUCT_REVIEW : receives
    PRODUCT_REVIEW ||--o{ REVIEW_HELPFULNESS : has
    USER ||--o{ REVIEW_HELPFULNESS : votes
```

## Configuration Guide

### You must complete this section first before running the project!

### 1. Clone and Create Environment Files

```bash
git clone <repo-url>
cd roadhousestrings

# Create .env files from templates
cp backend/.env.example backend/.env
cp frontend/.env.example frontend/.env
```

### 2. Set Up Required Keys

These are required and will prevent the app from starting without them:

#### Backend Keys (`backend/.env`)

- **`APP_BOOTSTRAP_ADMIN_EMAIL`** and **`APP_BOOTSTRAP_ADMIN_PASSWORD`**
  - Used for one-time super-admin bootstrap on fresh database
  - Set your own secure local admin login values
  - Password must be at least 8 characters long
  - Example: `admin@example.com` / `MySecurePassword123`

  All users that are seeded have default a default password ```12345678```. So for testing purposes I recommend same password for admin.

- **`APP_JWT_SECRET`**
  - Used to sign JWT access/refresh tokens
  - Generate: `openssl rand -base64 64`
  - Paste the generated value into `backend/.env`

- **`APP_ENCRYPTION_MASTER_KEY`**
  - Used for application-layer encryption/hashing of sensitive values
  - Generate: `openssl rand -base64 32`
  - Paste into `backend/.env`

### 3. Set Up External Service Accounts (Optional)

These services enable OAuth login, captcha protection, and payment processing. Without them, those features will be disabled.

#### Google Cloud (Optional — required for OAuth login)

1. Go to [Google Cloud Console](https://console.cloud.google.com)
2. Create a new project or select existing one
3. Enable **Google+ API** and **OAuth 2.0** APIs
4. Create OAuth 2.0 credentials (Web application):
   - Add your local redirect URIs: `http://localhost:5173`, `http://localhost:3000`
   - Add redirect URIs: `http://localhost:8080/login/oauth2/code/google`, `https://localhost:8443/login/oauth2/code/google` (if using TLS profile, docker uses it)
5. Copy Client ID and Secret into your `.env` files:
   - `backend/.env`: `GOOGLE_CLIENT_ID=...` and `GOOGLE_CLIENT_SECRET=...`
   - `frontend/.env`: `VITE_GOOGLE_CLIENT_ID=...`

#### Google reCAPTCHA (Optional — required for registration captcha)

1. Go to [Google reCAPTCHA Admin Console](https://www.google.com/recaptcha/admin)
2. Create a new site (reCAPTCHA v2 — "I'm not a robot")
3. Add domains: `localhost`, `127.0.0.1`
4. Copy keys into your `.env` files:
   - `backend/.env`: `RECAPTCHA_SECRET_KEY=...`
   - `frontend/.env`: `VITE_RECAPTCHA_SITE_KEY=...`
5. To disable captcha testing: set `recaptcha.enabled=false` in backend properties

#### Stripe (Optional — required for payment checkout)

1. Go to [Stripe Dashboard](https://dashboard.stripe.com)
2. In **Developers → API Keys**, copy the test keys:
   - `backend/.env`: `APP_STRIPE_SECRET_KEY=sk_test_...`
   - `frontend/.env`: `VITE_STRIPE_PUBLISHABLE_KEY=pk_test_...`
3. For **webhook secret**:
   - **Option 1 :** Get from Stripe Dashboard → Developers → Webhooks → select endpoint → copy Signing secret into `APP_STRIPE_WEBHOOK_SECRET=whsec_...`
   - **Option 2 (simpler):** Use Stripe CLI to forward webhooks locally:

```bash
# Install Stripe CLI following instructions in Stripe Docs:
```https://docs.stripe.com/stripe-cli/install```

# Authenticate and start forwarding:
stripe login
stripe listen --print-secret --forward-to http://localhost:8080/api/payments/stripe/webhook

# Copy the printed whsec_... into backend/.env
```

### 4. Optional Frontend Routing (Advanced)

If you need custom API routing:
- `frontend/.env`: `VITE_API_BASE_URL=...`
- `frontend/.env`: `VITE_BACKEND_BASE_URL=...`

---

## Quick Start (Docker Recommended)

**Prerequisites:** Complete the [Configuration Guide](#configuration-guide) above first.

**System Requirements:**
- Docker Desktop (or Docker Engine + Compose plugin)
- Git

**Steps:**

1. Make sure the Configuration is complete

2. Ensure local TLS certificates exist (missing by default):

```bash
./scripts/generate-local-tls.sh
```

3. Start everything:

```bash
docker compose up --build
```

4. Open the app:

- Storefront: https://localhost:3000
- MailPit inbox: http://localhost:8025
- RabbitMQ management: http://localhost:15672 (name: guest / pass: guest locally and with docker)

5. Stop the stack:

```bash
docker compose down
```

**Data persistence:**

- PostgreSQL data is stored in Docker volume `db_data`.
- To fully reset data and seed again:

```bash
docker compose down -v
docker compose up --build
```

- Once everything is running and backend is seeded, open ```https://localhost:3000/``` in your browser. You will get an message saying that connection is not private, because the cert that is being used is self-signed. You can ignore that without any worries and click ```advanced``` and ```Proceed to localhost (unsafe)```.


## Local Development (Without Docker) on linux.

Use this mode if you want separate frontend/backend.

**Prerequisites:** Complete the [Configuration Guide](#configuration-guide) above first.

**System Requirements:**

- Java 21
- Node.js 20+
- PostgreSQL running on localhost:5432 with database `roadhouse_db`
- RabbitMQ running on localhost:5672
- MailPit running on localhost:1025 (UI on 8025)
- OpenSSL

**Steps:**

 #### Before running frontend and backend:

 * Make sure the following services are installed and running on default ports:

    - PostgreSQL (database: roadhouse_db)
    - RabbitMQ
    -  MailPit

  #### Official documentation for installation:

    - PostgreSQL: https://www.postgresql.org/docs/
    - RabbitMQ: https://www.rabbitmq.com/documentation.html
    - MailPit: https://github.com/axllent/mailpit 

* start Rabbitmq and PostgreSQL. Database must be manually created. (Note that these are not universal commands and different ones might be required on your linux system.):

  ```sudo service rabbitmq-server start```

  ```sudo service postgresql start```

  ```sudo rabbitmq-plugins enable rabbitmq_management```

  # one-time: create admin user for local backend defaults (if missing)
  ```sudo rabbitmqctl add_user admin admin || true```
  ```sudo rabbitmqctl set_user_tags admin administrator```
  ```sudo rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"```

* and in separate terminal run Mailpit:
    
    ```mailpit```

1. Start backend:

```bash
cd backend
./mvnw spring-boot:run
```

2. Start frontend:

```bash
cd frontend
npm install
npm run dev
```

3. Open frontend at http://localhost:5173

**Helpful shortcut:**

- `scripts/run-local.sh` starts local services + backend + frontend in a tmux session.

## Usage Guide

1. Open the storefront and browse products.
2. Add products to cart and continue to checkout.
3. Sign in (or create an account) to save account data and view orders.
4. Place an order and track it from the Order History page.
5. For store management, sign in as admin and open admin dashboard.

Fresh database demo accounts:

- Super admin: admin@example.com / 12345678
- Example customer: jaan.saar01@example.com / 12345678

---

**Need to configure something?** See the [Configuration Guide](#configuration-guide) above for complete setup instructions for all services and API keys.

## Project Structure

```text
roadhousestrings/
|- backend/          # Spring Boot API
|- frontend/         # React + Vite app
|- certs/            # Local TLS certificates
|- scripts/          # Utility scripts (local run, TLS, load test)
|- jmeter/           # Load test plans and reports
`- docker-compose.yml
```

## Project Functionalities

Roadhouse Strings includes a complete commerce flow for both customers and admins: catalog browsing, cart management, checkout, Stripe payments, order tracking, and store operations.

### Customer Flow

- Browse and search products by name, price, brand, and category.
- Add items to cart as a signed-in user or as a guest.
- Choose shipping at checkout and place the order.
- Pay with Stripe and receive updated order/payment status.
- Track orders (signed-in history or guest tracking by order number + email).

### Cart and Checkout

- Signed-in carts and guest carts are both supported.
- Guest carts are tied to a guest token and can be converted into full checkout flow.
- Checkout supports stock reservation and reservation release to reduce overselling during payment.
- Shipping options are loaded from backend checkout services.

### Payments

- Stripe payment intents are created after checkout.
- Payment confirmation is handled via API and Stripe webhook events.
- Refund visibility and manual refund operations are available to admins.

### Admin Commerce Operations

Admins can manage all core commerce entities:

- Products (single create/update/delete and bulk upload)
- Categories and brands
- Orders and order status updates
- Refunds and reservation monitoring
- Flagged review moderation and contact message handling

## Troubleshooting


- I need OpenSSL:
  - If using powershell (admin):
```bash
choco install openssl.light -y
```
- and in vsc powershell terminal
```bash
  $env:Path += ";C:\Program Files\OpenSSL\bin"
  openssl version
```
  - If usin bash:
```bash
  sudo apt update
  sudo apt install -y openssl
```
- Browser warns about HTTPS certificate:
  - This is expected for local self-signed certs. Continue to the site.

- Registration fails with captcha errors:
  - Set a valid `VITE_RECAPTCHA_SITE_KEY` in `frontend/.env`.

- Checkout card form does not load in local frontend mode:
  - Set `VITE_STRIPE_PUBLISHABLE_KEY` in `frontend/.env` and restart frontend.

- Want a clean seeded database:
  - Run `docker compose down -v`, then `docker compose up --build`.

- Docker shows old seed counts (for example, 46 guitars):
  - Run `docker compose down -v --remove-orphans`.
  - Run `docker compose build --no-cache backend`.
  - Run `docker compose up`.

- How to disable Captcha.
  - Frontend .env file  and backend application.properties have fields that have to be set false to do that.

- How to run backend tests or specific tests.
  - all:
    ```bash
      cd /home/agolaurluik/roadhousestrings/backend
      ./mvnw test
    ```
  - category or one specific from it:
    ```bash
      cd /home/agolaurluik/roadhousestrings/backend
      ./mvnw -Dtest=RefreshTokenRotationTest test
    ```

    ```bash
      cd /home/agolaurluik/roadhousestrings/backend
      ./mvnw -Dtest=RefreshTokenRotationTest#refreshTokenSingleUseValidation test
    ```


## Known Issues

- Logging in during checkout (as guest) can cause some issues with stock being locked.

- Lacking user login validation on frontend (Backend is doing it well)