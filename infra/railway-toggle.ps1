# Stop or start every GymAI service on Railway in one go.
#   Stop:  .\infra\railway-toggle.ps1 stop
#   Start: .\infra\railway-toggle.ps1 start
# Needs the Railway CLI, logged in and linked to the project (see README notes in chat).
param([Parameter(Mandatory)][ValidateSet('stop','start')][string]$Action)

# Edit these names to match EXACTLY what the Railway canvas shows.
$apps = @('frontend','api-gateway','user-service','profile-service','chat-service',
          'knowledge-service','file-service','charts-service')
$dbs  = @('Redis','qdrant','neo4j','minio','Postgres','Postgres-1','Postgres-2','Postgres-3')

# Stop apps before databases; start databases before apps.
$order = if ($Action -eq 'stop') { $apps + $dbs } else { $dbs + $apps }

foreach ($s in $order) {
    Write-Host "== $Action $s" -ForegroundColor Cyan
    if ($Action -eq 'stop') { railway down --service $s --yes }
    else                    { railway redeploy --service $s --yes }
    if ($LASTEXITCODE -ne 0) { Write-Host "   failed: $s (check the name)" -ForegroundColor Red }
}
