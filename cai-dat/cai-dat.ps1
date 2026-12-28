# Bộ cài mod một lần bấm cho server bạn bè. Chạy trên Windows PowerShell 5.1 (có sẵn trong Windows 10/11).
# Được nhúng vào CaiMod-DQ.bat và .ps1 bởi bo_cai() trong tools/goi_client.py. Biến môi trường: DQ_FILE = file đang chạy; DQ_THU=1 = chạy thử, không hỏi gì (kèm DQ_MAY = giả số GB RAM của máy).
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = New-Object Text.UTF8Encoding $false
$Host.UI.RawUI.WindowTitle = 'Cài mod vào server example.com'
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
[Net.ServicePointManager]::DefaultConnectionLimit = 16
$Goc = if ($env:DQ_GOC) { $env:DQ_GOC } else { '@@GOC@@' }
$Thu = $env:DQ_THU -eq '1'
$Utf8 = New-Object Text.UTF8Encoding $false
$MaBan = 'dq-server'
$CoGon = '-XX:+UseCompactObjectHeaders' # Java 25: bớt khoảng 0,5 GB bộ nhớ game (đo 23/12 trên máy thử)
$HoSo = 'launcher_profiles.json', 'launcher_profiles_microsoft_store.json' # launcher chính thức: bản tải từ minecraft.net và bản Microsoft Store

function Noi($s, $mau = 'Gray') { Write-Host $s -ForegroundColor $mau }
function Buoc($s) { Write-Host ''; Write-Host "== $s" -ForegroundColor Cyan }
function Doc($f) { [IO.File]::ReadAllText($f, $Utf8) }
function Ghi($f, $s) { [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($f)); [IO.File]::WriteAllText($f, $s, $Utf8) }
function CoTep($f) { $f -and [IO.File]::Exists($f) }
function CoThuMuc($d) { $d -and [IO.Directory]::Exists($d) }
function Bam($f) {
	$h = [Security.Cryptography.SHA512]::Create(); $s = [IO.File]::OpenRead($f)
	try { ([BitConverter]::ToString($h.ComputeHash($s)) -replace '-', '').ToLower() } finally { $s.Dispose(); $h.Dispose() }
}

