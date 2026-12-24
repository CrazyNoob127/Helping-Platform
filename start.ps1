#Requires -Version 5.1
<#
  搭把手（HelpingHand）项目一键启动 / 停止 / 状态程序（Windows / PowerShell）

  【为什么需要它】
  本机 8080 已被另一个项目（CustomerServiceBackendApplication）占用，5173 被别的 Vite 实例占用，
  所以本项目固定用：AI 服务 8000、后端 8081、前端 5174。本脚本把这些约定、端口避让、健康检查、
  日志收集、残留进程清理、最新 jar 检查都固化下来，双击 start.bat 即可跑起来。

  【常用用法】
    .\start.ps1                      启动 AI + 后端 + 前端，并自动打开浏览器
    .\start.ps1 -NoBrowser           启动但不打开浏览器
    .\start.ps1 -NoAI                不启动本地 AI 服务（8000），只起后端与前端
    .\start.ps1 -Mode jar            直接用已打包的 jar 启动（最快，适合演示）
    .\start.ps1 -Mode dev            用 mvn spring-boot:run 启动后端
    .\start.ps1 -Rebuild             先 mvn clean package，再用 jar 启动
    .\start.ps1 -Restart             先停止再启动（重启后加载最新后端/Vite 代码）
    .\start.ps1 -BackendPort 8090 -FrontendPort 5175 -AiPort 8000   端口再冲突时手动指定
    .\start.ps1 -Stop                停止本项目的 AI / 后端 / 前端
    .\start.ps1 -Status              查看当前运行状态
#>
[CmdletBinding()]
param(
    [int]$BackendPort  = 8081,          # 原 8080 已被占用
    [int]$FrontendPort = 5174,          # 原 5173 已被占用
    [int]$AiPort       = 8000,          # 本地 AI 服务默认 8000，被其他程序占用时尝试 8010
    [ValidateSet('auto', 'dev', 'jar')][string]$Mode = 'auto',
    [switch]$Rebuild,                   # 强制重新打包后端
    [switch]$NoAI,                      # 不启动本地 AI 服务
    [switch]$NoBrowser,
    [switch]$Stop,
    [switch]$Status,
    [switch]$Restart,
    [string]$NodeBin,                   # 例：D:\node_js
    [string]$MvnBin,                    # 例：...\apache-maven-3.10.2\bin\mvn.cmd
    [string]$PythonExe                  # 例：D:\Anaconda\envs\SDXX\python.exe
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Off

# ---------------------------------------------------------------- 路径常量
$Root        = Split-Path -Parent $MyInvocation.MyCommand.Definition
$BackendDir  = Join-Path $Root 'helpinghand'
$FrontendDir = Join-Path $Root 'helpinghand-platform'
$AiDir       = Join-Path $Root 'ai_service'
$LogDir      = Join-Path $Root 'logs'
$BackendLog  = Join-Path $LogDir 'backend.log'
$BackendErr  = Join-Path $LogDir 'backend.err.log'
$FrontendLog = Join-Path $LogDir 'frontend.log'
$FrontendErr = Join-Path $LogDir 'frontend.err.log'
$AiLog       = Join-Path $LogDir 'ai.log'
$AiErr       = Join-Path $LogDir 'ai.err.log'
$RunFile     = Join-Path $LogDir 'run.json'
$JarPath     = Join-Path $BackendDir 'target\helpinghand-1.0.0.jar'
$BackendCandidates  = @(@($BackendPort, 8090, 8091, 8082) | Select-Object -Unique)    # 8081 → 8090/8091/8082
$FrontendCandidates = @(@($FrontendPort, 5175, 5176, 5177) | Select-Object -Unique)   # 5174 → 5175/5176/5177
$AiCandidates       = @(@($AiPort, 8010) | Select-Object -Unique)                     # 8000 → 8010

# ---------------------------------------------------------------- 输出helpers
function Write-Head([string]$Text) { Write-Host ''; Write-Host "==== $Text ====" -ForegroundColor Cyan }
function Write-Ok([string]$Text)   { Write-Host "  [OK]   $Text" -ForegroundColor Green }
function Write-Warn2([string]$Text){ Write-Host "  [WARN] $Text" -ForegroundColor Yellow }
function Write-Err2([string]$Text) { Write-Host "  [ERR]  $Text" -ForegroundColor Red }
function Write-Info([string]$Text) { Write-Host "         $Text" -ForegroundColor Gray }

# ---------------------------------------------------------------- 端口工具
function Test-PortBusy {
    param([int]$Port)
    $conn = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue
    return [bool]$conn
}

function Get-PortOwner {
    param([int]$Port)
    $conn = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $conn) { return $null }
    $proc = Get-CimInstance Win32_Process -Filter "ProcessId=$($conn.OwningProcess)" -ErrorAction SilentlyContinue
    $name = '?'; $cmd = ''
    if ($proc) { $name = $proc.Name; $cmd = "$($proc.CommandLine)" }
    return [pscustomobject]@{ Port = $Port; ProcId = $conn.OwningProcess; Name = $name; Command = $cmd }
}

