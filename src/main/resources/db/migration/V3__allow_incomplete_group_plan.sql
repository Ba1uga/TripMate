ALTER TABLE travel_groups
    ALTER COLUMN target_city DROP NOT NULL,
    ALTER COLUMN travel_date DROP NOT NULL;

ALTER TABLE travel_groups
    DROP CONSTRAINT IF EXISTS ck_travel_groups_target_city;
