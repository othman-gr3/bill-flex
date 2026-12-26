# Run from the V7 project with Docker Desktop running.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Invoke-Compose {
    docker compose @args
    if ($LASTEXITCODE -ne 0) { throw "Docker Compose failed: $args" }
}
Invoke-Compose up -d mailpit kafka-ui
Invoke-Compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --describe --topic notification.email.requested
Invoke-Compose up -d --build
$api = 'http://localhost:8000/service-facturation/invoices'
$inbox = 'http://localhost:8025/api/v1'
$ready = $false
for ($i = 0; $i -lt 60; $i++) {
    try {
        $invoices = Invoke-RestMethod $api -TimeoutSec 5
        $null = Invoke-RestMethod 'http://localhost:8000/service-clients/clients/3' -TimeoutSec 5
        $null = Invoke-RestMethod 'http://localhost:8000/service-abonnements/subscriptions/3' -TimeoutSec 5
        $ready = $true
        break
    } catch { Start-Sleep -Seconds 3 }
}
if (!$ready) { throw 'Gateway or business services unavailable. Check docker compose logs.' }
$month = (Get-Date -Day 1).AddMonths(1)
$used = @($invoices | Where-Object subscriptionId -eq 3 | Select-Object -ExpandProperty periode)
while ($used -contains $month.ToString('yyyy-MM')) { $month = $month.AddMonths(1) }
$key = 'v7-' + [guid]::NewGuid().ToString()
$body = @{
    clientId = 3
    subscriptionId = 3
    periode = $month.ToString('yyyy-MM')
    echeance = $month.AddMonths(1).ToString('yyyy-MM-dd')
    lignes = @(@{libelle='Starter V7'; quantite=1; prixUnitaire=29})
} | ConvertTo-Json -Depth 4
$created = Invoke-RestMethod $api -Method Post -ContentType 'application/json' -Headers @{'Idempotency-Key'=$key} -Body $body
if ($created.statut -ne 'BROUILLON') { throw 'Expected BROUILLON' }
$before = @((Invoke-RestMethod "$inbox/messages").messages.ID)
$since = [DateTime]::UtcNow.AddSeconds(-2).ToString('yyyy-MM-ddTHH:mm:ssZ')
$issued = Invoke-RestMethod "$api/$($created.id)/emettre" -Method Patch
if ($issued.statut -ne 'EMISE') { throw 'Expected EMISE' }
Write-Host "Facture $($issued.id) - correlationId=$key"
for ($i=0; $i -lt 30; $i++) {
    Start-Sleep -Seconds 2
    $logs = Invoke-Compose logs --no-color --since $since service-facturation notification-service
    $pub = $logs | Where-Object { $_ -match "Message publi.*eventId=([a-f0-9-]+) factureId=$($issued.id) " } | Select-Object -Last 1
    if ($pub -notmatch 'eventId=([a-f0-9-]+)') { continue }
    $eventId = $Matches[1]
    $trace = @($logs | Where-Object { $_ -like "*eventId=$eventId*" })
    if (!($trace -match 'Message re') -or !($trace -match 'E-mail envoy')) { continue }
    foreach ($msg in (Invoke-RestMethod "$inbox/messages").messages) {
        if ($before -contains $msg.ID -or $msg.To.Address -notcontains 'finance@maghreb-log.ma') { continue }
        $mail = Invoke-RestMethod "$inbox/message/$($msg.ID)"
        if ($mail.Subject -match "Facture .* $($issued.id) " -and $mail.Text.Contains($issued.periode)) {
            $trace
            Write-Host "Mailpit OK - $($mail.Subject) - $($issued.periode)"
            Write-Host 'Kafka UI http://localhost:8090  |  Mailpit http://localhost:8025'
            return
        }
    }
}
throw 'Missing Kafka logs or matching Mailpit message. Inspect docker compose logs.'