function Stop-Tree {
    param([int]$ProcId)
    if (-not $ProcId) { return $false }
    # 不用 taskkill（部分精简环境没有该 exe）：按 Win32_Process 父子关系先子后父地结束整棵树
    $snapshot = @()
    try { $snapshot = Get-CimInstance Win32_Process -ErrorAction SilentlyContinue } catch { $snapshot = @() }
    $targets = New-Object System.Collections.ArrayList
    $null = $targets.Add([int]$ProcId)
    $changed = $true
    while ($changed) {
        $changed = $false
        foreach ($proc in $snapshot) {
            $childId = [int]$proc.ProcessId
            $parentId = [int]$proc.ParentProcessId
            if ($parentId -and ($targets -contains $parentId) -and -not ($targets -contains $childId)) {
                $null = $targets.Add($childId)
                $changed = $true
            }
        }
    }
    $ordered = @($targets)
    [array]::Reverse($ordered)   # 叶子先结束，父进程最后，避免树结构被提前打断
    foreach ($t in $ordered) { Stop-Process -Id $t -Force -ErrorAction SilentlyContinue }
    return $true
}

# 只有命令行里带 helpinghand / ai_service / uvicorn main:app 的才算“本项目的进程”，
# 绝不误杀 8080 的客户服务、5173 的旧 Vite。
function Test-OwnProcess {
    param($Owner, [int]$Port = 0)
    if (-not $Owner) { return $false }
    $cmd = "$($Owner.Command)"
    if ($cmd -match 'helpinghand') { return $true }
    if ($cmd -match 'ai_service') { return $true }
    if ($cmd -match 'uvicorn\s+main:app' -and ($Port -eq 0 -or $Port -eq 8000 -or $Port -eq 8010 -or $Port -eq $AiPort)) { return $true }
    return $false
}

function Test-ProjectCommand {
    param([string]$Command)
    if (-not $Command) { return $false }
    return ("$Command" -match 'helpinghand|ai_service|uvicorn\s+main:app|npm(\.cmd)?.*run\s+dev|npm-cli\.js.*run.*dev|vite.*--port')
}

function Wait-PortFree {
    param([int]$Port, [int]$TimeoutMs = 4000)
    $deadline = (Get-Date).AddMilliseconds($TimeoutMs)
    while ((Get-Date) -lt $deadline) {
        if (-not (Test-PortBusy $Port)) { return $true }
        Start-Sleep -Milliseconds 250
    }
    return (-not (Test-PortBusy $Port))
}

function Clear-OwnListener {
    param([int[]]$Ports)
    foreach ($p in $Ports) {
        if (Test-PortBusy $p) {
            $owner = Get-PortOwner $p
            if (Test-OwnProcess $owner $p) {
                Write-Warn2 "端口 $p 是本项目上次遗留的进程（PID $($owner.ProcId)），先结束它"
                Stop-Tree $owner.ProcId | Out-Null
                [void](Wait-PortFree $p 3000)
            }
        }
    }
}

function Select-FreePort {
    param([int[]]$Candidates, [string]$Role)
    foreach ($p in $Candidates) {
        if (-not (Test-PortBusy $p)) { return $p }
        $owner = Get-PortOwner $p
        if ($owner) {
            Write-Warn2 "$Role 端口 $p 已被 $($owner.Name) (PID $($owner.ProcId)) 占用 → 尝试下一个"
        } else {
            Write-Warn2 "$Role 端口 $p 正被占用 → 尝试下一个"
        }
    }
    return 0
}

# ---------------------------------------------------------------- 工具链探测
function Test-HarnessPath([string]$Path) { return ("$Path" -match 'sandbox_runtime|Doubao\\User Data') }

function Resolve-Java {
    if ($env:JAVA_HOME) {
        $candidate = Join-Path $env:JAVA_HOME 'bin\java.exe'
        if (Test-Path $candidate) { return $candidate }
    }
    if ($env:ProgramFiles) {
        $javaDir = Join-Path $env:ProgramFiles 'Java'
        if (Test-Path $javaDir) {
            # 优先带 javac 的真 JDK
            $jdk = Get-ChildItem $javaDir -Directory -ErrorAction SilentlyContinue |
                   Sort-Object Name -Descending |
                   Where-Object { Test-Path (Join-Path $_.FullName 'bin\javac.exe') } |
                   Select-Object -First 1
            if ($jdk) { return (Join-Path $jdk.FullName 'bin\java.exe') }
        }
    }
    foreach ($dir in @('C:\Program Files\Java\jdk-21.0.11', 'C:\Program Files\Eclipse Adoptium')) {
        if (Test-Path $dir) {
            $hit = Get-ChildItem $dir -Directory -ErrorAction SilentlyContinue |
                   Where-Object { Test-Path (Join-Path $_.FullName 'javac.exe') -or (Test-Path (Join-Path $_.FullName 'bin\javac.exe')) } |
                   Select-Object -First 1
            if ($hit) {
                $exe = Join-Path $hit.FullName 'bin\java.exe'
                if (Test-Path $exe) { return $exe }
            }
        }
    }
    $cmd = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($cmd -and -not (Test-HarnessPath $cmd.Source)) { return $cmd.Source }
    return $null
}

