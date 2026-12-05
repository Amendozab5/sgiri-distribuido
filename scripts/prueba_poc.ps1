# Prueba de humo de la POC Java contra docker compose (http://localhost:8080).
# Uso:  pwsh -File scripts/prueba_poc.ps1
$ErrorActionPreference = "Stop"
$base = "http://localhost:8080"
$resultados = @()

function Llamar {
    param(
        [string]$Metodo,
        [string]$Ruta,
        [object]$Cuerpo = $null,
        [string]$Token = "",
        [hashtable]$Extra = @{}
    )
    $headers = @{}
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    foreach ($k in $Extra.Keys) { $headers[$k] = $Extra[$k] }
    try {
        if ($null -ne $Cuerpo) {
            $json = $Cuerpo | ConvertTo-Json -Depth 6
            $r = Invoke-WebRequest -UseBasicParsing -Method $Metodo -Uri "$base$Ruta" -Headers $headers `
                -ContentType "application/json" -Body $json -TimeoutSec 30
        } else {
            $r = Invoke-WebRequest -UseBasicParsing -Method $Metodo -Uri "$base$Ruta" -Headers $headers `
                -TimeoutSec 30
        }
        [pscustomobject]@{ Status = [int]$r.StatusCode; Cuerpo = $r.Content }
    } catch {
        $respuesta = $_.Exception.Response
        if ($null -ne $respuesta) {
            $lector = New-Object System.IO.StreamReader($respuesta.GetResponseStream())
            $texto = $lector.ReadToEnd()
            [pscustomobject]@{ Status = [int]$respuesta.StatusCode; Cuerpo = $texto }
        } else {
            [pscustomobject]@{ Status = 0; Cuerpo = $_.Exception.Message }
        }
    }
}

function Revisar {
    param([string]$Nombre, [bool]$Ok, [string]$Detalle = "")
    $script:resultados += [pscustomobject]@{ Nombre = $Nombre; Ok = $Ok }
    $sufijo = if ($Detalle -ne "") { " -> $Detalle" } else { "" }
    if ($Ok) { Write-Host "PASS $Nombre$sufijo" -ForegroundColor Green }
    else { Write-Host "FAIL $Nombre$sufijo" -ForegroundColor Red }
}

Write-Host "Esperando al gateway..."
$listo = $false
for ($i = 0; $i -lt 90; $i++) {
    $h = Llamar "GET" "/health"
    if ($h.Status -eq 200) { $listo = $true; break }
    Start-Sleep 2
}
if (-not $listo) { Write-Host "El gateway no respondió; revise docker compose ps" -ForegroundColor Red; exit 1 }

$r = Llamar "POST" "/api/v1/auth/login" @{ username = "agente01@sgiri.example"; password = "Clave-Demo-2026" }
Revisar "login 200" ($r.Status -eq 200) $r.Status
$token = ""
if ($r.Status -eq 200) { $token = ($r.Cuerpo | ConvertFrom-Json).accessToken }

$r = Llamar "GET" "/api/v1/auth/me" $null $token
Revisar "me 200" ($r.Status -eq 200) $r.Status

$r = Llamar "GET" "/api/v1/technicians" $null $token
$tecnicos = @()
if ($r.Status -eq 200) { $tecnicos = ($r.Cuerpo | ConvertFrom-Json).data }
Revisar "técnicos 200" ($r.Status -eq 200 -and $tecnicos.Count -gt 0) "$($r.Status) n=$($tecnicos.Count)"

$r = Llamar "GET" "/api/v1/clients" $null $token
$clientes = @()
if ($r.Status -eq 200) { $clientes = ($r.Cuerpo | ConvertFrom-Json).data }
Revisar "clientes 200" ($r.Status -eq 200 -and $clientes.Count -gt 0) "$($r.Status) n=$($clientes.Count)"

