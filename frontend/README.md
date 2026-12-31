# Growfin Email Notification Frontend

Phase 2 provides the React, TypeScript, Vite, Mantine, routing, query, Axios, authentication, and responsive application-shell foundation.

## Prerequisites

- Node.js 22 or compatible
- npm
- Backend available at `http://localhost:8081`

## Setup

```powershell
cd frontend
npm install
Copy-Item .env.example .env
npm run dev
```

The development server is available at the URL printed by Vite, normally `http://localhost:5173`.

## Environment

Copy `.env.example` to `.env` and set:

```text
VITE_API_BASE_URL=http://localhost:8081
```

The Vite development server must be allowed by the backend CORS policy.

## Commands

```powershell
npm run dev
npm run build
npm test
npm run lint
```

## Authentication

The frontend uses the backend `/api/auth/login` and `/api/auth/register` contracts. The access token is kept in `sessionStorage`, attached as a Bearer token, cleared on logout or 401, and decoded locally only for UI navigation and role visibility. The backend remains the authority for authorization.

The application now includes Dashboard, Template Management, Send Email, Email History, ADMIN-only DLQ management, and an intent-based text/voice Mail Assistant. The assistant uses existing APIs and does not claim to provide an external LLM integration.

## Testing

```powershell
npm run lint
npm test
npm run build
```
