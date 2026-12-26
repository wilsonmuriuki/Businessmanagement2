CREATE TABLE sales (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    receipt_number VARCHAR(40) NOT NULL,
    recorded_by_user_id UUID NOT NULL REFERENCES users(id),
    subtotal_amount NUMERIC(12, 2) NOT NULL,
    discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_amount NUMERIC(12, 2) NOT NULL,
    total_cost NUMERIC(12, 2),
    gross_profit NUMERIC(12, 2),
    payment_method VARCHAR(30) NOT NULL DEFAULT 'CASH',
    notes TEXT,
    sold_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    client_operation_id UUID UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_business_receipt UNIQUE (business_id, receipt_number)
);

CREATE TABLE sale_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sale_id UUID NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    product_id UUID NOT NULL REFERENCES products(id),
    product_name_snapshot VARCHAR(180) NOT NULL,
    base_unit_snapshot VARCHAR(30) NOT NULL,
    input_quantity NUMERIC(14, 4) NOT NULL,
    input_unit VARCHAR(30) NOT NULL,
    base_quantity NUMERIC(14, 4) NOT NULL,
    unit_selling_price NUMERIC(12, 2) NOT NULL,
    unit_purchase_cost NUMERIC(12, 4),
    line_discount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    line_total NUMERIC(12, 2) NOT NULL,
    line_cost NUMERIC(12, 2),
    line_profit NUMERIC(12, 2)
);

CREATE INDEX idx_sales_business_date ON sales (business_id, sold_at DESC);
CREATE INDEX idx_sale_items_product ON sale_items (product_id);
