-- Add M-Pesa store and till columns to businesses table if not exists
ALTER TABLE public.businesses ADD COLUMN IF NOT EXISTS mpesa_store_number character varying(255);
ALTER TABLE public.businesses ADD COLUMN IF NOT EXISTS mpesa_till_number character varying(255);
ALTER TABLE public.businesses ADD COLUMN IF NOT EXISTS mpesa_c2b_status character varying(255) DEFAULT 'NOT_CONFIGURED' NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_businesses_mpesa_store_number_unique
    ON public.businesses (mpesa_store_number)
    WHERE mpesa_store_number IS NOT NULL;

-- Create mpesa_transactions table if not exists
CREATE TABLE IF NOT EXISTS public.mpesa_transactions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    business_id uuid,
    mpesa_receipt_number character varying(255) NOT NULL,
    amount numeric(38,2) NOT NULL,
    sender_name character varying(255),
    msisdn_masked character varying(255),
    mpesa_timestamp timestamp with time zone NOT NULL,
    status character varying(255) DEFAULT 'UNMATCHED'::character varying NOT NULL,
    matched_receipt_id uuid,
    till_number character varying(255),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT mpesa_transactions_pkey PRIMARY KEY (id),
    CONSTRAINT mpesa_transactions_receipt_key UNIQUE (mpesa_receipt_number)
);

CREATE INDEX IF NOT EXISTS idx_mpesa_tx_business_status
    ON public.mpesa_transactions USING btree (business_id, status);

-- Create receipt_tenders table if not exists
CREATE TABLE IF NOT EXISTS public.receipt_tenders (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    sale_id uuid NOT NULL,
    business_id uuid NOT NULL,
    tender_type character varying(255) DEFAULT 'CASH'::character varying NOT NULL,
    amount numeric(38,2) NOT NULL,
    mpesa_receipt_code character varying(255),
    sender_name character varying(255),
    mpesa_timestamp timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT receipt_tenders_pkey PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_tender_sale_id ON public.receipt_tenders USING btree (sale_id);
CREATE INDEX IF NOT EXISTS idx_tender_mpesa_code ON public.receipt_tenders USING btree (mpesa_receipt_code);

-- Add paid_total and status columns to sales table if not exists
ALTER TABLE public.sales ADD COLUMN IF NOT EXISTS paid_total numeric(38,2) DEFAULT 0.00 NOT NULL;
ALTER TABLE public.sales ADD COLUMN IF NOT EXISTS status character varying(255) DEFAULT 'COMPLETED'::character varying NOT NULL;
