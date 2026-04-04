ALTER TABLE IF EXISTS product
    ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE IF EXISTS product
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE;

UPDATE product
SET created_at = NOW()
WHERE created_at IS NULL;

UPDATE product
SET updated_at = COALESCE(updated_at, created_at, NOW())
WHERE updated_at IS NULL;

ALTER TABLE IF EXISTS product
    ALTER COLUMN created_at SET NOT NULL;

ALTER TABLE IF EXISTS product
    ALTER COLUMN updated_at SET NOT NULL;
