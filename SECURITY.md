# Security changes for the Astro research fork

This fork is experimental. It is not a security certification or a working Astro/LUX MED integration. No patient account was used to develop these changes.

## Protection implemented

- Application HTTP and Telegram logs contain fixed events and HTTP status codes rather than messages, URLs, query strings, headers, cookies, bodies, or call results. JSON serialization is silent. Parser and transport errors discard remote content and nested causes. Conversation handlers do not log arbitrary message/state objects or exception payloads. Safe string representations protect session/token models from accidental interpolation.
- Password encryption uses AES-256-GCM with a fresh 96-bit nonce, a 128-bit authentication tag and a versioned format/context. Decryption rejects tampered ciphertext, wrong keys and legacy ciphertext with a fixed message and no nested cause.
- SECURITY_SECRET is mandatory: generate a random 32-byte key encoded as 64 hex characters. No built-in fallback. The validation checks format and rejects obvious placeholders; it cannot prove the key was randomly generated. Keep the key stable and outside git, database backups and logs.
- DB_PASSWORD is mandatory. Compose does not publish PostgreSQL ports. Application logging defaults to INFO; regression tests also enable DEBUG to ensure safety does not depend on that default.
- Telegram password collection is disabled unless ALLOW_TELEGRAM_PASSWORD_LOGIN=true is deliberately configured. Enabling it sends passwords through Telegram and retains that privacy risk. Existing authorized Telegram users/sessions and monitoring are not globally disabled by this flag.
- Missing portal JWT no longer falls back to another token type. This does not implement MFA or bypass any portal protections.

## Configuration and running only your reviewed code

Generate a key locally with `python3 -c 'import secrets; print(secrets.token_hex(32))'`. Generate a separate database password. Populate an untracked `docker/secrets.env` from the template. Do not send these values to an AI model or commit them. Do not rotate a key on a populated database without a migration plan.

The Compose files now require a local `luxmed-bot:astro-hardening` image and will not pull the upstream image. After the Java 25 tests pass, build the local artifact/image:

```sh
./gradlew :server:prepare
# docker/version is an untracked label used by the existing Dockerfile.
printf 'astro-security-local' > docker/version
docker build -t luxmed-bot:astro-hardening docker/
# --env-file also supplies Compose interpolation; env_file alone does not.
docker compose --env-file docker/secrets.env -f docker/docker-compose.yml config --quiet
```

The container build and live deployment are separate checks; they are not covered by the JVM tests. The inherited PostgreSQL 10.x images remain an upgrade blocker for real deployment. Do not silently reuse old volumes with a different PostgreSQL major version. Image digest pinning, dependency/CVE review and non-root container hardening remain outstanding.

## Existing installations and migration

The new cipher intentionally rejects Jasypt ciphertext. No automatic legacy decryption, data deletion or key rotation is performed. Existing accounts require a separately planned migration or reauthentication. In Astro use the future provider-authorized login/session flow; do not enable Telegram password collection merely to bypass this blocker.

If a previous deployment may have logged real credentials, removing logging does not erase existing logs, backups or Telegram messages. Treat previously exposed passwords/tokens as compromised: the account owner should rotate the password and revoke sessions using the official portal, then apply an appropriate retention/removal procedure. No real secrets were accessed or rotated during this change.

## Limits

AES-GCM protects stored passwords from modification and disclosure only while its separate master key remains secret. The running process must decrypt credentials for the inherited login flow; JVM Strings cannot be reliably erased. Database access plus the master key compromises stored passwords. This patch is not a replacement for Keychain/provider session authorization in Astro, MFA support, consent enforcement, or approval of each booking. Automatic booking code remains present upstream and is not connected to Astro.

## Validation

Verified on Temurin 25.0.5.1+2 with Gradle 9.5.0: 86 tests passed (53 API, 1 Telegram, 32 server), including 12 added security regression tests. Mockito is loaded explicitly as a startup Java agent in tests; runtime self-attachment is not required. The Gradle distribution SHA-256 is pinned. YAML syntax and database port isolation were checked separately. No live portal or Docker deployment was tested.

Run `./gradlew test` on Java 25. Tests use synthetic marker strings, local HTTP stubs, mocks and an in-memory database, not patient accounts. The regression suite checks HTTP/Telegram/session logging, JSON errors, token model string representations, authenticated encryption/tampering, and disabled password collection. See the pull request for actual test results and limitations.
