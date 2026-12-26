CREATE TABLE sync_operation_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    client_operation_id UUID NOT NULL UNIQUE,
    operation_type VARCHAR(40) NOT NULL,
    actor_user_id UUID NOT NULL REFERENCES users(id),
    status VARCHAR(20) NOT NULL CHECK (status IN ('APPLIED', 'DUPLICATE_REPLAY', 'CONFLICT', 'REJECTED')),
    result_ref_id UUID,
    detail_message TEXT,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sync_logs_business_client_op ON sync_operation_logs (business_id, client_operation_id);