function Resolve-Mvn {
    if ($MvnBin -and (Test-Path $MvnBin)) { return $MvnBin }
    $cmd = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($cmd -and -not (Test-HarnessPath $cmd.Source)) { return $cmd.Source }
    # 本机 mvnw.cmd 依赖 powershell.exe（不在 PATH），直接取 wrapper 缓存的 mvn.cmd
    $dists = Join-Path $env:USERPROFILE '.m2\wrapper\dists'
    if (Test-Path $dists) {
        $hit = Get-ChildItem $dists -Recurse -Filter 'mvn.cmd' -ErrorAction SilentlyContinue |
               Where-Object { $_.FullName -match 'apache-maven' } |
               Sort-Object FullName -Descending |
               Select-Object -First 1
        if ($hit) { return $hit.FullName }
    }
    $wrapper = Join-Path $BackendDir 'mvnw.cmd'
    if (Test-Path $wrapper) { return $wrapper }
    return $null
}

function Resolve-Npm {
    if ($NodeBin) {
        $dir = if (Test-Path $NodeBin -PathType Container) { $NodeBin } else { Split-Path $NodeBin -Parent }
        $npmInDir = Join-Path $dir 'npm.cmd'
        if (Test-Path $npmInDir) { return $npmInDir }
    }
    $cmd = Get-Command npm.cmd -ErrorAction SilentlyContinue
    if ($cmd -and -not (Test-HarnessPath $cmd.Source)) { return $cmd.Source }
    foreach ($dir in @('D:\node_js', 'C:\Program Files\nodejs')) {
        $npmInDir = Join-Path $dir 'npm.cmd'
        if (Test-Path $npmInDir) { return $npmInDir }
    }
    return $null
}

function Resolve-Python {
    if ($PythonExe -and (Test-Path $PythonExe)) { return $PythonExe }
    if ($env:AI_PYTHON -and (Test-Path $env:AI_PYTHON)) { return $env:AI_PYTHON }
    foreach ($cand in @('D:\Anaconda\envs\SDXX\python.exe', 'D:\Anaconda\envs\SDXX\Scripts\python.exe')) {
        if (Test-Path $cand) { return $cand }
    }
    return $null
}

function Get-LanIPv4 {
    $ips = @()
    try {
        $ips = @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
            Where-Object {
                $_.IPAddress -notmatch '^(127\.|169\.254\.)' -and
                $_.InterfaceAlias -notmatch 'vEthernet|WSL|Loopback|VirtualBox|VMware|Docker'
            } |
            Select-Object -ExpandProperty IPAddress -Unique)
    } catch { $ips = @() }
    return $ips
}

# ---------------------------------------------------------------- 健康检查
function Wait-Http {
    param([string]$Url, [int]$TimeoutSec = 90, [string]$Label = '')
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        try {
            $resp = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3 -ErrorAction Stop
            if ($resp.StatusCode -ge 200 -and $resp.StatusCode -lt 400) { return $true }
        } catch { Start-Sleep -Milliseconds 500 }
        Start-Sleep -Milliseconds 700
    }
    return $false
}

function Test-AiHealth {
    param([int]$Port)
    try {
        $resp = Invoke-WebRequest -Uri "http://127.0.0.1:$Port/health" -UseBasicParsing -TimeoutSec 4 -ErrorAction Stop
        if ($resp.StatusCode -ne 200) { return $null }
        $json = $resp.Content | ConvertFrom-Json
        if ($json -and $json.PSObject.Properties['service'] -and "$($json.service)" -eq 'helpinghand-ai-service') { return $json }
    } catch { }
    return $null
}

function Show-LogTail([string]$File, [int]$Lines = 25) {
    if (Test-Path $File) {
        Get-Content -Path $File -Tail $Lines -ErrorAction SilentlyContinue |
            ForEach-Object { Write-Host "         $_" -ForegroundColor DarkGray }
    }
}

# 检查 jar 是否是完整可执行 fat jar（防止 200KB 左右的瘦 jar 被拿去启动）
function Test-JarValid {
    param([string]$Path)
    if (-not (Test-Path $Path)) { return $false }
    $fi = Get-Item $Path
    if ($fi.Length -lt 1MB) { return $false }
    try {
        Add-Type -AssemblyName System.IO.Compression.FileSystem -ErrorAction SilentlyContinue
        $zip = [System.IO.Compression.ZipFile]::OpenRead($Path)
        try {
            $hit = $zip.Entries | Where-Object { $_.FullName -eq 'BOOT-INF/classes/application.yml' } | Select-Object -First 1
            return [bool]$hit
        } finally {
            $zip.Dispose()
        }
    } catch {
        return ($fi.Length -gt 5MB)
    }
}

function Get-LatestSourceTime {
    $latest = [datetime]::MinValue
    $src = Join-Path $BackendDir 'src\main'
    if (Test-Path $src) {
        foreach ($f in @(Get-ChildItem -Path $src -Recurse -File -ErrorAction SilentlyContinue)) {
            if ($f.LastWriteTime -gt $latest) { $latest = $f.LastWriteTime }
        }
    }
    $pom = Join-Path $BackendDir 'pom.xml'
    if (Test-Path $pom) {
        $t = (Get-Item $pom).LastWriteTime
        if ($t -gt $latest) { $latest = $t }
    }
    return $latest
}

