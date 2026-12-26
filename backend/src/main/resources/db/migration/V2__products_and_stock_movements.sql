CREATE TABLE products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    name VARCHAR(180) NOT NULL,
    category VARCHAR(100) NOT NULL,
    barcode VARCHAR(100),
    base_unit VARCHAR(30) NOT NULL DEFAULT 'UNIT',
    selling_price NUMERIC(12, 2) NOT NULL,
    purchase_cost NUMERIC(12, 4),
    current_stock NUMERIC(14, 4) NOT NULL DEFAULT 0,
    min_stock_threshold NUMERIC(14, 4) NOT NULL DEFAULT 0,
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX idx_products_business_barcode_active
ON products (business_id, barcode)
WHERE barcode IS NOT NULL AND is_archived = FALSE;

CREATE TABLE stock_movements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    movement_type VARCHAR(50) NOT NULL,
    input_quantity NUMERIC(14, 4) NOT NULL,
    input_unit VARCHAR(30) NOT NULL,
    base_quantity_delta NUMERIC(14, 4) NOT NULL,
    previous_stock NUMERIC(14, 4) NOT NULL,
    resulting_stock NUMERIC(14, 4) NOT NULL,
    unit_cost NUMERIC(12, 4),
    reference_type VARCHAR(50),
    reference_id UUID,
    reason VARCHAR(255),
    actor_user_id UUID NOT NULL REFERENCES users(id),
    client_operation_id UUID,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_stock_movements_business_product ON stock_movements (business_id, product_id);
