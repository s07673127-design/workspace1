# Works in Windows PowerShell 5.1. Changes the page file size and puts the two current mods in the pack.
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$base = 'https://github.com/s07673127-design/workspace1/raw/claude/awesome-cori-jsjqee/dist/'
$mods = @(
    @{ Id = 'civilizations'; File = 'civilizations-1.20.1-1.2.0.jar'; Sha = '66f1e412f0e8ffe8ee3ac6958f9e5be0f9558954b019f893547c22d6932fb639' },
    @{ Id = 'enderguardian'; File = 'enderguardian-1.20.1-1.3.1.jar'; Sha = '411644e5e3cc77ff9c9c1f1f388a302cbf911063aac25f0a73cdad415dfcf9e5' }
)
$wantMin = 20480
$wantMax = 24576

function Say($text, $color) { if (-not $color) { $color = 'White' }; Write-Host $text -ForegroundColor $color }

# Returns the new PagingFiles list, or nothing when a page file this big is already set.
# On another drive than the system one, the system drive keeps a small page file: Windows needs one there.
function Get-NewPaging($old, $drive, $system, $min, $max) {
    $keep = @()
    foreach ($line in @($old)) {
        if (-not $line) { continue }
        if ($line[0] -eq '?') { continue }
        if ($line -match '\s(\d+)\s+(\d+)\s*$' -and [int]$Matches[1] -ge $min -and [int]$Matches[2] -ge $max) { return }
        $letter = $line.Substring(0, 2)
        if ($letter -ieq $drive -or $letter -ieq $system) { continue }
        $keep += $line
    }
    $new = @()
    if ($drive -ine $system) { $new += "$system\pagefile.sys 2048 4096" }
    $new += "$drive\pagefile.sys $min $max"
    return $new + $keep
}

# A page file does not work on a USB drive.
function Test-Internal($drive) {
    try { return (@('USB', 'SD', 'MMC', '1394') -notcontains [string](Get-Partition -DriveLetter $drive[0] | Get-Disk).BusType) } catch { return $false }
}

function Set-PageFile {
    $key = 'HKLM:\SYSTEM\CurrentControlSet\Control\Session Manager\Memory Management'
    $system = $env:SystemDrive
    $old = @((Get-ItemProperty -LiteralPath $key).PagingFiles)
    if (-not (Get-NewPaging $old $system $system $wantMin $wantMax)) { Say 'Файл подкачки уже достаточно большой. Если ещё не перезагружали ноутбук, перезагрузите.' Green; return $false }
    $usage = @(Get-CimInstance Win32_PageFileUsage)
    $disks = @(Get-CimInstance Win32_LogicalDisk -Filter 'DriveType=3' | Sort-Object @{ Expression = { $_.DeviceID -ine $system } }, @{ Expression = { $_.FreeSpace }; Descending = $true })
    $target = $null
    foreach ($disk in $disks) {
        $drive = $disk.DeviceID
        $now = 0
        foreach ($p in $usage) { if ($p.Name -like "$drive*") { $now += $p.AllocatedBaseSize } }
        $free = [math]::Floor($disk.FreeSpace / 1MB)
        $need = $wantMax - $now + 3072
        $note = ''
        if ($drive -ine $system -and -not (Test-Internal $drive)) { $note = ' (внешний диск, не подходит)' }
        Say ("Диск {0} свободно {1} ГБ, нужно {2} ГБ{3}" -f $drive, [math]::Floor($free / 1024), [math]::Ceiling($need / 1024), $note)
        if (-not $target -and -not $note -and $free -ge $need) { $target = $drive }
    }
    if (-not $target) { Say 'Файл подкачки НЕ изменён: нет диска, где хватает места. Освободите место и запустите ещё раз.' Red; return $false }
    $new = @(Get-NewPaging $old $target $system $wantMin $wantMax)
    Say ("Раньше было: " + ($old -join '; '))
    Set-ItemProperty -LiteralPath $key -Name PagingFiles -Value ([string[]]$new) -Type MultiString
    Say ("Файл подкачки увеличен: " + ($new -join '; ')) Green
    return $true
}

function Get-Dirs($path) { try { return @([IO.Directory]::GetDirectories($path)) } catch { return @() } }