# ---------------------------------------------------------------- 启动子流程
function Start-AiService {
    param([int[]]$Candidates, [string]$Python)
    foreach ($p in $Candidates) {
        if ($p -le 0) { continue }
        if (Test-PortBusy $p) {
            $owner = Get-PortOwner $p
            $health = Test-AiHealth $p
            if ($health) {
                if ($owner) {
                    Write-Ok "AI 服务已在端口 $p 运行（PID $($owner.ProcId)），直接复用"
                } else {
                    Write-Ok "AI 服务已在端口 $p 运行，直接复用"
                }
                $pidOut = 0
                if ($owner) { $pidOut = [int]$owner.ProcId }
                return [pscustomobject]@{ Port = $p; Pid = $pidOut; Reused = $true; Health = $health }
            }
            if (Test-OwnProcess $owner $p) {
                Write-Warn2 "端口 $p 是本项目残留的 AI 进程（PID $($owner.ProcId)），先结束它"
                Stop-Tree $owner.ProcId | Out-Null
                [void](Wait-PortFree $p 3000)
            } else {
                if ($owner) {
                    Write-Warn2 "AI 端口 $p 已被 $($owner.Name) (PID $($owner.ProcId)) 占用 → 尝试下一个"
                } else {
                    Write-Warn2 "AI 端口 $p 正被占用 → 尝试下一个"
                }
                continue
            }
        }

        foreach ($f in @($AiLog, $AiErr)) {
            if (Test-Path $f) { Remove-Item $f -Force -ErrorAction SilentlyContinue }
        }
        Write-Info "启动 AI 服务：$Python -m uvicorn main:app --host 127.0.0.1 --port $p"
        $env:AI_HOST = '127.0.0.1'
        $env:AI_PORT = "$p"
        $ap = Start-Process -FilePath $Python `
              -ArgumentList @('-m', 'uvicorn', 'main:app', '--host', '127.0.0.1', '--port', "$p", '--workers', '1') `
              -WorkingDirectory $AiDir -RedirectStandardOutput $AiLog -RedirectStandardError $AiErr `
              -PassThru -WindowStyle Hidden
        Write-Info "PID $($ap.Id)，日志 logs\ai.log"
        Write-Info '等待 AI 服务就绪 ...'
        $ok = Wait-Http -Url "http://127.0.0.1:$p/health" -TimeoutSec 180
        $health = if ($ok) { Test-AiHealth $p } else { $null }
        if (-not $health) {
            Write-Err2 'AI 服务启动超时/失败，日志末尾如下：'
            Show-LogTail $AiLog 25
            Show-LogTail $AiErr 25
            Stop-Tree $ap.Id | Out-Null
            continue
        }
        if ($health.PSObject.Properties['status'] -and "$($health.status)" -ne 'UP') {
            Write-Warn2 "AI 服务已启动，但健康状态为 $($health.status)（部分依赖不可用，可运行 ai_service\scripts\check_env.bat 排查）"
        } else {
            Write-Ok "AI 就绪：http://127.0.0.1:$p/health"
        }
        return [pscustomobject]@{ Port = $p; Pid = $ap.Id; Reused = $false; Health = $health }
    }
    throw "AI 服务未能在端口 $($Candidates -join '/') 启动；如暂不需要 AI，可加 -NoAI"
}

# ---------------------------------------------------------------- 状态 / 停止
function Get-RunInfo {
    if (Test-Path $RunFile) {
        try { return Get-Content $RunFile -Raw | ConvertFrom-Json } catch { return $null }
    }
    return $null
}

function Show-Status {
    Write-Head '搭把手运行状态'
    $info = Get-RunInfo
    $bPort = if ($info -and $info.PSObject.Properties['backendPort']) { [int]$info.backendPort } else { $BackendPort }
    $fPort = if ($info -and $info.PSObject.Properties['frontendPort']) { [int]$info.frontendPort } else { $FrontendPort }
    $aPort = 0
    $aiRecorded = $false
    if ($info -and $info.PSObject.Properties['aiPort']) {
        $aPort = [int]$info.aiPort
        $aiRecorded = $true
    } elseif (Test-PortBusy $AiPort) {
        $aPort = $AiPort
    }

    foreach ($kv in @(@{ Port = $bPort; Label = '后端'; Url = "http://127.0.0.1:$bPort/api/overview" },
                      @{ Port = $fPort; Label = '前端'; Url = "http://localhost:$fPort/" })) {
        if (Test-PortBusy $kv.Port) {
            $owner = Get-PortOwner $kv.Port
            $flag = if (Test-OwnProcess $owner $kv.Port) { '本项目' } else { '非本项目' }
            Write-Ok "$($kv.Label) 端口 $($kv.Port) 正在监听（PID $($owner.ProcId)，$flag）→ $($kv.Url)"
        } else {
            Write-Warn2 "$($kv.Label) 端口 $($kv.Port) 未监听"
        }
    }

    if ($aPort -gt 0) {
        if (Test-PortBusy $aPort) {
            $owner = Get-PortOwner $aPort
            $flag = if (Test-OwnProcess $owner $aPort) { '本项目' } else { '非本项目' }
            $health = Test-AiHealth $aPort
            $state = if ($health) { "健康状态 $($health.status)" } else { '健康检查未通过' }
            if ($health) {
                Write-Ok "AI   端口 $aPort 正在监听（PID $($owner.ProcId)，$flag，$state）→ http://127.0.0.1:$aPort/health"
            } else {
                Write-Warn2 "AI   端口 $aPort 正在监听（PID $($owner.ProcId)，$flag，$state）→ http://127.0.0.1:$aPort/health"
            }
        } else {
            Write-Warn2 "AI   端口 $aPort 未监听"
        }
    } elseif ($info -and $aiRecorded) {
        Write-Warn2 'AI 服务未在本次启动中启用（-NoAI）'
    } else {
        Write-Warn2 "AI   端口 $AiPort 未监听"
    }

    if ($info) {
        $reused = ''
        if ($info.PSObject.Properties['aiReused'] -and $info.aiReused) { $reused = '（AI 服务为复用已有进程）' }
        Write-Info "启动于 $($info.startedAt)，后端模式 $($info.mode)$reused"
    }
    if (Test-Path $JarPath) {
        $j = Get-Item $JarPath
        Write-Info "后端 jar：$([math]::Round($j.Length / 1MB, 1)) MB，更新于 $($j.LastWriteTime.ToString('yyyy-MM-dd HH:mm:ss'))"
    }
    Write-Info '日志：logs\backend.log / logs\frontend.log / logs\ai.log'
    Write-Info "入口：http://localhost:$fPort/ （首次访问自动跳转 /login）；视障发布：http://localhost:$fPort/accessible/publish"
    if (Test-PortBusy $fPort) {
        foreach ($ip in @(Get-LanIPv4)) {
            Write-Info "手机访问：http://${ip}:$fPort/ （手机与电脑连接同一 Wi-Fi）"
        }
    }
}

function Stop-All {
    Write-Head '停止搭把手服务（AI / 后端 / 前端）'
    $info = Get-RunInfo
    $ports = New-Object System.Collections.Generic.List[int]
    foreach ($p in @($BackendPort, 8090, 8091, 8082, $FrontendPort, 5175, 5176, 5177, $AiPort, 8010, 8000)) {
        if ($p -gt 0 -and -not $ports.Contains($p)) { $ports.Add($p) }
    }
    $pids = New-Object System.Collections.Generic.List[int]
    if ($info) {
        foreach ($name in @('backendPid', 'frontendPid', 'aiPid')) {
            if ($info.PSObject.Properties[$name] -and $info.$name) {
                $v = [int]$info.$name
                if ($v -gt 0 -and -not $pids.Contains($v)) { $pids.Add($v) }
            }
        }
        foreach ($name in @('backendPort', 'frontendPort', 'aiPort')) {
            if ($info.PSObject.Properties[$name] -and $info.$name) {
                $p = [int]$info.$name
                if ($p -gt 0 -and -not $ports.Contains($p)) { $ports.Add($p) }
            }
        }
    }

    $stopped = 0

    # 1) 按记录的 PID 结束整棵进程树（jar / mvn / npm → node / uvicorn 都能带走）
    foreach ($p in $pids) {
        $proc = Get-CimInstance Win32_Process -Filter "ProcessId=$p" -ErrorAction SilentlyContinue
        if ($proc) {
            if (Test-ProjectCommand "$($proc.CommandLine)") {
                Write-Info "结束进程树 PID $p（$($proc.Name)）"
                Stop-Tree $p | Out-Null
                $stopped++
            } else {
                Write-Warn2 "记录的 PID $p 已被其他程序复用，跳过（$($proc.Name)）"
            }
        }
    }

    # 2) 兜底：端口上仍挂着本项目进程就清理（只动 helpinghand / ai_service 相关）
    foreach ($port in $ports) {
        if (Test-PortBusy $port) {
            $owner = Get-PortOwner $port
            if (Test-OwnProcess $owner $port) {
                Write-Info "清理端口 $port 上的残留 PID $($owner.ProcId)（$($owner.Name)）"
                Stop-Tree $owner.ProcId | Out-Null
                $stopped++
                [void](Wait-PortFree $port 3000)
            }
        }
    }

    Start-Sleep -Milliseconds 400
    $ownLeft = @()
    $otherLeft = @()
    foreach ($port in $ports) {
        if (Test-PortBusy $port) {
            $owner = Get-PortOwner $port
            if (Test-OwnProcess $owner $port) {
                Stop-Tree $owner.ProcId | Out-Null
                Start-Sleep -Milliseconds 500
            }
            if (Test-PortBusy $port) {
                $owner2 = Get-PortOwner $port
                if (Test-OwnProcess $owner2 $port) { $ownLeft += $port }
                else { $otherLeft += [pscustomobject]@{ Port = $port; Owner = $owner2 } }
            }
        }
    }

    if (Test-Path $RunFile) { Remove-Item $RunFile -Force -ErrorAction SilentlyContinue }

    foreach ($item in $otherLeft) {
        $o = $item.Owner
        if ($o) {
            Write-Warn2 "端口 $($item.Port) 仍被其他程序占用（$($o.Name)，PID $($o.ProcId)），未结束"
        } else {
            Write-Warn2 "端口 $($item.Port) 仍被占用，未结束"
        }
    }
    if ($ownLeft.Count -gt 0) {
        throw "以下本项目端口未能释放：$($ownLeft -join '/')，请手动检查后重试"
    }
    if ($stopped -eq 0) {
        Write-Ok '没有需要停止的本项目服务（AI / 后端 / 前端端口均未运行本项目进程）'
    } else {
        Write-Ok '已停止（AI / 后端 / 前端端口均已释放）'
    }
}

# ---------------------------------------------------------------- 启动主流程
function Start-All {
    Write-Head '项目路径'
    Write-Info "后端 $BackendDir"
    Write-Info "前端 $FrontendDir"
    if (-not $NoAI) { Write-Info "AI   $AiDir" }
    if (-not (Test-Path $BackendDir))  { throw "找不到后端目录：$BackendDir" }
    if (-not (Test-Path $FrontendDir)) { throw "找不到前端目录：$FrontendDir" }
    if (-not $NoAI -and -not (Test-Path $AiDir)) { throw "找不到 AI 服务目录：$AiDir（如暂不需要 AI，可加 -NoAI）" }
    New-Item -ItemType Directory -Force -Path $LogDir | Out-Null

    Write-Head '工具链检查'
    $java = Resolve-Java
    if (-not $java) { throw '未找到 JDK，请安装 JDK 17+ 或设置 JAVA_HOME' }
    Write-Ok "java  $java"

    $npm = Resolve-Npm
    if (-not $npm) { throw '未找到 npm，请安装 Node.js（或用 -NodeBin 指定如 D:\node_js）' }
    Write-Ok "npm   $npm"

    $mvn = Resolve-Mvn
    if ($mvn) { Write-Ok "mvn   $mvn" } else { Write-Warn2 '未找到 Maven：将只用已打包的 jar 启动' }

    $python = $null
    if ($NoAI) {
        Write-Info '已指定 -NoAI：跳过本地 AI 服务（8000）'
    } else {
        $python = Resolve-Python
        if (-not $python) {
            throw '未找到 AI 服务 Python（默认 D:\Anaconda\envs\SDXX\python.exe）；可用 -PythonExe 指定，或加 -NoAI 跳过 AI'
        }
        Write-Ok "python $python"
    }

    $jarValid  = Test-JarValid $JarPath
    $jarExists = Test-Path $JarPath
    $jarTime   = if ($jarExists) { (Get-Item $JarPath).LastWriteTime } else { [datetime]::MinValue }
    $srcTime   = Get-LatestSourceTime
    $jarStale  = $jarValid -and ($srcTime -gt $jarTime.AddSeconds(2))
    $needBuild = $false

    $effectiveMode = $Mode
    if ($effectiveMode -eq 'auto') {
        # 默认走 jar：离线可用、启动最快；源码比 jar 新 / jar 不完整时自动重新打包
        if ($Rebuild -and $mvn) {
            $effectiveMode = 'jar'
            $needBuild = $true
        } elseif ($jarValid -and -not $jarStale) {
            $effectiveMode = 'jar'
        } elseif ($mvn) {
            $effectiveMode = 'jar'
            $needBuild = $true
            if ($jarExists -and -not $jarValid) { Write-Warn2 '现有 jar 体积/内容异常（可能是瘦 jar），启动前自动重新打包' }
            elseif ($jarStale) { Write-Warn2 '后端源码比 jar 新，启动前自动重新打包（mvn clean package -DskipTests）' }
        } elseif ($jarValid) {
            $effectiveMode = 'jar'
            Write-Warn2 '未找到 Maven 且 jar 可能过期，继续使用现有 jar（如接口缺失请先打包）'
        } else {
            throw '既没有可用的 target\helpinghand-1.0.0.jar，也没有 Maven：请先打包后端'
        }
    } elseif ($effectiveMode -eq 'dev') {
        if (-not $mvn) { throw 'dev 模式需要 Maven，请安装 Maven 或用 -Mode jar' }
        if ($Rebuild) { Write-Warn2 'dev 模式直接从源码运行，忽略 -Rebuild' }
    } elseif ($effectiveMode -eq 'jar') {
        if ($Rebuild) {
            if (-not $mvn) { throw '需要重新打包但未找到 Maven' }
            $needBuild = $true
        } elseif (-not (Test-Path $JarPath)) {
            if (-not $mvn) { throw "找不到 $JarPath，且未找到 Maven，无法启动后端" }
            $needBuild = $true
        } elseif (-not $jarValid) {
            if (-not $mvn) { throw '现有 jar 不是完整可执行包，且未找到 Maven，无法重新打包' }
            $needBuild = $true
            Write-Warn2 '现有 jar 体积/内容异常（可能是瘦 jar），启动前自动重新打包'
        } elseif ($jarStale) {
            Write-Warn2 '提示：后端源码比 jar 新，当前按 -Mode jar 直接使用现有 jar；需要最新代码请加 -Rebuild'
        }
    }
    Write-Info "后端启动方式：$(if ($effectiveMode -eq 'dev') { 'dev（mvn spring-boot:run，改后端代码即时生效）' } else { 'jar（直接运行已打包产物，秒级启动）' })"

    if (-not (Test-Path (Join-Path $FrontendDir 'node_modules'))) {
        Write-Warn2 '前端未安装依赖，执行 npm install（首次较慢）...'
        Push-Location $FrontendDir
        & $npm install --no-audit --no-fund
        $code = $LASTEXITCODE
        Pop-Location
        if ($code -ne 0) { throw 'npm install 失败' }
        Write-Ok '依赖安装完成'
    }

    if (-not (Test-PortBusy 3306)) { Write-Warn2 'MySQL 未在 3306 监听，后端连接数据库可能失败（请先启动 MySQL）' }

    Write-Head '端口检查'
    Clear-OwnListener @($BackendCandidates + $FrontendCandidates)
    $bPort = Select-FreePort $BackendCandidates '后端'
    if (-not $bPort) { throw "后端候选端口 $($BackendCandidates -join '/') 全被占用，请用 -BackendPort 指定空闲端口" }
    $fPort = Select-FreePort $FrontendCandidates '前端'
    if (-not $fPort) { throw "前端候选端口 $($FrontendCandidates -join '/') 全被占用，请用 -FrontendPort 指定空闲端口" }
    if ($bPort -ne $BackendPort)   { Write-Warn2 "后端端口 $BackendPort → 改用 $bPort（前端代理会自动指向它）" }
    if ($fPort -ne $FrontendPort)  { Write-Warn2 "前端端口 $FrontendPort → 改用 $fPort" }

    # 需要时先重新打包后端（必须在上一步清理旧后端之后，避免 jar 被旧 java 进程占用）
    if ($effectiveMode -eq 'jar' -and $needBuild) {
        if (-not $mvn) { throw '需要打包但未找到 Maven' }
        Write-Head '打包后端（mvn clean package -DskipTests）'
        Push-Location $BackendDir
        & $mvn -B -q clean package -DskipTests
        $code = $LASTEXITCODE
        Pop-Location
        if ($code -ne 0 -or -not (Test-JarValid $JarPath)) { throw '后端打包失败或产物不是完整可执行 jar，请检查上方 Maven 输出' }
        $jarInfo = Get-Item $JarPath
        Write-Ok "打包完成：$([math]::Round($jarInfo.Length / 1MB, 1)) MB，$($jarInfo.LastWriteTime.ToString('yyyy-MM-dd HH:mm:ss'))"
    }

    # 先拉起 AI 服务（8000），再让后端的 AI_BASE_URL 指向实际端口
    $aiResult = $null
    Write-Head '启动本地 AI 服务'
    if ($NoAI) {
        Write-Info '已跳过（-NoAI）：后端仍使用默认 AI 地址 http://127.0.0.1:8000'
    } else {
        $aiResult = Start-AiService -Candidates $AiCandidates -Python $python
        if ($aiResult.Port -ne $AiPort) {
            Write-Warn2 "AI 端口 $AiPort → 改用 $($aiResult.Port)（后端 AI_BASE_URL 会自动指向它）"
        }
    }

    Write-Head "启动后端（端口 $bPort）"
    foreach ($f in @($BackendLog, $BackendErr, $FrontendLog, $FrontendErr)) {
        if (Test-Path $f) { Remove-Item $f -Force -ErrorAction SilentlyContinue }
    }
    $env:SERVER_PORT = "$bPort"   # application.yml: server.port=${SERVER_PORT:8081}
    if ($aiResult) {
        $env:AI_BASE_URL = "http://127.0.0.1:$($aiResult.Port)"   # application.yml: app.ai.*.base-url=${AI_BASE_URL:http://127.0.0.1:8000}
    }
    if ($effectiveMode -eq 'dev') {
        $bp = Start-Process -FilePath $mvn -ArgumentList @('-B', '-q', 'spring-boot:run') `
             -WorkingDirectory $BackendDir -RedirectStandardOutput $BackendLog -RedirectStandardError $BackendErr `
             -PassThru -WindowStyle Hidden
    } else {
        $bp = Start-Process -FilePath $java -ArgumentList @('-jar', $JarPath, "--server.port=$bPort") `
             -WorkingDirectory $BackendDir -RedirectStandardOutput $BackendLog -RedirectStandardError $BackendErr `
             -PassThru -WindowStyle Hidden
    }
    Write-Info "PID $($bp.Id)，日志 logs\backend.log"

    Write-Info '等待后端就绪 ...'
    if (-not (Wait-Http -Url "http://127.0.0.1:$bPort/api/overview" -TimeoutSec 150)) {
        Write-Err2 '后端启动超时/失败，日志末尾如下：'
        Show-LogTail $BackendLog 25
        Show-LogTail $BackendErr 25
        Stop-Tree $bp.Id | Out-Null
        if ($aiResult -and -not $aiResult.Reused) { Stop-Tree $aiResult.Pid | Out-Null }
        throw '后端未能启动，已回滚'
    }
    Write-Ok "后端就绪：http://127.0.0.1:$bPort/api/overview"

    # 新接口探活：确认运行的是包含严格登录守卫 / 视障发布接口的最新后端
    try {
        $probe = Invoke-WebRequest -Uri "http://127.0.0.1:$bPort/api/auth/session" -UseBasicParsing -TimeoutSec 5 -ErrorAction Stop
        if ($probe.StatusCode -eq 200) {
            Write-Ok '新接口自检通过：GET /api/auth/session'
        } else {
            Write-Warn2 "新接口自检返回 HTTP $($probe.StatusCode)（GET /api/auth/session），可能仍在运行旧版 jar"
        }
    } catch {
        Write-Warn2 '新接口自检未通过（GET /api/auth/session），可能仍在运行旧版 jar，可加 -Rebuild 重新打包'
    }

    Write-Head "启动前端（端口 $fPort，代理 → http://localhost:$bPort）"
    $env:VITE_DEV_PORT    = "$fPort"
    $env:VITE_PROXY_TARGET = "http://localhost:$bPort"
    $fp = Start-Process -FilePath $npm -ArgumentList @('run', 'dev', '--', '--port', "$fPort", '--strictPort') `
         -WorkingDirectory $FrontendDir -RedirectStandardOutput $FrontendLog -RedirectStandardError $FrontendErr `
         -PassThru -WindowStyle Hidden
    Write-Info "PID $($fp.Id)，日志 logs\frontend.log"

    Write-Info '等待前端就绪 ...'
    if (-not (Wait-Http -Url "http://127.0.0.1:$fPort/" -TimeoutSec 90)) {
        Write-Err2 '前端启动超时/失败，日志末尾如下：'
        Show-LogTail $FrontendLog 25
        Show-LogTail $FrontendErr 25
        Stop-Tree $fp.Id | Out-Null
        Stop-Tree $bp.Id | Out-Null
        if ($aiResult -and -not $aiResult.Reused) { Stop-Tree $aiResult.Pid | Out-Null }
        throw '前端未能启动，已回滚'
    }
    Write-Ok "前端就绪：http://localhost:$fPort/"

    # 记录本次启动信息，供 -Stop / -Status 精确使用
    $aPortOut = 0; $aPidOut = 0; $aReused = $false
    if ($aiResult) {
        $aPortOut = [int]$aiResult.Port
        $aPidOut = [int]$aiResult.Pid
        $aReused = [bool]$aiResult.Reused
    }
    [pscustomobject]@{
        backendPort  = $bPort
        frontendPort = $fPort
        aiPort       = $aPortOut
        mode         = $effectiveMode
        backendPid   = $bp.Id
        frontendPid  = $fp.Id
        aiPid        = $aPidOut
        aiReused     = $aReused
        startedAt    = (Get-Date).ToString('yyyy-MM-dd HH:mm:ss')
    } | ConvertTo-Json | Set-Content -Path $RunFile -Encoding utf8

    # 代理链路自检（前端 → 后端），失败只提示不阻断
    try {
        $probe = Invoke-WebRequest -Uri "http://127.0.0.1:$fPort/api/overview" -UseBasicParsing -TimeoutSec 5 -ErrorAction Stop
        if ($probe.StatusCode -eq 200) { Write-Ok '代理自检通过：前端 /api → 后端 /api 正常' }
    } catch {
        Write-Warn2 "代理自检未通过（$($_.Exception.Message)），如页面接口 404/502 请查看 logs\frontend.err.log"
    }

    Write-Host ''
    Write-Host '------------------------------------------------------------' -ForegroundColor Cyan
    Write-Host '  搭把手 HelpingHand 已启动' -ForegroundColor Green
    Write-Host '------------------------------------------------------------' -ForegroundColor Cyan
    Write-Host "  前端页面   http://localhost:$fPort/  （未登录自动进入 /login）" -ForegroundColor White
    foreach ($ip in @(Get-LanIPv4)) {
        Write-Host "  手机访问   http://${ip}:$fPort/  （手机与电脑连接同一 Wi-Fi）" -ForegroundColor White
    }
    Write-Host "  视障发布   http://localhost:$fPort/accessible/publish" -ForegroundColor White
    Write-Host "  后端接口   http://localhost:$bPort/api" -ForegroundColor White
    if ($aiResult) {
        Write-Host "  AI 服务    http://127.0.0.1:$($aiResult.Port)/health" -ForegroundColor White
    } else {
        Write-Host '  AI 服务    未启动（-NoAI）' -ForegroundColor DarkGray
    }
    Write-Host "  接口文档   http://localhost:$bPort/swagger-ui.html" -ForegroundColor White
    Write-Host '  日志       logs\backend.log / logs\frontend.log / logs\ai.log' -ForegroundColor DarkGray
    Write-Host '------------------------------------------------------------' -ForegroundColor Cyan
    Write-Host '  停止服务   .\start.ps1 -Stop    （或双击 stop.bat）' -ForegroundColor DarkGray
    Write-Host '  重启服务   .\start.ps1 -Restart （或 start.bat -Restart）' -ForegroundColor DarkGray
    Write-Host '  查看状态   .\start.ps1 -Status' -ForegroundColor DarkGray
    Write-Host '------------------------------------------------------------' -ForegroundColor Cyan

    if (-not $NoBrowser) {
        Write-Info '正在打开浏览器 ...'
        Start-Process "http://localhost:$fPort/"
    }
}

# ---------------------------------------------------------------- 入口
try {
    if ($Stop)    { Stop-All; exit 0 }
    if ($Status)  { Show-Status; exit 0 }
    if ($Restart) {
        Stop-All
        Start-All
        exit 0
    }
    Start-All
    exit 0
} catch {
    Write-Err2 $_.Exception.Message
    exit 1
}