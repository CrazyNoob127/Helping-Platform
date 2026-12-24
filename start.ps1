#Requires -Version 5.1
<#
  搭把手（HelpingHand）项目一键启动程序（Windows / PowerShell）

  【为什么需要它】
  本机 8080 已被另一个项目（CustomerServiceBackendApplication）占用，5173 被别的 Vite 实例占用，
  所以本项目固定用：后端 8081、前端 5174。本脚本把这些约定、端口避让、健康检查、日志收集、
  残留进程清理都固化下来，双击 start.bat 即可跑起来。

  【常用用法】
    .\start.ps1                      启动前后端，并自动打开浏览器
    .\start.ps1 -NoBrowser           启动但不打开浏览器
    .\start.ps1 -Mode jar            直接用已打包的 jar 启动（最快，适合演示）
    .\start.ps1 -Rebuild             先 mvn clean package，再用 jar 启动
    .\start.ps1 -BackendPort 8090 -FrontendPort 5175   端口再冲突时手动指定
    .\start.ps1 -Stop                停止本项目的前后端
    .\start.ps1 -Status              查看当前运行状态
#>
[CmdletBinding()]
param(
    [int]$BackendPort  = 8081,          # 原 8080 已被占用
    [int]$FrontendPort = 5174,          # 原 5173 已被占用
    [ValidateSet('auto', 'dev', 'jar')][string]$Mode = 'auto',
    [switch]$Rebuild,                   # 强制重新打包后端
    [switch]$NoBrowser,
    [switch]$Stop,
    [switch]$Status,
    [string]$NodeBin,                   # 例：D:\node_js
    [string]$MvnBin                     # 例：...\apache-maven-3.10.2\bin\mvn.cmd
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Off

# ---------------------------------------------------------------- 路径常量
$Root        = Split-Path -Parent $MyInvocation.MyCommand.Definition
$BackendDir  = Join-Path $Root 'helpinghand'
$FrontendDir = Join-Path $Root 'helpinghand-platform'
$LogDir      = Join-Path $Root 'logs'
$BackendLog  = Join-Path $LogDir 'backend.log'
$BackendErr  = Join-Path $LogDir 'backend.err.log'
$FrontendLog = Join-Path $LogDir 'frontend.log'
$FrontendErr = Join-Path $LogDir 'frontend.err.log'
$RunFile     = Join-Path $LogDir 'run.json'
$JarPath     = Join-Path $BackendDir 'target\helpinghand-1.0.0.jar'
$BackendCandidates  = @($BackendPort, 8090, 8091, 8082)   # 8081 → 8090/8091/8082
$FrontendCandidates = @($FrontendPort, 5175, 5176, 5177)  # 5174 → 5175/5176/5177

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

# 只有命令行里带 helpinghand 的才算“本项目的进程”，绝不误杀 8080 的客户服务、5173 的旧 Vite
function Test-OwnProcess {
    param($Owner)
    if (-not $Owner) { return $false }
    return ("$($Owner.Command)" -match 'helpinghand')
}

function Clear-OwnListener {
    param([int[]]$Ports)
    foreach ($p in $Ports) {
        if (Test-PortBusy $p) {
            $owner = Get-PortOwner $p
            if (Test-OwnProcess $owner) {
                Write-Warn2 "端口 $p 是本项目上次遗留的进程（PID $($owner.ProcId)），先结束它"
                Stop-Tree $owner.ProcId | Out-Null
                Start-Sleep -Milliseconds 800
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

function Show-LogTail([string]$File, [int]$Lines = 25) {
    if (Test-Path $File) {
        Get-Content -Path $File -Tail $Lines -ErrorAction SilentlyContinue |
            ForEach-Object { Write-Host "         $_" -ForegroundColor DarkGray }
    }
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
    $bPort = if ($info) { [int]$info.backendPort } else { $BackendPort }
    $fPort = if ($info) { [int]$info.frontendPort } else { $FrontendPort }

    foreach ($kv in @(@{ Port = $bPort; Label = '后端'; Url = "http://localhost:$bPort/api/overview" },
                      @{ Port = $fPort; Label = '前端'; Url = "http://localhost:$fPort/" })) {
        if (Test-PortBusy $kv.Port) {
            $owner = Get-PortOwner $kv.Port
            $flag = if (Test-OwnProcess $owner) { '本项目' } else { '非本项目' }
            Write-Ok "$($kv.Label) 端口 $($kv.Port) 正在监听（PID $($owner.ProcId)，$flag）→ $($kv.Url)"
        } else {
            Write-Warn2 "$($kv.Label) 端口 $($kv.Port) 未监听"
        }
    }
    if ($info) { Write-Info "启动于 $($info.startedAt)，模式 $($info.mode)" }
    Write-Info "日志：logs\backend.log / logs\frontend.log"
}

function Stop-All {
    Write-Head '停止搭把手服务'
    $info = Get-RunInfo
    $ports = @($BackendPort, 8090, 8091, 8082, $FrontendPort, 5175, 5176, 5177)
    if ($info) {
        $ports = @([int]$info.backendPort, [int]$info.frontendPort) + $ports
    }

    # 1) 按记录的 PID 结束整棵进程树（jar / mvn / npm → node 都能带走）
    foreach ($p in @([int]($info.backendPid), [int]($info.frontendPid))) {
        if ($p -and (Get-Process -Id $p -ErrorAction SilentlyContinue)) {
            Write-Info "结束进程树 PID $p"
            Stop-Tree $p | Out-Null
        }
    }

    # 2) 兜底：端口上仍挂着本项目进程就清理（只动 helpinghand 相关）
    foreach ($port in $ports) {
        if (Test-PortBusy $port) {
            $owner = Get-PortOwner $port
            if (Test-OwnProcess $owner) {
                Write-Info "清理端口 $port 上的残留 PID $($owner.ProcId)"
                Stop-Tree $owner.ProcId | Out-Null
            }
        }
    }

    if (Test-Path $RunFile) { Remove-Item $RunFile -Force -ErrorAction SilentlyContinue }
    Start-Sleep -Milliseconds 300
    Write-Ok '已停止（前端/后端端口均已释放）'
}

# ---------------------------------------------------------------- 启动主流程
function Start-All {
    Write-Head '项目路径'
    Write-Info "后端 $BackendDir"
    Write-Info "前端 $FrontendDir"
    if (-not (Test-Path $BackendDir))  { throw "找不到后端目录：$BackendDir" }
    if (-not (Test-Path $FrontendDir)) { throw "找不到前端目录：$FrontendDir" }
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

    $effectiveMode = $Mode
    if ($effectiveMode -eq 'auto') {
        # 默认走 jar：离线可用、启动最快（~5 秒）；只有显式 -Mode dev 才用 mvn spring-boot:run
        if (Test-Path $JarPath) { $effectiveMode = 'jar' }
        elseif ($mvn)          { $effectiveMode = 'jar' }   # 没 jar 就打包后再用 jar 跑
        else                   { throw '既没有 target\helpinghand-1.0.0.jar，也没有 Maven：请先打包后端' }
    }
    if ($effectiveMode -eq 'dev' -and -not $mvn) { throw 'dev 模式需要 Maven，请安装 Maven 或用 -Mode jar' }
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

    # 需要 jar 时先打包
    if ($effectiveMode -eq 'jar' -and ($Rebuild -or -not (Test-Path $JarPath))) {
        if (-not $mvn) { throw '需要打包但未找到 Maven' }
        Write-Head '打包后端（mvn clean package -DskipTests）'
        Push-Location $BackendDir
        & $mvn -B -q clean package -DskipTests
        $code = $LASTEXITCODE
        Pop-Location
        if ($code -ne 0 -or -not (Test-Path $JarPath)) { throw '后端打包失败，请检查上方 Maven 输出' }
        Write-Ok '打包完成'
    }

    Write-Head "启动后端（端口 $bPort）"
    foreach ($f in @($BackendLog, $BackendErr, $FrontendLog, $FrontendErr)) {
        if (Test-Path $f) { Remove-Item $f -Force -ErrorAction SilentlyContinue }
    }
    $env:SERVER_PORT = "$bPort"   # application.yml: server.port=${SERVER_PORT:8081}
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
        throw '后端未能启动，已回滚'
    }
    Write-Ok "后端就绪：http://127.0.0.1:$bPort/api/overview"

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
        throw '前端未能启动，已回滚'
    }
    Write-Ok "前端就绪：http://localhost:$fPort/"

    # 记录本次启动信息，供 -Stop / -Status 精确使用
    [pscustomobject]@{
        backendPort  = $bPort
        frontendPort = $fPort
        mode         = $effectiveMode
        backendPid   = $bp.Id
        frontendPid  = $fp.Id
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
    Write-Host "  前端页面   http://localhost:$fPort/" -ForegroundColor White
    Write-Host "  后端接口   http://localhost:$bPort/api" -ForegroundColor White
    Write-Host "  健康检查   http://localhost:$bPort/api/overview" -ForegroundColor White
    Write-Host "  接口文档   http://localhost:$bPort/swagger-ui.html" -ForegroundColor White
    Write-Host "  后端日志   logs\backend.log    前端日志 logs\frontend.log" -ForegroundColor DarkGray
    Write-Host '------------------------------------------------------------' -ForegroundColor Cyan
    Write-Host "  停止服务   .\start.ps1 -Stop    （或双击 stop.bat）" -ForegroundColor DarkGray
    Write-Host "  查看状态   .\start.ps1 -Status" -ForegroundColor DarkGray
    Write-Host '------------------------------------------------------------' -ForegroundColor Cyan

    if (-not $NoBrowser) {
        Write-Info '正在打开浏览器 ...'
        Start-Process "http://localhost:$fPort/"
    }
}

# ---------------------------------------------------------------- 入口
try {
    if ($Stop)   { Stop-All; exit 0 }
    if ($Status) { Show-Status; exit 0 }
    Start-All
    exit 0
} catch {
    Write-Err2 $_.Exception.Message
    exit 1
}
