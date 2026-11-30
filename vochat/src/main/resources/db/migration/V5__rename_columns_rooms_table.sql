BEGIN;

ALTER TABLE rooms RENAME COLUMN creatorid TO creator_id;
ALTER TABLE rooms RENAME COLUMN partnerid TO partner_id;
ALTER TABLE rooms RENAME COLUMN pownumber TO pow_number;
ALTER TABLE rooms RENAME COLUMN partnerpownumber TO partner_pow_number;

COMMIT;