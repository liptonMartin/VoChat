BEGIN;

ALTER TABLE rooms
ADD COLUMN algorithm VARCHAR(16) NOT NULL,
ADD COLUMN encrypt_mode VARCHAR(16) NOT NULL,
ADD COLUMN padding_mode VARCHAR(16) NOT NULL,

ADD CONSTRAINT chk_algorithm CHECK (algorithm IN ('RC6', 'SERPENT')),
ADD CONSTRAINT chk_encrypt_mode CHECK (encrypt_mode IN ('ECB', 'CBC', 'PCBC', 'CFB', 'OFB', 'CTR', 'RANDOM_DELTA')),
ADD CONSTRAINT chk_padding_mode CHECK (padding_mode IN ('ZEROS', 'ANSI_X923', 'PKCS7', 'ISO10126'));

COMMIT;
