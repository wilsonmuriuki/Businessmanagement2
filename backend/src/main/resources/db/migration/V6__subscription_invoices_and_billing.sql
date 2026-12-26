CREATE TABLE subscription_invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    subscription_id UUID NOT NULL REFERENCES business_subscriptions(id) ON DELETE CASCADE,
    amount NUMERIC(12, 2) NOT NULL DEFAULT 300.00,
    currency_code VARCHAR(10) NOT NULL DEFAULT 'KES',
    billing_period_start TIMESTAMPTZ NOT NULL,
    billing_period_end TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'PAID', 'FAILED', 'CANCELLED')),
    payment_provider VARCHAR(30) NOT NULL DEFAULT 'MPESA',
    checkout_request_id VARCHAR(120),
    provider_receipt_number VARCHAR(80) UNIQUE,
    paid_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_invoices_business ON subscription_invoices (business_id);
