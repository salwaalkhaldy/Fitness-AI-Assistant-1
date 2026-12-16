# Deploying to Railway

Each folder below becomes one Railway service, deployed from this GitHub repo's
`main` branch. Create them in one Railway project so they share private networking.
Name each service **exactly** as in the table: the hostnames below depend on it
(`<name>.railway.internal`).

## 1. Databases and infrastructure

| Railway service | How to add |
|---|---|
| `Postgres` | New → Database → PostgreSQL |
| `Redis` | New → Database → Redis |
| `qdrant` | New → Docker Image → `qdrant/qdrant:latest`, volume at `/qdrant/storage` |
| `neo4j` | New → Docker Image → `neo4j:5-community`, var `NEO4J_AUTH=neo4j/<password>`, volume at `/data` |
| `minio` | New → Docker Image → `cgr.dev/chainguard/minio:latest`, start command `server /data --console-address :9001`, vars `MINIO_ROOT_USER`, `MINIO_ROOT_PASSWORD`, volume at `/data` |

Create the four app databases once (Postgres → Data → Query, or `railway connect Postgres`):

```sql
CREATE DATABASE user_db;
CREATE DATABASE profile_db;
CREATE DATABASE chat_db;
CREATE DATABASE file_db;
```

## 2. App services

For each: New → GitHub Repo → this repo, then Settings → **Root Directory** as shown.
The `railway.json` in that folder tells Railway to build its Dockerfile.

| Service name | Root directory | Public domain? |
|---|---|---|
| `api-gateway` | `backend/services/api-gateway` | optional |
| `user-service` | `backend/services/user-service` | no — add a volume at `/app/keys` |
| `profile-service` | `backend/services/profile-service` | no |
| `chat-service` | `backend/services/chat-service` | no |
| `knowledge-service` | `backend/services/knowledge-service` | no |
| `file-service` | `backend/services/file-service` | no |
| `charts-service` | `backend/services/charts-service` | no |
| `frontend` | `frontend` | **yes** — this is the app URL |

## 3. Variables

Use Railway's **Shared Variables** for the ones every Java service needs:

```
REDIS_HOST=${{Redis.REDISHOST}}
REDIS_PORT=${{Redis.REDISPORT}}
REDIS_PASSWORD=${{Redis.REDISPASSWORD}}
JWT_ISSUER=fitness-ai-user-service
USER_SERVICE_HOST=user-service.railway.internal
PROFILE_SERVICE_HOST=profile-service.railway.internal
CHAT_SERVICE_HOST=chat-service.railway.internal
FILE_SERVICE_HOST=file-service.railway.internal
CHARTS_SERVICE_HOST=charts-service.railway.internal
KNOWLEDGE_SERVICE_HOST=knowledge-service.railway.internal
```

Per service:

| Service | Variables |
|---|---|
| `api-gateway` | `PORT=8080`, `CORS_ALLOWED_ORIGINS=https://<frontend domain>` |
| `user-service` | `DB_HOST=${{Postgres.PGHOST}}`, `DB_PORT=${{Postgres.PGPORT}}`, `DB_USERNAME=${{Postgres.PGUSER}}`, `DB_PASSWORD=${{Postgres.PGPASSWORD}}`, `DB_NAME=user_db`, `JWT_KEY_DIR=/app/keys`, `SEED_ADMIN_USERNAME`, `SEED_ADMIN_PASSWORD` (pick a strong one) |
| `profile-service` | the `DB_*` set with `DB_NAME=profile_db` |
| `chat-service` | the `DB_*` set with `DB_NAME=chat_db`, `GEMINI_API_KEY`, `GEMINI_MODEL=gemini-3.5-flash`, `WEB_SEARCH_ENABLED=true` |
| `knowledge-service` | `QDRANT_HOST=qdrant.railway.internal`, `NEO4J_HOST=neo4j.railway.internal`, `NEO4J_USERNAME=neo4j`, `NEO4J_PASSWORD`, `GEMINI_API_KEY`, `GEMINI_MODEL` |
| `file-service` | the `DB_*` set with `DB_NAME=file_db`, `MINIO_ENDPOINT=http://minio.railway.internal:9000`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY` (= MinIO root user/password) |
| `frontend` | `API_GATEWAY_URL=http://api-gateway.railway.internal:8080` |

Each Spring service listens on its fixed port (8080–8086), which is what the
`*.railway.internal` addresses above use.

## 4. Deploy

Push to `main`; Railway rebuilds every service whose root directory changed.
Open the frontend's public domain and sign in with the seed admin account.
Java builds take several minutes each the first time; `knowledge-service` may
restart until Qdrant is reachable.
