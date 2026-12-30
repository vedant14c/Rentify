# SpaceHub demo handoff

This branch is for synthetic data only. Use one backend instance. No deployment, database import or remote push is part of this handoff.

## Validate in isolation

Use JDK 21 and Maven 3.9. From OfficeSpaces run `./mvnw -B "-Dtest=Demo*Test" clean package`. The demo startup test uses a private H2 in-memory database in MySQL compatibility mode. The original ApplicationTests depends on local configuration and is excluded. Keep provider credentials out of builds. From Frontend use Node 22.12 or newer, npm ci and npm run build. The existing Axios client reads VITE_API_URL at build time.

## Backend after separate approval

1. Create a new empty TiDB Starter schema named spacehub_demo with a dedicated user restricted to that schema. Do not import SQL files. Never reuse production credentials. Keep the TLS endpoint hostname intact. Connector/J uses port 4000 with VERIFY_IDENTITY. No DB_URL is needed for the demo profile.
2. Configure Render Free as Docker using repository root, OfficeSpaces/Dockerfile.render, and health check /healthz. Leave automatic publication off while reviewing. The image selects the demo profile, excludes old static assets, and runs only demo tests. Use Render's PORT.
3. Set TIDB_HOST (hostname only), DB_USERNAME, DB_PASSWORD, JWT_SECRET_KEY (fresh random 32+ bytes encoded in Base64), FRONTEND_URL (exact production Vercel origin without trailing slash), CORS_ALLOWED_ORIGINS (comma-separated exact origins). JWT_EXPIRATION_TIME is optional in milliseconds.
4. First startup only on the empty schema, set DEMO_DDL=update and DEMO_SEED=true. Optional DEMO_OWNER_PASSWORD and DEMO_ADMIN_PASSWORD must be distinct generated secrets of at least 16 characters. Without these the synthetic owner has an unknown random password and no admin is created. The accounts use owner@spacehub.invalid and admin@spacehub.invalid. Do not publish credentials. Three fictional listings are inserted together only when all tables are empty. An ordinary demo tenant can register separately. Never use real personal details.
5. Verify /healthz and /properties/approved, then remove DEMO_SEED, DEMO_DDL and the seed passwords, redeploy and confirm the same listings persist. Defaults are seeding off and schema validation. Restrict the database account to DML after initialization. An existing schema with incompatible columns needs independent review. No automatic destructive migration is provided.
6. Set CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY and CLOUDINARY_API_SECRET for signed uploads and deletion. Use a dedicated account or environment. Only JPEG, PNG and WebP files up to 5 MB each, 12 MB per request are supported. Set BREVO_API_KEY and BREVO_SENDER_EMAIL using a verified sender. The demo profile uses HTTPS email and Cloudinary. Missing credentials disable those operations. For local development the original SMTP and disk providers remain the defaults (MAIL_USERNAME, MAIL_PASSWORD, UPLOAD_DIR). Override locally with MAIL_PROVIDER=brevo and IMAGE_STORAGE=cloudinary.
7. Supply only test RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET. Missing or live-mode IDs block payments. GEMINI_API_KEY and GEMINI_API_URL are optional together. Use the full HTTPS generateContent endpoint without a key or query string. Local keyword search remains available. No Firebase provisioning or background worker is included.
8. On Vercel use the existing Frontend project and set only VITE_API_URL to the Render HTTPS origin, no trailing slash or /api suffix. Check a preview origin explicitly listed in CORS before promotion. Verify browsing, signed-in ownership isolation and denied anonymous writes. Test external integrations only with separate authorization and disposable demo resources. Free service cold starts and quotas may affect responses.

## Rollback

Keep the prior Vercel deployment and API setting. Revert Vercel to that deployment, stop the demo backend and retain the isolated schema for review. Do not attach the original backend to this schema. No production database or file migration is required. If a multi-file upload or database commit fails after an upload, check Cloudinary for orphaned demo assets. Review rate limits for public registration, reset, upload and AI endpoints before sharing broadly. Git ignore rules do not erase historical commits.