$ticketId = ""
$numero = ""
if ($tecnicos.Count -gt 0 -and $clientes.Count -gt 0) {
    $carga = @{
        title = "Sin servicio de internet en el sector sur"
        description = "El cliente reporta corte total desde las 08:10."
        clientId = $clientes[0].id
        priority = "ALTA"
        category = "FIBRA"
    }
    $clave = "poc-" + [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    $r = Llamar "POST" "/api/v1/tickets" $carga $token @{ "Idempotency-Key" = $clave }
    Revisar "crear ticket 201" ($r.Status -eq 201) $r.Status
    if ($r.Status -eq 201) {
        $ticket = $r.Cuerpo | ConvertFrom-Json
        $ticketId = $ticket.id
        $numero = $ticket.number
    }

    $r = Llamar "POST" "/api/v1/tickets" $carga $token @{ "Idempotency-Key" = $clave }
    $mismo = $false
    if ($r.Status -eq 201) { $mismo = (($r.Cuerpo | ConvertFrom-Json).id -eq $ticketId) }
    Revisar "idempotencia" ($r.Status -eq 201 -and $mismo) $r.Status

    if ($ticketId -ne "") {
        $r = Llamar "POST" "/api/v1/tickets/$ticketId/assign" @{ technicianId = $tecnicos[0].id; expectedVersion = 1; reason = "Zona sur" } $token
        Revisar "asignar 200" ($r.Status -eq 200) $r.Status

        $r = Llamar "POST" "/api/v1/tickets/$ticketId/status" @{ status = "CERRADO"; expectedVersion = 2 } $token
        Revisar "transición inválida 409" ($r.Status -eq 409) $r.Status

        $r = Llamar "POST" "/api/v1/tickets/$ticketId/status" @{ status = "EN_PROCESO"; expectedVersion = 2 } $token
        Revisar "EN_PROCESO 200" ($r.Status -eq 200) $r.Status

        $r = Llamar "GET" "/api/v1/tickets/$ticketId" $null $token
        $estado = ""
        if ($r.Status -eq 200) { $estado = ($r.Cuerpo | ConvertFrom-Json).status }
        Revisar "obtener ticket" ($r.Status -eq 200 -and $estado -eq "EN_PROCESO") $r.Status
    }

    if ($numero -ne "") {
        $r = Llamar "GET" "/api/v1/public/tickets/$numero" $null ""
        Revisar "consulta pública 200" ($r.Status -eq 200) $r.Status
    }

    $encontrada = $false
    for ($i = 0; $i -lt 15; $i++) {
        $r = Llamar "GET" "/api/v1/notifications" $null $token
        if ($r.Status -eq 200) {
            $datos = ($r.Cuerpo | ConvertFrom-Json).data
            if ($datos.Count -gt 0) { $encontrada = $true; break }
        }
        Start-Sleep 1
    }
    Revisar "notificación por RabbitMQ" $encontrada
}

$r = Llamar "GET" "/api/v1/visits" $null $token
Revisar "campo 200" ($r.Status -eq 200) $r.Status
$r = Llamar "GET" "/api/v1/inventory/items" $null $token
Revisar "inventario 200" ($r.Status -eq 200) $r.Status
$r = Llamar "GET" "/api/v1/audit/events" $null $token
Revisar "auditoría 200" ($r.Status -eq 200) $r.Status
$r = Llamar "GET" "/api/v1/analytics/tickets?from=2026-12-01&to=2026-12-05" $null $token
Revisar "analítica 200" ($r.Status -eq 200) $r.Status
$r = Llamar "GET" "/api/v1/documents/demo" $null $token
Revisar "documentos 200" ($r.Status -eq 200) $r.Status

$r = Llamar "GET" "/api/v1/tickets" $null ""
Revisar "sin token 401" ($r.Status -eq 401) $r.Status
$r = Llamar "GET" "/api/v1/tickets" $null "token-falso"
Revisar "token falso 401" ($r.Status -eq 401) $r.Status

$fallas = @($resultados | Where-Object { -not $_.Ok })
Write-Host ""
Write-Host ("{0}/{1} comprobaciones OK en contenedores" -f ($resultados.Count - $fallas.Count), $resultados.Count)
if ($fallas.Count -gt 0) {
    Write-Host ("fallaron: " + (($fallas | ForEach-Object { $_.Nombre }) -join ", ")) -ForegroundColor Red
    exit 1
}
