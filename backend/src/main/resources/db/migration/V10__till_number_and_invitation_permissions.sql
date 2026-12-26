ALTER TABLE public.businesses ADD COLUMN IF NOT EXISTS till_number character varying(255);

ALTER TABLE public.employee_invitations
    ALTER COLUMN permissions_json DROP DEFAULT,
    ALTER COLUMN permissions_json TYPE jsonb USING permissions_json::text::jsonb,
    ALTER COLUMN permissions_json SET DEFAULT '{}'::jsonb;
