# Tipid Backend

Spring Boot GraphQL backend for Tipid.

## Stack

- Java 21
- Spring Boot 4.2
- Spring Security
- Spring GraphQL
- Amazon Cognito
- Amazon DynamoDB

## Authentication

Android uses OAuth 2.0 Authorization Code + PKCE with Amazon Cognito. Spring Security validates Cognito access JWTs before allowing access to GraphQL.

## GraphQL

Endpoint: POST /graphql

US-001 provides:

- me - loads the authenticated user's Tipid profile
- completeProfile - creates the profile after Cognito registration

## DynamoDB

Table: tipid
Region: ap-southeast-1
Partition key: PK
Sort key: SK

User profiles use PK = IDENTITY#COGNITO#<sub> and SK = PROFILE.

## Configuration

Environment variables:

- AWS_REGION - defaults to ap-southeast-1
- TIPID_TABLE_NAME - defaults to tipid

Never commit AWS credentials, access tokens, passwords, or private client secrets.

## Development

Run tests with Maven 3.9+:

mvn test

Run locally:

mvn spring-boot:run

The default GraphQL URL is http://localhost:8080/graphql.

## Repository

https://github.com/alistair-loberternos/tipid-backend
