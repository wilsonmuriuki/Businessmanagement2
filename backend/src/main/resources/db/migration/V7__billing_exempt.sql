ALTER TABLE businesses ADD COLUMN IF NOT EXISTS billing_exempt BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE business_subscriptions ALTER COLUMN current_period_start DROP NOT NULL;
ALTER TABLE business_subscriptions ALTER COLUMN current_period_end DROP NOT NULL;

ALTER TABLE business_subscriptions DROP CONSTRAINT IF EXISTS business_subscriptions_status_check;
ALTER TABLE business_subscriptions ADD CONSTRAINT business_subscriptions_status_check
    CHECK (status IN ('PENDING_PAYMENT', 'TRIALING', 'ACTIVE', 'PAST_DUE', 'EXPIRED', 'CANCELLED'));

CREATE UNIQUE INDEX IF NOT EXISTS uq_subscription_invoices_checkout_request_id
    ON subscription_invoices(checkout_request_id) WHERE checkout_request_id IS NOT NULL;