# PowerShell wildcards lose folders with [ ] in the name, so the folders are walked by hand.
function Find-Packs($roots) {
    $level = @($roots)
    foreach ($root in $roots) {
        foreach ($user in @(Get-Dirs (Join-Path $root 'Users'))) { $level += [IO.Path]::Combine($user, 'curseforge', 'minecraft') }
    }
    $found = @()
    foreach ($depth in 0..2) {
        $next = @()
        foreach ($folder in $level) {
            foreach ($pack in @(Get-Dirs ([IO.Path]::Combine($folder, 'Instances')))) {
                $dir = [IO.Path]::Combine($pack, 'mods')
                if (-not [IO.Directory]::Exists($dir)) { continue }
                if ([IO.Directory]::GetFiles($dir, 'wildcrownguide-*.jar').Count) { $found += $dir }
            }
            if ($depth -lt 2) { $next += @(Get-Dirs $folder) }
        }
        $level = $next
    }
    return @($found | Sort-Object -Unique)
}

function Get-Mod($mod, $folder) {
    $target = Join-Path $folder $mod.File
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -UseBasicParsing -Uri ($base + $mod.File) -OutFile $target
    if ((Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ine $mod.Sha) { throw "Файл $($mod.File) скачался с ошибкой" }
    return $target
}

function Update-Pack($modsDir, $files) {
    $pack = Split-Path -LiteralPath $modsDir
    $backup = Join-Path $pack 'mods-old'
    Say "Сборка: $pack"
    foreach ($mod in $mods) {
        $jars = @(Get-ChildItem -LiteralPath $modsDir -File | Where-Object { $_.Name -like "$($mod.Id)-*.jar" })
        if (-not $jars.Count) { continue }
        foreach ($jar in $jars) {
            if ($jar.Name -eq $mod.File) { continue }
            [void][IO.Directory]::CreateDirectory($backup)
            $old = Join-Path $backup $jar.Name
            if ([IO.File]::Exists($old)) { [IO.File]::Delete($old) }
            [IO.File]::Move($jar.FullName, $old)
            Say "  убран в mods-old: $($jar.Name)"
        }
        [IO.File]::Copy($files[$mod.Id], (Join-Path $modsDir $mod.File), $true)
        Say "  установлен: $($mod.File)" Green
    }
    $config = Join-Path $pack 'config/badmobs-common.toml'
    if (Test-Path -LiteralPath $config) {
        $text = [IO.File]::ReadAllText($config)
        $fixed = $text -creplace '\bflase\b', 'false'
        if ($fixed -cne $text) {
            [IO.File]::Copy($config, "$config.old", $true)
            [IO.File]::WriteAllText($config, $fixed)
            Say '  исправлена опечатка flase в настройках BadMobs' Green
        }
    }
}

function Start-Fix {
    if (@(Get-Process -Name javaw, java, Minecraft -ErrorAction SilentlyContinue).Count) {
        Say 'Сначала закройте Minecraft и лаунчер, потом запустите этот файл ещё раз.' Red
        return
    }
    $restart = $false
    try { $restart = Set-PageFile } catch { Say "Файл подкачки изменить не удалось: $_" Red }
    Say ''
    try {
        $roots = @(Get-CimInstance Win32_LogicalDisk -Filter 'DriveType=3' | ForEach-Object { $_.DeviceID + '\' })
        $packs = @(Find-Packs $roots)
        if (-not $packs.Count) { Say 'Папка сборки не найдена. Моды поставьте вручную.' Yellow }
        else {
            $temp = Join-Path ([IO.Path]::GetTempPath()) ('packfix-' + [guid]::NewGuid())
            [void][IO.Directory]::CreateDirectory($temp)
            try {
                $files = @{}
                foreach ($mod in $mods) { $files[$mod.Id] = Get-Mod $mod $temp }
                foreach ($dir in $packs) { Update-Pack $dir $files }
            } finally { Remove-Item -LiteralPath $temp -Recurse -Force }
        }
    } catch { Say "Моды обновить не удалось: $_" Red }
    Say ''
    if ($restart) { Say 'ГОТОВО. Теперь обязательно ПЕРЕЗАГРУЗИТЕ ноутбук.' Yellow } else { Say 'Работа закончена. Красные строки выше, если они есть, не выполнены.' }
}

if (-not $env:PACKFIX_TEST) { Start-Fix }
