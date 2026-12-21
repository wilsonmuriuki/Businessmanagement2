# Production Environment Variables Reference

Below is the list of required environment variables for running Duka POS API in production mode (`SPRING_PROFILES_ACTIVE=prod`).

| Environment Variable | Description |
| :--- | :--- |
| `PORT` | HTTP server port (e.g. 8080) |
| `DB_URL` | PostgreSQL JDBC connection URL (e.g. `jdbc:postgresql://postgres.example.com:5432/duka_pos`) |
| `DB_USER` | PostgreSQL database user name |
| `DB_PASSWORD` | PostgreSQL database user password |
| `JWT_SECRET` | Cryptographically secure 256-bit (minimum 32 character) secret key for JWT signing |
| `BILLING_WEBHOOK_SECRET` | Cryptographically secure (minimum 32 character) secret token for M-Pesa webhook authentication |
| `MPESA_DARAJA_ENV` | Safaricom Daraja environment (`sandbox` or `production`) |
| `MPESA_CONSUMER_KEY` | Safaricom Daraja API Consumer Key |
| `MPESA_CONSUMER_SECRET` | Safaricom Daraja API Consumer Secret |
| `MPESA_SHORTCODE` | Safaricom Lipa Na M-Pesa Business Shortcode / Paybill Number |
| `MPESA_PASSKEY` | Safaricom Lipa Na M-Pesa Online Passkey |
| `MPESA_CALLBACK_BASE_URL` | Secure public HTTPS base URL for M-Pesa callbacks (e.g. `https://api.dukapos.com`) |

## Authentication & Onboarding Policy Notes
- **Email Verification**: User registration currently auto-verifies new accounts (`emailVerified = true`) for a frictionless onboarding flow. If an account is explicitly set to `emailVerified = false` in the database, login is denied with HTTP 403 `EMAIL_NOT_VERIFIED`.