# ---------- Quyền admin ----------
function XinQuyen {
	$toi = New-Object Security.Principal.WindowsPrincipal ([Security.Principal.WindowsIdentity]::GetCurrent())
	if ($Thu -or $env:DQ_DA_XIN -or $toi.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) { return }
	Noi 'Windows sẽ hỏi quyền quản trị, bấm Yes để cài.' Yellow
	# Truyền thư mục của chính người đang dùng: nếu máy hỏi mật khẩu tài khoản admin khác thì vẫn cài đúng chỗ
	$env:DQ_SID = $toi.Identity.User.Value # HKCU sau khi nâng quyền bằng tài khoản khác là của tài khoản đó
	$dat = foreach ($k in 'DQ_FILE', 'DQ_SID', 'APPDATA', 'LOCALAPPDATA', 'USERPROFILE') { "`$env:$k='" + [Environment]::GetEnvironmentVariable($k).Replace("'", "''") + "';" }
	$lenh = (-join $dat) + "`$env:DQ_DA_XIN='1';iex (([IO.File]::ReadAllText(`$env:DQ_FILE) -split '#--PS--#',3)[2])"
	try {
		Start-Process powershell.exe -Verb RunAs -ArgumentList '-NoProfile', '-ExecutionPolicy', 'Bypass', '-Command', "`"$lenh`""
		exit 0
	} catch { Noi 'Không có quyền quản trị, thử cài bằng quyền thường.' Yellow }
}

# ---------- Tìm launcher ----------
function DocCauHinh($f) { # .cfg của Prism, .properties của Java
	$d = @{}
	foreach ($l in [IO.File]::ReadAllLines($f, $Utf8)) {
		if ($l -match '^\s*([^#!=\[\s][^=]*?)\s*=\s*(.*)$') { $d[$Matches[1]] = $Matches[2] }
	}
	$d
}
function GoJava($s) { # bỏ ký tự thoát của .properties
	$s = [regex]::Replace($s, '\\u([0-9a-fA-F]{4})', { param($m) [string][char][Convert]::ToInt32($m.Groups[1].Value, 16) })
	[regex]::Replace($s, '\\(.)', '$1')
}
function GhiJava($s) {
	$b = New-Object Text.StringBuilder
	foreach ($c in $s.ToCharArray()) {
		if ([int]$c -gt 126) { [void]$b.AppendFormat('\u{0:X4}', [int]$c) } elseif ('\:=#!'.IndexOf($c) -ge 0) { [void]$b.Append('\').Append($c) } else { [void]$b.Append($c) }
	}
	$b.ToString()
}
function DatDong($f, $dat) { # sửa/thêm các dòng khoá=giá trị, giữ nguyên phần còn lại
	$l = New-Object Collections.Generic.List[string]
	if (CoTep $f) { $l.AddRange([string[]][IO.File]::ReadAllLines($f, $Utf8)) }
	foreach ($k in $dat.Keys) {
		$i = $l.FindIndex([Predicate[string]] { param($x) $x -match ('^\s*' + [regex]::Escape($k) + '\s*=') })
		$v = "$k=$($dat[$k])"
		if ($i -ge 0) { $l[$i] = $v; continue }
		$g = $l.IndexOf('[General]')
		$l.Insert($(if ($g -ge 0) { $g + 1 } else { $l.Count }), $v)
	}
	Ghi $f (($l -join "`n") + "`n")
}
function TienTrinh { # chỉ Minecraft và launcher, không đụng chương trình Java khác
	if ($Thu) { return @() }
	@(Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='javaw.exe' or Name like '%prismlauncher%' or Name='MultiMC.exe' or Name='polymc.exe' or Name like '%tlauncher%' or Name like '%legacylauncher%' or Name='MinecraftLauncher.exe' or Name='Minecraft.exe'" |
		Where-Object { $_.Name -notmatch '^javaw?\.exe$' -or "$($_.CommandLine) $($_.ExecutablePath)" -match 'net\.minecraft|KnotClient|prismlauncher|multimc|polymc|legacylauncher|tlauncher|\\\.minecraft' })
}
# Prism, MultiMC và PolyMC cùng một định dạng bản chơi (instance.cfg + mmc-pack.json), khác tên tệp cấu hình và chỗ cài.
# MultiMC và PolyMC bản giải nén để mọi thứ cạnh tệp exe nên tìm thêm theo tiến trình đang mở và mấy chỗ hay giải nén.
function TimMMC($chay, $loai) {
	$nguoi = $env:USERPROFILE
	$mau = @{
		Prism = @{ Cfg = 'prismlauncher.cfg'; Exe = 'prismlauncher.exe'; Goc = @((Join-Path $env:APPDATA 'PrismLauncher')) }
		MultiMC = @{ Cfg = 'multimc.cfg'; Exe = 'MultiMC.exe'; Goc = @("$env:LOCALAPPDATA\Programs\MultiMC", "$env:APPDATA\MultiMC", "$nguoi\MultiMC", "$nguoi\Desktop\MultiMC", "$nguoi\Downloads\MultiMC", "$nguoi\Downloads\mmc-stable-win32\MultiMC", "$env:SystemDrive\MultiMC") }
		PolyMC = @{ Cfg = 'polymc.cfg'; Exe = 'polymc.exe'; Goc = @((Join-Path $env:APPDATA 'PolyMC'), "$env:LOCALAPPDATA\Programs\PolyMC") }
	}[$loai]
	$goc = New-Object Collections.Generic.List[string]
	$goc.AddRange([string[]]$mau.Goc)
	foreach ($p in $chay) { if ($p.Name -eq $mau.Exe -and $p.ExecutablePath) { $goc.Add([IO.Path]::GetDirectoryName($p.ExecutablePath)) } }
	foreach ($g in ($goc | Select-Object -Unique)) {
		$cfg = Join-Path $g $mau.Cfg
		if (-not (CoTep $cfg)) { continue }
		$d = DocCauHinh $cfg
		$ins = $d['InstanceDir']
		if (-not $ins) { $ins = 'instances' }
		if (-not [IO.Path]::IsPathRooted($ins)) { $ins = Join-Path $g $ins }
		$exe = @($chay | Where-Object { $_.Name -eq $mau.Exe } | ForEach-Object ExecutablePath) + @(
			(Join-Path $g $mau.Exe), (Join-Path $env:LOCALAPPDATA "Programs\PrismLauncher\$($mau.Exe)"), (Join-Path $env:ProgramFiles "PrismLauncher\$($mau.Exe)")) |
			Where-Object { CoTep $_ } | Select-Object -First 1
		return @{ Loai = $loai; Ins = $ins.Replace('/', '\'); Exe = $exe; CauHinh = $d; Java = @((Join-Path $g 'java'), $d['JavaPath']) }
	}
}
function TimThuMucGame { # Legacy, TLauncher và launcher dùng .minecraft
	$ra = New-Object Collections.ArrayList
	$tl = Join-Path $env:APPDATA '.tlauncher'
	$cfg = @((Join-Path $tl 'legacy.properties'), (Join-Path $tl 'legacy\Minecraft\tl.properties'), (Join-Path $tl 'tlauncher-2.0.properties')) | Where-Object { CoTep $_ }
	foreach ($c in $cfg) {
		$d = DocCauHinh $c
		$g = if ($d['minecraft.gamedir']) { GoJava $d['minecraft.gamedir'] } else { Join-Path $env:APPDATA '.minecraft' }
		[void]$ra.Add(@{ Goc = $g; CauHinh = $c; Rieng = "$($d['minecraft.gamedir.separate'])".ToLower(); Ram = $d['minecraft.xmx'] })
	}
	$mc = Join-Path $env:APPDATA '.minecraft'
	if (-not ($ra | Where-Object { $_.Goc -eq $mc }) -and ((CoThuMuc "$mc\versions") -or ($HoSo | Where-Object { CoTep "$mc\$_" }))) {
		[void]$ra.Add(@{ Goc = $mc; CauHinh = $null; Rieng = ''; Ram = $null })
	}
	, $ra
}

# ---------- Tải ----------
function TaiVe($ds, $kho) { # nhiều tệp cùng lúc, kiểm SHA-512, thử lại 4 lần
	[void][IO.Directory]::CreateDirectory($kho)
	$cho = New-Object Collections.Queue; $lan = @{}; $xong = 0; $tong = ($ds | Measure-Object size -Sum).Sum; $nhan = 0
	foreach ($t in $ds) {
		$f = Join-Path $kho $t.sha512.Substring(0, 40)
		if ((CoTep $f) -and (New-Object IO.FileInfo $f).Length -eq $t.size -and (Bam $f) -eq $t.sha512) { $xong++; $nhan += $t.size } else { $cho.Enqueue($t) }
	}
	$chay = New-Object Collections.ArrayList
	while ($cho.Count -or $chay.Count) {
		while ($cho.Count -and $chay.Count -lt 6) {
			$t = $cho.Dequeue(); $w = New-Object Net.WebClient; $w.Headers['User-Agent'] = 'dq-cai-mod/1'
			$f = Join-Path $kho $t.sha512.Substring(0, 40)
			[void]$chay.Add(@{ T = $t; F = $f; W = $w; V = $w.DownloadFileTaskAsync([Uri]$t.url, "$f.tmp"); Tu = [DateTime]::UtcNow })
		}
		Start-Sleep -Milliseconds 100
		foreach ($c in @($chay)) {
			if (-not $c.V.IsCompleted -and ([DateTime]::UtcNow - $c.Tu).TotalMinutes -lt 10) { continue }
			$tot = $c.V.Status -eq 'RanToCompletion' -and (Bam "$($c.F).tmp") -eq $c.T.sha512
			if (-not $c.V.IsCompleted) { $c.W.CancelAsync() }
			$chay.Remove($c); $c.W.Dispose()
			if ($tot) {
				if (CoTep $c.F) { [IO.File]::Delete($c.F) }
				[IO.File]::Move("$($c.F).tmp", $c.F); $xong++; $nhan += $c.T.size
				Write-Host ("`r   {0}/{1} tệp, {2:N0}/{3:N0} MB   " -f $xong, $ds.Count, ($nhan / 1MB), ($tong / 1MB)) -NoNewline
			} else {
				$lan[$c.T.path]++
				if ($lan[$c.T.path] -ge 4) { throw "Tải không được $($c.T.path). Kiểm tra mạng rồi chạy lại, phần đã tải không mất." }
				$cho.Enqueue($c.T)
			}
		}
	}
	Write-Host ''
}

