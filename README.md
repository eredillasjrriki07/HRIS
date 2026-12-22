# HRIS

A modular monolith (Java 27, Spring Boot 4.2, PostgreSQL). The first module is Identity & Access.

| Module | Contains |
|---|---|
| `identity-contracts` | The only part of Identity that other HRIS modules may use |
| `identity-domain` | Business rules, plain Java |
| `identity-application` | Use cases, plain Java |
| `identity-infrastructure` | Database, JWT, password hashing, e-mail |
| `identity-api` | REST endpoints under `/api/v1` and access control |
| `hris-server` | The runnable application |
| `hris-web` | The website: Next.js, TypeScript and Redux Toolkit. Not a Maven module |

## Run it locally

You need JDK 27, Node 26, PostgreSQL 18 on port 5432 and Mailpit on its default ports (SMTP 1025, web page 8025). Run these from the project root.

1. Create local secrets (once): `java dev/LocalSetup.java`
2. Create the database (once): run the statements in `dev/create-database.sql` one at a time in pgAdmin, as `postgres`
3. Start Mailpit
4. Start the application: choose **HRIS (local)** in IntelliJ, or

   ```
   ./mvnw package -DskipTests
   java -jar hris-server/target/hris-server-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
   ```
5. Start the website: `cd hris-web`, `npm install` (the first time), `npm run dev`

The website is at http://localhost:3000.
The API is at http://localhost:8080/api/v1 and all e-mails arrive at http://localhost:8025.
Browse and try the API at http://localhost:8080/scalar (local profile only).
Sign in as `admin@hris.localhost` with the password in `.local/secrets.properties`. The website
then asks you to choose your own password.

To start again with an empty database, stop the application, drop the `hris` database in pgAdmin and run only the
`create database` statement again.

## Build and test

`./mvnw verify` (Docker must be running: the tests use their own temporary PostgreSQL)

In `hris-web`: `npm test`, `npm run lint`, `npm run typecheck` and `npm run build`

## Settings for a deployment

There are no defaults for these. Each can also be an environment variable, e.g. `SPRING_DATASOURCE_URL`.

| Setting | Meaning |
|---|---|
| `spring.datasource.url`, `.username`, `.password` | Database, as the restricted application role |
| `spring.flyway.url`, `.user`, `.password` | The same database, as the role that owns the tables |
| `hris.identity.database.app-role` | Name of the application role, so that migrations grant it access |
| `spring.mail.host`, `.port`, `.username`, `.password` | SMTP server |
| `hris.identity.mail.from` | Sender address |
| `hris.identity.mail.accept-invitation-url`, `.reset-password-url` | Frontend pages; the token follows as `#token=...` |
| `hris.identity.jwt.issuer`, `.audience` | Written into and checked in every access token |
| `hris.identity.jwt.signing-key-id` | ID of the key that signs new tokens |
| `hris.identity.jwt.signing-key` | Its private key: PKCS#8 PEM, P-256, e.g. `file:/run/secrets/jwt-private.pem` |
| `hris.identity.jwt.public-keys.<id>` | Public key for each key ID that is still accepted |
| `hris.identity.initial-admin.email`, `.display-name`, `.password` | First Super Admin; only needed while there are no users |
| `hris.identity.web.allowed-origins` | Frontend addresses, if it is not served from the API's own address |
| `server.forward-headers-strategy` | `native` behind a trusted proxy; otherwise rate limits and audit see the proxy's IP |

For the website, set `NEXT_PUBLIC_API_URL` when running `npm run build`, unless the API is served from the same address.
The two must share a site (e.g. `hr.example.com` and `api.example.com`), or browsers will not send the sign-in cookie.

Run **one instance only**: the caches and rate limits are kept in memory. Serve it over HTTPS.
