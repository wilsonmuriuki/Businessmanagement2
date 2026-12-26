ALTER TABLE public.business_memberships
    ALTER COLUMN permissions_json DROP DEFAULT,
    ALTER COLUMN permissions_json TYPE jsonb USING permissions_json::text::jsonb,
    ALTER COLUMN permissions_json SET DEFAULT '{}'::jsonb;

UPDATE public.sales SET paid_total = total_amount
WHERE status = 'COMPLETED' AND paid_total = 0;