function DungLai($ds, $kho, $goc) { # mod đã có sẵn trong máy thì chép lại, khỏi tải
	[void][IO.Directory]::CreateDirectory($kho)
	$tm = $goc | Where-Object { CoThuMuc $_ }
	foreach ($t in $ds) {
		$dich = Join-Path $kho $t.sha512.Substring(0, 40)
		if (CoTep $dich) { continue }
		foreach ($d in $tm) {
			$f = Join-Path $d $t.path.Replace('/', '\')
			if ((CoTep $f) -and (New-Object IO.FileInfo $f).Length -eq $t.size -and (Bam $f) -eq $t.sha512) { [IO.File]::Copy($f, $dich); break }
		}
	}
}

# ---------- Đặt mod vào một thư mục game ----------
function DatGoi($game, $goi, $kho) {
	$game = [IO.Path]::GetFullPath($game); $mods = Join-Path $game 'mods'
	[void][IO.Directory]::CreateDirectory($mods)
	$can = @{}; foreach ($t in $goi.files) { $can[$t.path.ToLower()] = $t }
	$cu = Join-Path $game ('mods-cu\' + (Get-Date -Format 'yyyy-MM-dd_HH-mm-ss')); $dem = 0; $giu = 0
	foreach ($f in [IO.Directory]::GetFiles($mods, '*.jar')) {
		$t = $can['mods/' + [IO.Path]::GetFileName($f).ToLower()]
		if ($t -and (New-Object IO.FileInfo $f).Length -eq $t.size -and (Bam $f) -eq $t.sha512) { $giu++; continue }
		[void][IO.Directory]::CreateDirectory($cu); [IO.File]::Move($f, (Join-Path $cu ([IO.Path]::GetFileName($f)))); $dem++
	}
	$moi = 0
	foreach ($t in $goi.files) {
		$d = Join-Path $game $t.path.Replace('/', '\')
		if ($t.neuChua -and (CoTep $d)) { continue } # giữ cài đặt người chơi đã chỉnh
		if ((CoTep $d) -and (New-Object IO.FileInfo $d).Length -eq $t.size -and (Bam $d) -eq $t.sha512) { continue }
		[void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($d))
		[IO.File]::Copy((Join-Path $kho $t.sha512.Substring(0, 40)), $d, $true); $moi++
	}
	foreach ($t in $goi.files) { if (-not (CoTep (Join-Path $game $t.path.Replace('/', '\')))) { throw "Thiếu $($t.path). Phần mềm diệt virus có thể đã chặn." } }
	MacDinhMoi $game $goi
	BatGoiHinh $game $goi
	DatShader $game
	BoNhoe $game
	HatMotLuong $game
	NhipLenh $game
	ThemServer (Join-Path $game 'servers.dat')
	Noi "   Giữ $giu, thêm $moi mod.$(if ($dem) { " $dem mod cũ được cất ở mods-cu." })" Green
}
function BatGoiHinh($game, $goi) { # gói hình bắt buộc của server (nếu có) được bật sẵn
	$ds = @($goi.goiHinh | ForEach-Object { "file/$_" })
	if (-not $ds) { return }
	$f = Join-Path $game 'options.txt'
	$dong = if (CoTep $f) { @([IO.File]::ReadAllLines($f, $Utf8)) } else { @() }
	$co = @(); $lech = @($goi.goiLech | ForEach-Object { "file/$_" }) # gói ghi số phiên bản cũ: phải khai ở đây thì game mới chịu bật
	foreach ($l in $dong) {
		if ($l -match '^resourcePacks:(\[.*\])$') { $co = @(ConvertFrom-Json $Matches[1] | ForEach-Object { $_ }) }
		if ($l -match '^incompatibleResourcePacks:(\[.*\])$') { $lech += @(ConvertFrom-Json $Matches[1] | ForEach-Object { $_ } | Where-Object { $lech -notcontains $_ }) }
	}
	if (-not $co) { $co = @('vanilla', 'fabric') }
	# gói 64x chỉ bật trên máy từ 16 GB RAM, máy ít hơn dùng bản 32x (bộ nhớ hình ảnh ăn vào RAM, nhất là card tích hợp)
	$doi = @{}; if ($goi.goiNang) { foreach ($p in $goi.goiNang.PSObject.Properties) { $doi["file/$($p.Name)"] = "file/$($p.Value)" } }
	$bo = @($doi.Keys) + @($doi.Values)
	if ($script:May -ge 15) { $ds = @($ds | ForEach-Object { if ($doi[$_]) { $doi[$_] } else { $_ } }) }
	$tat = @($co | Where-Object { $ds -notcontains $_ -and $bo -notcontains $_ -and $_ -notlike 'file/dq-*' }) + $ds # xếp lại đúng thứ tự: sau đè trước
	function Mang($ten, $a) { $ten + ':[' + (($a | ForEach-Object { ConvertTo-Json "$_" }) -join ',') + ']' }
	Ghi $f (((@($dong | Where-Object { $_ -notmatch '^(incompatibleR|r)esourcePacks:' }) + (Mang 'resourcePacks' $tat) + (Mang 'incompatibleResourcePacks' $lech)) -join "`n") + "`n")
}
function BoNhoe($game) { # gói trước để mức gốc của mod: còn 3 tim trở xuống thì màn hình nhoè theo nhịp tim, che mất chữ lúc gục. Người chơi đã tự chỉnh thì để yên
	$f = Join-Path $game 'config\enhancedvisuals-client.json'
	if (-not (CoTep $f)) { return }
	$cu = [IO.File]::ReadAllText($f); $moi = $cu -replace '("heartbeatBlurIntensity"\s*:\s*)50(\.0+)?(?=\s*[,}])', '${1}0.0'
	if ($moi -cne $cu) { Ghi $f $moi }
}
# Hai hàm dưới sửa tệp mod đã tự sinh trên máy cài từ trước (bộ cài không chép đè cấu hình). Làm một lần (.dq), sau đó người chơi chỉnh lại thì để yên
function HatMotLuong($game) { # particle_core chạy hạt trên nhiều luồng: nghi làm văng game (phân tích log 27/12)
	$f = Join-Path $game 'config\particle_core_disabled_optimizations_v2.json'
	if (-not (CoTep $f) -or (CoTep "$f.dq")) { return }
	try {
		$c = Doc $f | ConvertFrom-Json
		$ds = @($c.disableOptimizations | Where-Object { $_ -and $_ -ne 'NONE' })
		if ($ds -notcontains 'ASYNC') {
			$c | Add-Member disableOptimizations @($ds + 'ASYNC') -Force
			Ghi $f ($c | ConvertTo-Json -Depth 8)
		}
		Ghi "$f.dq" 'da tat tick hat nhieu luong'
	} catch { Noi '   Không đọc được cấu hình particle_core, để nguyên.' Yellow }
}
function NhipLenh($game) { # BuildPrint dán bằng lệnh mặc định 20 lệnh mỗi nhịp, dễ làm văng: hạ về 1 cho server này
	$f = Join-Path $game 'config\voxelsprout\command_pace.json'
	if (-not (CoTep $f) -or (CoTep "$f.dq")) { return }
	try {
		$c = Doc $f | ConvertFrom-Json
		$m = $c.'example.com'
		if (-not $m -or $m.reader -lt 2 -or $m.opPerTick -gt 1) {
			$moi = [ordered]@{ opPerTick = 1; costFactor = $(if ($m.costFactor -ge 1) { [int]$m.costFactor } else { 1 }); reader = 2; shortCommands = [bool]$m.shortCommands }
			$c | Add-Member 'example.com' ([pscustomobject]$moi) -Force
			Ghi $f ($c | ConvertTo-Json -Depth 8)
		}
		Ghi "$f.dq" 'da ha nhip lenh'
	} catch { Noi '   Không đọc được nhịp lệnh của BuildPrint, để nguyên.' Yellow }
}
function DatShader($game) { # shader TẮT sẵn cho mọi máy, ai thích thì tự bật (phím K); đã chọn gì rồi thì để yên
	$f = Join-Path $game 'config\iris.properties'
	if (-not (CoTep $f) -or (DocCauHinh $f)['shaderPack']) { return }
	DatDong $f ([ordered]@{ shaderPack = 'ComplementaryUnbound_r5.10.1.zip'; enableShaders = 'false' })
}
function MacDinhMoi($game, $goi) { # máy mới (chưa có options.txt): tầm nhìn, hạt như khi nhập .mrpack. Máy đã chơi thì không đụng
	$f = Join-Path $game 'options.txt'
	if ((CoTep $f) -or -not $goi.tuyChonMoi) { return }
	Ghi $f ((@($goi.tuyChonMoi) -join "`n") + "`n")
}
# Laptop hai card: Windows hay chạy javaw.exe bằng card tích hợp. Ghi đúng giá trị mà Settings > Display > Graphics ghi khi chọn High performance
# (2 = DXGI_GPU_PREFERENCE_HIGH_PERFORMANCE). Java nào người dùng đã chọn rồi thì giữ nguyên. Máy một card thì Windows bỏ qua.
function KhoaCard { # khoá của chính người đang dùng máy, kể cả khi bộ cài chạy bằng quyền của tài khoản admin khác
	if ($env:DQ_GPU_KHOA) { return $env:DQ_GPU_KHOA }
	if ($Thu) { return }
	$goc = if ($env:DQ_SID -match '^S-1-[\d-]+$') { "Registry::HKEY_USERS\$env:DQ_SID" } else { 'HKCU:' }
	"$goc\Software\Microsoft\DirectX\UserGpuPreferences"
}
function CardManh($goc) {
	$khoa = KhoaCard
	if (-not $khoa) { return }
	$ds = New-Object Collections.Generic.List[string]
	foreach ($g in ($goc | Where-Object { $_ } | ForEach-Object { $_.Replace('/', '\') } | Select-Object -Unique)) {
		if ($g -like '*\javaw.exe') { if (CoTep $g) { $ds.Add($g) } }
		elseif (CoThuMuc $g) { Get-ChildItem -LiteralPath $g -Filter javaw.exe -Recurse -Depth 6 -File -ErrorAction SilentlyContinue | ForEach-Object { $ds.Add($_.FullName) } }
	}
	$moi = 0; $da = 0
	try {
		if (-not (Test-Path -LiteralPath $khoa)) { [void](New-Item -Path $khoa -Force) }
		$co = @((Get-Item -LiteralPath $khoa).GetValueNames())
		foreach ($e in ($ds | Sort-Object -Unique)) {
			if ($co -contains $e) { $da++; continue }
			[void](New-ItemProperty -LiteralPath $khoa -Name $e -Value 'GpuPreference=2;' -PropertyType String); $moi++
		}
	} catch { Noi '   Không đặt được card đồ hoạ. Đặt tay: Settings > System > Display > Graphics, thêm javaw.exe, chọn High performance.' Yellow; return }
	if ($moi) { Noi "   Đã bảo Windows chạy Java của game bằng card mạnh ($moi tệp javaw.exe)." }
	elseif (-not $da) { Noi '   Chưa thấy Java của launcher. Laptop hai card: mở game một lần rồi chạy lại file này.' Yellow }
}
function ThemServer($f) { # servers.dat là NBT không nén: chèn example.com vào đầu danh sách
	function Chu($s) { $b = $Utf8.GetBytes($s); [byte[]](@([byte]($b.Length -shr 8), [byte]($b.Length -band 255)) + $b) }
	$muc = [byte[]](@([byte]8) + (Chu 'name') + (Chu 'The Darkness') + @([byte]8) + (Chu 'ip') + (Chu 'example.com') + @([byte]0))
	$dau = [byte[]](@([byte]9) + (Chu 'servers') + @([byte]10))
	$cu = New-Object byte[] 0
	if (CoTep $f) { $cu = [IO.File]::ReadAllBytes($f) }
	$la1 = [Text.Encoding]::GetEncoding(28591)
	$chuoi = $la1.GetString($cu)
	# máy đã có mục này thì để nguyên cả tên: JourneyMap đặt thư mục bản đồ theo tên mục server, đổi tên là mất bản đồ và điểm đánh dấu
	if ($chuoi.Contains('example.com')) { return }
	$i = $chuoi.IndexOf($la1.GetString($dau), [StringComparison]::Ordinal)
	if ($i -ge 0) {
		$p = $i + $dau.Length
		$n = (([int]$cu[$p] -shl 24) -bor ([int]$cu[$p + 1] -shl 16) -bor ([int]$cu[$p + 2] -shl 8) -bor [int]$cu[$p + 3]) + 1
		$sau = if ($p + 4 -lt $cu.Length) { $cu[($p + 4)..($cu.Length - 1)] } else { @() }
		$ra = [byte[]](@($cu[0..($p - 1)]) + @([byte]($n -shr 24), [byte](($n -shr 16) -band 255), [byte](($n -shr 8) -band 255), [byte]($n -band 255)) + $muc + $sau)
		[IO.File]::Copy($f, "$f.truoc-dq", $true)
	} elseif ($cu.Length -lt 40) { # chưa có hoặc danh sách trống
		$ra = [byte[]](@([byte]10, [byte]0, [byte]0) + $dau + @([byte]0, [byte]0, [byte]0, [byte]1) + $muc + @([byte]0))
	} else { return }
	[IO.File]::WriteAllBytes($f, $ra)
}

# Máy dưới 15 GB: mức cao hơn mức đích cũng hạ (hướng dẫn cũ khuyên 6 GB cho mọi máy, Windows thiếu bộ nhớ). Từ 15 GB: chỉ nâng, giữ mức người chơi tự đặt
function CanDatRam([int]$cu, [int]$ram) {
	if ($cu -lt $ram) { return $true }
	if ($cu -eq $ram -or $script:May -ge 15) { return $false }
	Noi "   Máy có $script:May GB RAM: đã hạ RAM cho game từ $cu xuống $ram MB." Yellow
	$true
}

# đã cài bộ này: jar đường hầm của gói cũ hoặc jar gộp The Darkness
function CoGoi($mods) { [bool](@([IO.Directory]::GetFiles($mods, 'duongham-*.jar')) + @([IO.Directory]::GetFiles($mods, 'the-darkness-*.jar'))).Count }

function CaiMMC($mmc, $goi, $kho, $ram) {
	$chon = $null
	if (CoThuMuc $mmc.Ins) { # đang có bản chơi server này thì cập nhật chính nó, giữ phím tắt, bản đồ, shader
		$chon = [IO.Directory]::GetDirectories($mmc.Ins) | Where-Object { CoTep "$_\instance.cfg" } | ForEach-Object {
			$m = @("$_\minecraft\mods", "$_\.minecraft\mods") | Where-Object { CoThuMuc $_ } | Select-Object -First 1
			if ($m -and (CoGoi $m)) { @{ D = $_; T = [long]"0$((DocCauHinh "$_\instance.cfg")['lastLaunchTime'])" } }
		} | Sort-Object { $_.T } -Descending | Select-Object -First 1 | ForEach-Object { $_.D }
	}
	if (-not $chon) {
		$chon = Join-Path $mmc.Ins $MaBan
		if (-not (CoTep "$chon\instance.cfg")) { Ghi "$chon\instance.cfg" "[General]`nConfigVersion=1.3`nInstanceType=OneSix`nname=The Darkness (example.com)`n" }
	}
	if ((DocCauHinh "$chon\instance.cfg")['name'] -eq 'Server bạn bè (example.com)') { DatDong "$chon\instance.cfg" ([ordered]@{ name = 'The Darkness (example.com)' }) }
	$pack = "$chon\mmc-pack.json"
	$cu = if (CoTep $pack) { Doc $pack | ConvertFrom-Json } else { $null }
	$ban = @{}; if ($cu) { foreach ($c in $cu.components) { $ban[$c.uid] = $c.version } }
	$mmcThem = $mmc.Loai -ne 'Prism' # Fabric loader cần intermediary; Prism tự thêm, hai launcher kia thì khai sẵn
	if ($ban['net.minecraft'] -ne $goi.minecraft -or $ban['net.fabricmc.fabric-loader'] -ne $goi.fabric -or ($mmcThem -and $ban['net.fabricmc.intermediary'] -ne $goi.minecraft)) {
		$phan = @(@{ uid = 'net.minecraft'; version = $goi.minecraft; important = $true })
		if ($mmcThem) { $phan += @{ uid = 'net.fabricmc.intermediary'; version = $goi.minecraft; dependencyOnly = $true } }
		$phan += @{ uid = 'net.fabricmc.fabric-loader'; version = $goi.fabric }
		Ghi $pack (@{ formatVersion = 1; components = $phan } | ConvertTo-Json -Depth 5)
	}
	$d = DocCauHinh "$chon\instance.cfg"
	if ($d['OverrideMemory'] -ne 'true' -or (CanDatRam "0$($d['MaxMemAlloc'])" $ram)) { DatDong "$chon\instance.cfg" ([ordered]@{ OverrideMemory = 'true'; MinMemAlloc = 1024; MaxMemAlloc = $ram }) }
	$d = DocCauHinh "$chon\instance.cfg"
	$co = "$($d['JvmArgs'])".Trim('"')
	if (-not $co.Contains($CoGon)) { DatDong "$chon\instance.cfg" ([ordered]@{ OverrideJavaArgs = 'true'; JvmArgs = "$co $CoGon".Trim() }) }
	$game = if ((CoThuMuc "$chon\.minecraft") -and -not (CoThuMuc "$chon\minecraft")) { "$chon\.minecraft" } else { "$chon\minecraft" }
	Noi "   $($mmc.Loai): $chon"
	DatGoi $game $goi $kho
	[IO.Path]::GetFileName($chon)
}
function ThuMucChoi($g, $ten) { switch ($g.Rieng) { 'version' { Join-Path $g.Goc "home\$ten" } 'family' { Join-Path $g.Goc 'home\Server-DQ' } 'true' { Join-Path $g.Goc 'home\Server-DQ' } default { $g.Goc } } }
function RiengMoi($g) { # launcher chính thức, .minecraft chưa từng cài bộ này: bản chơi dùng thư mục riêng, không đụng mod và cài đặt sẵn có
	if ($g.CauHinh -or ((CoThuMuc "$($g.Goc)\mods") -and (CoGoi "$($g.Goc)\mods"))) { return $false }
	foreach ($n in $HoSo) {
		$pf = Join-Path $g.Goc $n
		if (CoTep $pf) { try { if ((Doc $pf | ConvertFrom-Json).profiles) { return $true } } catch {} }
	}
	$false
}
function HoSoCu($g) { # các bản chơi đã khai ở launcher chính chủ từ lần cài trước, mỗi tệp hồ sơ một
	foreach ($n in $HoSo) {
		$pf = Join-Path $g.Goc $n
		if (CoTep $pf) { try { $h = (Doc $pf | ConvertFrom-Json).profiles.$MaBan; if ($h) { $h } } catch {} }
	}
}
# thư mục mà một bản chơi của launcher chính chủ sẽ mở ($h = bản đã khai, rỗng nếu cài lần đầu)
function DichHoSo($g, $ten, $h) {
	if ($h -and $h.gameDir) { return $h.gameDir } # người chơi (hay lần cài trước) đã chỉ chỗ thì giữ
	$chung = ThuMucChoi $g $ten # gốc .minecraft, hoặc thư mục tách riêng của Legacy/TLauncher
	if (-not $h) { if (RiengMoi $g) { return Join-Path $g.Goc 'home\Server-DQ' } return $chung }
	# bản khai cũ thiếu gameDir: đang chơi ở gốc thì giữ; gốc chưa hề có gói mà Legacy để chỗ khác thì gói nằm ở chỗ đó
	$m = Join-Path $g.Goc 'mods'
	if ($chung -ne $g.Goc -and -not ((CoThuMuc $m) -and (CoGoi $m))) { return $chung }
	$g.Goc
}
function DuongDay($d) { [IO.Path]::GetFullPath($d).TrimEnd('\') }
function CoModKhac($m) { (CoThuMuc $m) -and [IO.Directory]::GetFiles($m, '*.jar').Count -gt 0 -and -not (CoGoi $m) }
function ModRieng($g) { # thư mục mod dùng chung đang chứa bộ mod khác, chưa từng cài bộ này
	$cu = @(HoSoCu $g)
	if (@($cu | Where-Object { $_.gameDir }).Count) { return $false }
	if (-not $cu.Count -and (RiengMoi $g)) { return $false }
	if ($g.Rieng -in 'version', 'family', 'true') { return $false }
	CoModKhac (Join-Path (ThuMucChoi $g '') 'mods')
}
function CaiThuong($g, $goi, $kho, $ram) {
	$ten = "Server-DQ-$($goi.minecraft)"; $v = Join-Path $g.Goc "versions\$ten"
	# Tệp phiên bản Fabric chính chủ, đổi tên cho dễ thấy; Minecraft và Java do launcher tự tải khi bấm chơi
	$js = $goi.fabricJson | ConvertTo-Json -Depth 20 | ConvertFrom-Json
	$js.id = $ten; $js | Add-Member family 'Server-DQ' -Force
	Ghi "$v\$ten.json" ($js | ConvertTo-Json -Depth 20)
	$cu = @(HoSoCu $g)
	$dich = New-Object Collections.Generic.List[string] # mọi thư mục mà launcher nào đó sẽ mở: thiếu một chỗ là chỗ đó còn mod cũ
	$khai = $false # đã khai bản chơi với một launcher chưa
	foreach ($n in $HoSo) { # có tệp nào ghi tệp đó
		$pf = Join-Path $g.Goc $n
		if (-not (CoTep $pf)) { continue }
		try {
			$p = Doc $pf | ConvertFrom-Json
			if ($p.profiles) {
				if (-not (CoTep "$pf.truoc-dq")) { [IO.File]::Copy($pf, "$pf.truoc-dq") } # giữ bản TRƯỚC khi cài, chạy lại không đè
				$gio = [DateTime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ss.fffZ')
				$ho = $p.profiles.$MaBan
				$mau = if ($ho) { $ho } elseif ($cu.Count) { $cu[0] } else { $null } # tệp chưa có bản khai thì theo tệp đã có
				$d = DuongDay (DichHoSo $g $ten $mau)
				if ($ho) { # chạy lại: chỉ đổi phiên bản và mức RAM, giữ tên, thư mục, cờ Java và cỡ cửa sổ người chơi đã đặt
					$java = "$($ho.javaArgs)"
					if ($java -match '-Xmx(\d+)([mMgG])') {
						$dang = [int]$Matches[1] * $(if ($Matches[2] -eq 'g') { 1024 } else { 1 })
						if (CanDatRam $dang $ram) { $java = $java -replace '-Xmx\d+[mMgG]', "-Xmx${ram}M" }
					} else { $java = "-Xmx${ram}M $java" }
					if (-not $java.Contains($CoGon)) { $java = "$java $CoGon" }
					$ho | Add-Member javaArgs $java.Trim() -Force
					$ho | Add-Member lastVersionId $ten -Force
					$ho | Add-Member lastUsed $gio -Force
					if ($ho.name -eq 'Server bạn bè (example.com)') { $ho.name = 'The Darkness (example.com)' }
				} else {
					$ho = [pscustomobject]@{ name = 'The Darkness (example.com)'; type = 'custom'; created = $gio; lastUsed = $gio; lastVersionId = $ten; javaArgs = "-Xmx${ram}M $CoGon" }
					$p.profiles | Add-Member $MaBan $ho -Force
				}
				if (-not $ho.gameDir -and $d -ne (DuongDay $g.Goc)) { $ho | Add-Member gameDir $d -Force }
				Ghi $pf ($p | ConvertTo-Json -Depth 20)
				$khai = $true
				if ($dich -notcontains $d) { $dich.Add($d) }
			}
		} catch { Noi "   Không thêm được vào launcher chính thức ($n), bỏ qua." Yellow }
	}
	$chung = DuongDay (ThuMucChoi $g $ten)
	if ($g.CauHinh) { # Legacy/TLauncher mở thư mục của nó
		if ($dich.Count -and $dich -notcontains $chung -and (CoModKhac (Join-Path $chung 'mods'))) {
			Noi "   Để yên $chung cho Legacy/TLauncher: đang có bộ mod khác. Vào server bằng launcher chính thức." Yellow
		} else {
			$dat = [ordered]@{ 'login.version' = GhiJava $ten }
			if ("$($g.Ram)" -in '', 'auto' -or ("$($g.Ram)" -match '^\d+$' -and (CanDatRam $g.Ram $ram))) { $dat['minecraft.xmx'] = $ram }
			DatDong $g.CauHinh $dat
			$khai = $true
			if ($dich -notcontains $chung) { $dich.Add($chung) }
		}
	}
	if (-not $dich.Count) { $dich.Add($chung) } # không có hồ sơ nào để khai: vẫn đặt mod vào chỗ game thường mở
	$hong = @() # một thư mục hỏng (ổ đã rút) không được làm các thư mục khác bỏ dở
	foreach ($d in $dich) {
		Noi "   Thư mục game: $d"
		try { DatGoi $d $goi $kho } catch { $hong += "$d ($($_.Exception.Message))"; Noi "   Không đặt được mod vào $d, bỏ qua." Yellow }
	}
	if ($hong.Count -eq $dich.Count) { throw ($hong -join '; ') }
	if ($khai) { $script:DaKhai = $true }
	$ten
}

function LoiTat($exe, $dat) { # Shell.Application vì WScript.Shell hỏng khi đường dẫn có dấu tiếng Việt
	$ban = [Environment]::GetFolderPath('Desktop')
	if (-not $ban.StartsWith("$env:USERPROFILE\")) { $ban = @("$env:USERPROFILE\OneDrive\Desktop", "$env:USERPROFILE\Desktop") | Where-Object { CoThuMuc $_ } | Select-Object -First 1 }
	if (-not $ban) { return $null }
	$f = Join-Path $ban 'Vào server DQ.lnk'
	[IO.File]::WriteAllBytes($f, (New-Object byte[] 0))
	$l = (New-Object -ComObject Shell.Application).NameSpace($ban).ParseName('Vào server DQ.lnk').GetLink
	$l.Path = $exe; $l.Arguments = $dat; $l.Save()
	$f
}

# Launcher giữ danh sách bản chơi trong cơ sở dữ liệu hoặc định dạng riêng: ghi tệp vào không nhận, nên chỉ chỉ đường nhập tay
function TimNhapTay {
	$ra = @()
	if (CoTep "$env:APPDATA\ModrinthApp\app.db") { $ra += 'Modrinth' }
	if (CoThuMuc "$env:USERPROFILE\curseforge\minecraft\Instances") { $ra += 'CurseForge' }
	if (CoThuMuc "$env:APPDATA\ATLauncher\instances") { $ra += 'ATLauncher' }
	$ra
}
function NoiNhapTay($ds) {
	$trang = "$Goc/#launcher-khac"
	foreach ($t in $ds) { Noi "Thấy $(if ($t -eq 'Modrinth') { 'Modrinth App' } elseif ($t -eq 'CurseForge') { 'CurseForge App' } else { $t }): bộ cài không tự thêm được vào đó. Cách nhập tay: $trang" Yellow }
}

function Chinh {
	Noi 'CÀI MOD VÀO SERVER example.com' White
	if ([Environment]::OSVersion.Version.Major -lt 10) { throw 'Cần Windows 10 trở lên (Minecraft bản này không chạy trên Windows cũ hơn).' }
	if (-not [Environment]::Is64BitOperatingSystem) { throw 'Cần Windows 64-bit.' }
	XinQuyen

	Buoc '1/4 Tìm Minecraft trên máy'
	$chay = @(TienTrinh)
	$java = @($chay | ForEach-Object { $_.ExecutablePath } | Where-Object { $_ -like '*\javaw.exe' }) # Java đang chạy game, ghi nhớ trước khi tắt
	$mmcs = @('Prism', 'MultiMC', 'PolyMC' | ForEach-Object { TimMMC $chay $_ } | Where-Object { $_ }); $khac = TimThuMucGame
	foreach ($m in $mmcs) { Noi "   Thấy $($m.Loai)." }
	foreach ($g in $khac) { Noi "   Thấy thư mục game $($g.Goc)" }
	$tay = TimNhapTay
	if (-not $mmcs -and -not $khac.Count) {
		if ($tay) { NoiNhapTay $tay; throw 'Máy chỉ có launcher phải nhập tay (xem các dòng trên).' }
		if (-not $Thu) { Start-Process 'https://prismlauncher.org/download/windows/'; Start-Process 'https://llaun.ch/' }
		throw 'Máy chưa có launcher. Mình vừa mở trang tải Prism và Legacy: cài một cái, đăng nhập, mở nó lên một lần, rồi chạy lại file này. Prism và launcher chính thức cần tài khoản Microsoft có Minecraft, không có thì dùng Legacy.'
	}

	Buoc '2/4 Tải mod mới nhất của server'
	$w = New-Object Net.WebClient; $w.Encoding = $Utf8; $w.Headers['User-Agent'] = 'dq-cai-mod/1'
	$goi = $w.DownloadString("$Goc/goi.json") | ConvertFrom-Json
	$goi.files = @($goi.files) + @($goi.cauHinh | Where-Object { $_ }) + @($goi.banVe | Where-Object { $_ })
	foreach ($t in $goi.files) {
		if (($t.path -notmatch '^(mods|resourcepacks|shaderpacks)/[^/\\:*?"<>|]+$' -and $t.path -notmatch '^config/([\w-][\w.-]*/)*[\w-][\w.-]*$' -and $t.path -notmatch '^schematics/([\w-][\w.-]*/)*[\w-][\w.-]*\.litematic$') -or $t.sha512 -notmatch '^[0-9a-f]{128}$') { throw "Danh sách mod lạ: $($t.path)" }
		if ($t.url -notmatch '^https://') { $t.url = "$Goc/$($t.url)" }
		if (-not ($t.url.StartsWith('https://cdn.modrinth.com/') -or $t.url.StartsWith("$Goc/"))) { throw "Địa chỉ lạ: $($t.url)" }
	}
	$kho = Join-Path $env:LOCALAPPDATA 'dq-cai-mod'
	$san = New-Object Collections.Generic.List[string]
	foreach ($m in $mmcs) { if (CoThuMuc $m.Ins) { foreach ($i in [IO.Directory]::GetDirectories($m.Ins)) { $san.Add("$i\minecraft"); $san.Add("$i\.minecraft") } } }
	foreach ($g in $khac) { $san.Add($g.Goc); if (CoThuMuc "$($g.Goc)\home") { $san.AddRange([IO.Directory]::GetDirectories("$($g.Goc)\home")) } }
	DungLai @($goi.files) $kho $san
	TaiVe @($goi.files) $kho

	Buoc '3/4 Tắt game và launcher'
	$chay = @(TienTrinh)
	if ($chay) {
		foreach ($p in $chay) { try { [void](Get-Process -Id $p.ProcessId).CloseMainWindow() } catch {} } # cho game kịp lưu
		$bat = Get-Date; $bao = $false
		while ($true) { # launcher chờ 8 giây; game chờ tới 60 giây vì thế giới chơi đơn có thể đang lưu
			$con = @($chay | Where-Object { Get-Process -Id $_.ProcessId -ErrorAction SilentlyContinue })
			$game = @($con | Where-Object { $_.Name -match '^javaw?\.exe$' -and "$($_.CommandLine)" -match 'net\.minecraft|KnotClient' })
			$giay = ((Get-Date) - $bat).TotalSeconds
			if (-not $con -or $giay -ge 60 -or ($giay -ge 8 -and -not $game)) { break }
			if ($giay -ge 8 -and -not $bao) { Noi '   Chờ game lưu xong...'; $bao = $true }
			Start-Sleep -Milliseconds 300
		}
		foreach ($p in $chay) { Stop-Process -Id $p.ProcessId -Force -ErrorAction SilentlyContinue }
		Start-Sleep -Seconds 1
		Noi '   Đã tắt.'
	} else { Noi '   Game đang tắt sẵn.' }

	Buoc '4/4 Đặt mod vào game'
	$may = if ($Thu -and $env:DQ_MAY) { [int]$env:DQ_MAY } else { [math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB) }
	$script:May = $may
	# đo 24/12 (194 mod, tầm nhìn 16, đi 24 vùng đất mới): 3 GB vẫn đủ, sau dọn còn 1,6-2,8 GB; để dư nửa GB
	$ram = if ($may -ge 15) { 6144 } elseif ($may -ge 11) { 4608 } else { 3584 }
	if ($may -lt 11) { Noi "   Máy có $may GB RAM: đóng bớt trình duyệt khi chơi, giảm tầm nhìn xuống 8." Yellow }
	$ma = $null; $prism = $null; $daMMC = @(); $loi = @()
	foreach ($m in $mmcs) {
		try {
			$ban = CaiMMC $m $goi $kho $ram
			$daMMC += @{ M = $m; Ban = $ban }
			if ($m.Loai -eq 'Prism') { $prism = $m; $ma = $ban }
		} catch { $loi += "$($m.Loai): $($_.Exception.Message)" }
	}
	$ten = $null; $script:DaKhai = $false
	foreach ($g in $khac) {
		if ($daMMC -and (ModRieng $g)) { Noi "   Để yên $($g.Goc): đang có bộ mod khác. Vào server bằng $($daMMC[0].M.Loai)." Yellow; continue }
		try { $ten = CaiThuong $g $goi $kho $ram } catch { $loi += "$($g.Goc): $($_.Exception.Message)" }
	}
	if (-not $daMMC -and -not $ten) { throw ($loi -join "`n") }
	foreach ($l in $loi) { Noi "   Bỏ qua $l" Yellow }
	[IO.Directory]::Delete($kho, $true)

	# Java mà các launcher tự tải về
	$java += @("$env:LOCALAPPDATA\Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime", "${env:ProgramFiles(x86)}\Minecraft Launcher\runtime", "$env:APPDATA\.minecraft\runtime", "$env:APPDATA\.tlauncher")
	foreach ($g in $khac) { $java += "$($g.Goc)\runtime" }
	foreach ($m in $mmcs) { $java += $m.Java }
	CardManh $java

	Write-Host ''
	if ($daMMC -or $script:DaKhai) { Noi 'XONG! Máy đã đủ mod.' Green } else { Noi 'Đã chép mod nhưng CHƯA thêm được vào launcher nào.' Yellow }
	if ($script:DaKhai) { Noi "Legacy / launcher khác: mở lên, chọn phiên bản '$ten' (thường đã chọn sẵn), bấm chơi, vào Multiplayer > The Darkness (máy cài từ trước vẫn hiện tên Server bạn bè)." White }
	elseif (-not $daMMC) { Noi "Cài Prism, launcher chính thức hoặc Legacy, đăng nhập, mở lên một lần rồi chạy lại file này. Launcher khác: tự chọn phiên bản '$ten'." White }
	foreach ($x in $daMMC) {
		if ($x.M.Loai -eq 'MultiMC' -or $x.M.Loai -eq 'PolyMC') { Noi "$($x.M.Loai): mở lên, chọn bản '$($x.Ban)', Edit > Settings > Java chọn Java 25 (chưa có thì tải ở https://adoptium.net), rồi Launch." White }
		elseif ($x.M.CauHinh['AutomaticJavaSwitch'] -eq 'false' -or $x.M.CauHinh['AutomaticJavaDownload'] -eq 'false') { Noi "Prism đang tắt tự chọn Java: Settings > Java, bật tự nhận và tự tải Java, hoặc chọn Java 25 cho bản '$($x.Ban)'." Yellow }
	}
	if ($tay) { NoiNhapTay $tay }
	if ($ma -and $prism.Exe) {
		$lk = $null
		try { $lk = LoiTat $prism.Exe "--launch `"$ma`" --server example.com" } catch { Noi 'Không tạo được biểu tượng ngoài màn hình, bỏ qua.' Yellow }
		if (-not $lk) { Noi "Prism: mở lên, chọn bản '$ma', bấm Launch, vào Multiplayer > The Darkness (máy cài từ trước vẫn hiện tên Server bạn bè)." White; if (-not $Thu) { [void](Read-Host 'Nhấn Enter để đóng') }; return }
		Noi "Prism: bấm biểu tượng 'Vào server DQ' ngoài màn hình là vào thẳng server." White
		if (-not $Thu -and (Read-Host 'Gõ C rồi Enter để vào chơi luôn, hoặc chỉ Enter để đóng') -match '^c') { Start-Process explorer.exe "`"$lk`"" } # qua explorer để game không chạy quyền admin
	} elseif (-not $Thu) { [void](Read-Host 'Nhấn Enter để đóng') }
}

try { Chinh } catch {
	Write-Host ''
	Noi "CHƯA CÀI ĐƯỢC: $($_.Exception.Message)" Red
	if ($Thu) { Noi $_.ScriptStackTrace; exit 1 }
	Noi 'Chụp màn hình này gửi vào nhóm nhé. Mod cũ của bạn không bị xoá.' Yellow
	[void](Read-Host 'Nhấn Enter để đóng'); exit 1
}
