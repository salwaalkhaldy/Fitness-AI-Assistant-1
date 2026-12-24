# Start and stop the Railway services from the terminal

Railway charges for CPU and memory while a service is running. Stopping every service brings the cost down to a small storage fee for the volumes. Your data, variables and volumes are kept.

All commands run in a terminal opened in the project root folder (`Fitness-AI-Assistant-1`). In VS Code, open one with **Ctrl + `**.

## 1. One-time setup

```powershell
npm install -g @railway/cli
railway login                                    # sign in through the browser
railway link --project truthful-eagerness --environment production
```

On a PC that has already done this, skip it.

## 2. Stop everything

```powershell
.\infra\railway-toggle.ps1 stop
```

- The script stops the 8 app services first, then the databases.
- A line saying `No deployments found ... failed` only means that service was already stopped.

## 3. Start everything

```powershell
.\infra\railway-toggle.ps1 start
```

- The script starts the databases first, then the app services.
- It uses `railway redeploy --from-source`, so services whose deployment was removed are rebuilt from GitHub (apps) or their Docker image (databases).
- Start everything 2–3 days before you need the site, so there is time to fix problems.

## 4. If Windows blocks the script

```powershell
powershell -ExecutionPolicy Bypass -File .\infra\railway-toggle.ps1 stop
```

Use `start` in place of `stop` to start.

## 5. Check what's running

```powershell
railway status --json | python -c "import sys,json;d=json.load(sys.stdin);[print(n['node']['serviceName'],(n['node'].get('latestDeployment') or {}).get('status')) for n in d['environments']['edges'][0]['node']['serviceInstances']['edges']]"
```

| Status | Meaning |
|---|---|
| `SUCCESS` | Running, and costs money |
| `None`, `FAILED`, `CRASHED`, `REMOVED` | Not running |

## 6. Single-service commands

```powershell
railway down -s chat-service -y       # stop one service
railway redeploy -s chat-service -y   # start one service
railway logs -s chat-service          # show its logs
```

## 7. Service names

Here are the service names the script uses. If you rename a service on Railway, update the lists in [`infra/railway-toggle.ps1`](../infra/railway-toggle.ps1).

- **App services:** `frontend`, `api-gateway`, `user-service`, `profile-service`, `chat-service`, `knowledge-service`, `file-service`, `chart-service`
- **Databases and storage:** `Postgres`, `Redis`, `qdrant`, `neo4j`, `minio`, `Console`, `Bucket`

## ⚠️ Remember

Every push to `main` restarts the app services, even after you stop them. Turn off auto-deploy on each app service (**Service → Settings → Source**), or run `stop` again after you push.
