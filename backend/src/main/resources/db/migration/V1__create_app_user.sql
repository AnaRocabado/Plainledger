-- Accounts (spec 002). The email is never stored in plain text (ADR-0012):
--   email_ciphertext: AES-256-GCM, bound to its row through the associated data;
--   email_lookup: HMAC-SHA256 keyed hash of the normalized email, to find an account and keep
--                 emails unique without decrypting anything.
-- The password is stored only as an Argon2id hash (ADR-0010).
create table app_user (
    id               uuid         primary key,
    email_ciphertext bytea        not null,
    email_lookup     bytea        not null,
    password_hash    varchar(255) not null,
    created_at       timestamptz  not null default now(),
    constraint app_user_email_lookup_unique unique (email_lookup),
    constraint app_user_email_lookup_is_sha256 check (octet_length(email_lookup) = 32)
);
