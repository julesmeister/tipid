# Tipid Backend

Spring Boot GraphQL backend for Tipid.

## Important: Backend Main Automatically Deploys to AWS

Changes pushed or merged into the shared backend repository's `main` branch automatically trigger the GitHub Actions deployment workflow.

```text
GitHub main
    |
    v
GitHub Actions
    |
    +-- Run Maven tests
    +-- Build the Docker image
    +-- Push the image to Amazon ECR
    +-- Deploy or update the backend on Amazon ECS
    |
    v
Public AWS HTTPS GraphQL API
```

### Before pushing or merging to `main`

Treat `main` as a deployment branch, not only as a shared source-control branch.

Before updating `main`:

1. Run the complete backend test suite.
2. Review exactly what will be deployed.
3. Confirm no credentials, access tokens, passwords, or secrets are committed.
4. Prefer a feature branch and pull request for substantial changes.
5. Merge only when the change is ready to publish to AWS.
6. Never force-push shared `main`.

A failed test or deployment step prevents the workflow from completing successfully. Check the repository's **Actions** tab after every deployment.

## Repository

```text
https://github.com/alistair-loberternos/tipid-backend
```

## Stack

- Java 21
- Spring Boot 4.2
- Spring Security
- Spring GraphQL
- AWS SDK for Java 2.x
- Amazon Cognito
- Amazon DynamoDB
- Amazon ECR
- Amazon ECS / Fargate
- GitHub Actions
- Maven

## Authentication

Android uses OAuth 2.0 Authorization Code with PKCE through Amazon Cognito. Spring Security validates Cognito access JWTs before allowing authenticated GraphQL operations.

The backend derives current-user identity from the validated JWT principal. Clients must not send an authoritative current-user ID.

```http
Authorization: Bearer <Cognito access token>
```

Never commit:

- AWS credentials
- Cognito client secrets
- access or refresh tokens
- passwords
- private keys
- secret environment files

GitHub Actions authenticates to AWS using OpenID Connect rather than long-lived AWS access keys.

## GraphQL

Endpoint:

```text
POST /graphql
```

US-001 provides:

- `me`: loads the authenticated user's Tipid profile
- `completeProfile`: creates the Tipid profile after Cognito registration

### GraphQL errors

Errors raised while executing an operation use the standard GraphQL `errors` array.
Known application errors include a stable `extensions.code`:

| Code | Meaning |
| --- | --- |
| `VALIDATION_FAILED` | Input validation failed; `extensions.fields` lists the invalid property paths without input values. |
| `INVALID_REQUEST` | A request violates a purchase-sync rule. |
| `PROFILE_ALREADY_EXISTS` | A profile already exists for the authenticated account. |
| `PROFILE_NOT_FOUND` | The requested profile does not exist. |

Unexpected errors use Spring GraphQL's generic internal error response and are logged
server-side. GraphQL parse, schema, and variable-coercion errors use GraphQL's standard
error format. Authentication failures are handled by Spring Security at the HTTP layer.

### Request validation

Use Jakarta Bean Validation annotations with `@Valid` for GraphQL input models, as
in `CompleteProfileInput`. For request rules that cannot be expressed as field
constraints, `RequestValidation` provides `requirePresent`, `requireNotBlank`, and
`require`. These throw `InvalidRequestException`, which is returned as an
`INVALID_REQUEST` GraphQL error. Validation must run before persistence or other
side effects. Error messages must not include submitted values or sensitive data.

## Health Check

The deployment health endpoint is:

```text
GET /health
```

A healthy backend returns:

```json
{"status":"UP"}
```

## DynamoDB

```text
Table: tipid
Region: ap-southeast-1
Partition key: PK
Sort key: SK
```

User profiles use:

```text
PK = IDENTITY#COGNITO#<sub>
SK = PROFILE
```

The ECS application task role currently receives only the DynamoDB permissions required by US-001:

```text
dynamodb:GetItem
dynamodb:PutItem
```

The Android application never accesses DynamoDB directly.

## Configuration

Environment variables:

- `AWS_REGION`: defaults to `ap-southeast-1`
- `TIPID_TABLE_NAME`: defaults to `tipid`
- `SERVER_PORT`: deployment supplies `8080`

## Local Development

The local GraphQL URL is:

```text
http://localhost:8080/graphql
```

Run tests with Maven 3.9+:

```powershell
mvn test
```

On the current corporate machine, use the known-good IntelliJ Maven installation:

```powershell
& "C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.6.3\plugins\maven\lib\maven3\bin\mvn.cmd" --no-transfer-progress test
```

Run locally:

```powershell
mvn spring-boot:run
```

## Deployment Responsibilities

```text
GitHub Actions OIDC role
    +-- Builds and publishes the container
    +-- Creates or updates the ECS deployment

ECS execution role
    +-- Pulls the container image from ECR
    +-- Supports ECS task startup

Backend task role
    +-- Allows Spring Boot to access the Tipid DynamoDB table
```

## Current US-001 Status

- Cognito access-token validation
- Authenticated Spring GraphQL endpoint
- DynamoDB-backed user profiles
- Nullable `me` query for onboarding
- `completeProfile` mutation
- Conditional profile creation
- Public deployment health endpoint
- Maven application-context and unit tests
- Docker packaging
- Amazon ECR repository
- AWS runtime IAM roles
- GitHub Actions deployment automation in progress
