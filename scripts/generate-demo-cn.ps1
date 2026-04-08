$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$demoRoot = Join-Path $repoRoot 'demo-assets'
$avatarDir = Join-Path $demoRoot 'avatar'
$productDir = Join-Path $demoRoot 'product'
$sqlPath = Join-Path $repoRoot 'sql\demo_seed_cn.sql'

$utf8NoBom = [System.Text.UTF8Encoding]::new($false)

function Ensure-Dir([string]$path) {
    if (-not (Test-Path -LiteralPath $path)) {
        New-Item -ItemType Directory -Path $path -Force | Out-Null
    }
}

function Save-Text([string]$path, [string]$content) {
    [System.IO.File]::WriteAllText($path, $content, $utf8NoBom)
}

function Escape-Xml([string]$text) {
    if ($null -eq $text) { return '' }
    return $text.Replace('&', '&amp;').Replace('<', '&lt;').Replace('>', '&gt;').Replace('"', '&quot;')
}

function Q($value) {
    if ($null -eq $value) { return 'NULL' }
    if ($value -is [string]) {
        return "'" + $value.Replace("'", "''") + "'"
    }
    if ($value -is [bool]) {
        return $(if ($value) { '1' } else { '0' })
    }
    return [string]$value
}

function Split-Label([string]$text, [int]$chunkSize = 6) {
    if ([string]::IsNullOrWhiteSpace($text)) { return @('') }
    $clean = $text -replace '【演示】', ''
    $chars = $clean.ToCharArray()
    $parts = @()
    for ($i = 0; $i -lt $chars.Length; $i += $chunkSize) {
        $len = [Math]::Min($chunkSize, $chars.Length - $i)
        $parts += -join $chars[$i..($i + $len - 1)]
        if ($parts.Count -ge 3) { break }
    }
    return $parts
}

function Get-QualityText([int]$quality) {
    switch ($quality) {
        1 { '全新' }
        2 { '几乎全新' }
        3 { '轻微使用' }
        4 { '明显使用' }
        default { '其他成色' }
    }
}

function Get-TradeModeText([int]$tradeMode) {
    switch ($tradeMode) {
        1 { '邮寄' }
        2 { '自提/面交' }
        3 { '邮寄/自提均可' }
        default { '邮寄' }
    }
}

function Get-UserLevel([int]$score) {
    if ($score -ge 140) { return 3 }
    if ($score -ge 100) { return 2 }
    return 1
}

function Assert-NoDemoCopy([string]$text, [string]$fieldName, [object]$productRef) {
    if ([string]::IsNullOrWhiteSpace($text)) { return }
    $bannedTerms = @('演示', '联调', '测试', '搜索筛选', '详情展示')
    foreach ($term in $bannedTerms) {
        if ($text.Contains($term)) {
            throw "商品$fieldName包含不应展示给用户的字样：$term。商品：$productRef"
        }
    }
}

function New-AvatarSvg($user, [string]$bgColor, [string]$accentColor) {
    $char = Escape-Xml($user.Nickname.Substring(0, 1))
    $nickname = Escape-Xml($user.Nickname)
    return @"
<svg xmlns="http://www.w3.org/2000/svg" width="320" height="320" viewBox="0 0 320 320">
  <defs>
    <linearGradient id="g" x1="0" x2="1" y1="0" y2="1">
      <stop offset="0%" stop-color="$bgColor"/>
      <stop offset="100%" stop-color="$accentColor"/>
    </linearGradient>
  </defs>
  <rect width="320" height="320" rx="44" fill="url(#g)"/>
  <circle cx="160" cy="128" r="64" fill="rgba(255,255,255,0.18)"/>
  <circle cx="160" cy="352" r="132" fill="rgba(255,255,255,0.16)"/>
  <text x="160" y="150" text-anchor="middle" font-size="72" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#ffffff" font-weight="700">$char</text>
  <text x="160" y="268" text-anchor="middle" font-size="26" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#ffffff" opacity="0.95">$nickname</text>
</svg>
"@
}

function New-ProductSvg($product, [string]$kind, [string]$color) {
    $parts = Split-Label $product.Title
    $line1 = Escape-Xml($parts[0])
    $line2 = Escape-Xml($(if ($parts.Count -gt 1) { $parts[1] } else { '' }))
    $line3 = Escape-Xml($(if ($parts.Count -gt 2) { $parts[2] } else { '' }))
    $city = Escape-Xml($product.Location)
    $category = Escape-Xml($product.CategoryName)
    $quality = Escape-Xml($product.QualityText)
    $kindText = Escape-Xml($kind)
    $price = [string]::Format('￥{0}', $product.Price)
    return @"
<svg xmlns="http://www.w3.org/2000/svg" width="960" height="960" viewBox="0 0 960 960">
  <defs>
    <linearGradient id="bg" x1="0" x2="1" y1="0" y2="1">
      <stop offset="0%" stop-color="$color"/>
      <stop offset="100%" stop-color="#f8fafc"/>
    </linearGradient>
  </defs>
  <rect width="960" height="960" rx="56" fill="url(#bg)"/>
  <rect x="64" y="64" width="832" height="832" rx="40" fill="rgba(255,255,255,0.72)"/>
  <rect x="112" y="116" width="210" height="60" rx="30" fill="$color"/>
  <text x="217" y="155" text-anchor="middle" font-size="28" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#ffffff" font-weight="700">$category</text>
  <rect x="658" y="116" width="190" height="60" rx="30" fill="#111827"/>
  <text x="753" y="155" text-anchor="middle" font-size="28" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#ffffff">$kindText</text>
  <text x="120" y="330" font-size="76" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#0f172a" font-weight="700">$line1</text>
  <text x="120" y="430" font-size="68" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#0f172a" font-weight="700">$line2</text>
  <text x="120" y="515" font-size="54" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#334155" font-weight="600">$line3</text>
  <rect x="120" y="610" width="720" height="160" rx="28" fill="rgba(15,23,42,0.06)"/>
  <text x="160" y="685" font-size="56" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#dc2626" font-weight="700">$price</text>
  <text x="160" y="744" font-size="32" font-family="Microsoft YaHei, PingFang SC, Arial" fill="#475569">$city · $quality · $kindText</text>
  <circle cx="740" cy="700" r="64" fill="rgba(15,23,42,0.08)"/>
  <circle cx="808" cy="700" r="32" fill="rgba(15,23,42,0.12)"/>
</svg>
"@
}

Ensure-Dir $demoRoot
Ensure-Dir $avatarDir
Ensure-Dir $productDir


$avatarPalette = @(
    @('#2563eb', '#7c3aed'),
    @('#db2777', '#f97316'),
    @('#0f766e', '#14b8a6'),
    @('#7c2d12', '#f59e0b'),
    @('#1d4ed8', '#60a5fa'),
    @('#166534', '#4ade80')
)
$users = @(
    [pscustomobject]@{ Id = 910001; Username = 'demo_cn_01'; Nickname = '云起旧物'; RealName = '林青'; Gender = 1; City = '杭州'; District = '西湖区'; Phone = '13900010001'; Email = 'demo_cn_01@demo.local'; Score = 146; CreateTime = '2025-03-12 10:15:00'; LastLoginTime = '2026-03-29 20:10:00'; LastLoginIp = '172.16.1.11' },
    [pscustomobject]@{ Id = 910002; Username = 'demo_cn_02'; Nickname = '南风书摊'; RealName = '周南'; Gender = 2; City = '南京'; District = '鼓楼区'; Phone = '13900010002'; Email = 'demo_cn_02@demo.local'; Score = 138; CreateTime = '2025-03-21 14:30:00'; LastLoginTime = '2026-03-28 19:05:00'; LastLoginIp = '172.16.1.12' },
    [pscustomobject]@{ Id = 910003; Username = 'demo_cn_03'; Nickname = '阿泽数码'; RealName = '陈泽宇'; Gender = 1; City = '广州'; District = '天河区'; Phone = '13900010003'; Email = 'demo_cn_03@demo.local'; Score = 142; CreateTime = '2025-04-05 09:20:00'; LastLoginTime = '2026-04-02 22:11:00'; LastLoginIp = '172.16.1.13' },
    [pscustomobject]@{ Id = 910004; Username = 'demo_cn_04'; Nickname = '木木生活'; RealName = '许木木'; Gender = 2; City = '深圳'; District = '南山区'; Phone = '13900010004'; Email = 'demo_cn_04@demo.local'; Score = 126; CreateTime = '2025-04-18 11:40:00'; LastLoginTime = '2026-04-01 18:08:00'; LastLoginIp = '172.16.1.14' },
    [pscustomobject]@{ Id = 910005; Username = 'demo_cn_05'; Nickname = '乐多同学'; RealName = '张乐'; Gender = 1; City = '成都'; District = '武侯区'; Phone = '13900010005'; Email = 'demo_cn_05@demo.local'; Score = 118; CreateTime = '2025-05-02 16:10:00'; LastLoginTime = '2026-03-31 21:16:00'; LastLoginIp = '172.16.1.15' },
    [pscustomobject]@{ Id = 910006; Username = 'demo_cn_06'; Nickname = '小满家'; RealName = '苏小满'; Gender = 2; City = '武汉'; District = '洪山区'; Phone = '13900010006'; Email = 'demo_cn_06@demo.local'; Score = 135; CreateTime = '2025-05-18 12:00:00'; LastLoginTime = '2026-04-02 12:25:00'; LastLoginIp = '172.16.1.16' },
    [pscustomobject]@{ Id = 910007; Username = 'demo_cn_07'; Nickname = '城北球友'; RealName = '赵启航'; Gender = 1; City = '西安'; District = '雁塔区'; Phone = '13900010007'; Email = 'demo_cn_07@demo.local'; Score = 96; CreateTime = '2025-06-04 08:50:00'; LastLoginTime = '2026-03-30 20:48:00'; LastLoginIp = '172.16.1.17' },
    [pscustomobject]@{ Id = 910008; Username = 'demo_cn_08'; Nickname = '阿乔护肤'; RealName = '乔安然'; Gender = 2; City = '长沙'; District = '岳麓区'; Phone = '13900010008'; Email = 'demo_cn_08@demo.local'; Score = 104; CreateTime = '2025-06-17 13:18:00'; LastLoginTime = '2026-04-03 22:40:00'; LastLoginIp = '172.16.1.18' },
    [pscustomobject]@{ Id = 910009; Username = 'demo_cn_09'; Nickname = '玖玖家电'; RealName = '李久'; Gender = 1; City = '苏州'; District = '工业园区'; Phone = '13900010009'; Email = 'demo_cn_09@demo.local'; Score = 144; CreateTime = '2025-06-28 10:12:00'; LastLoginTime = '2026-04-04 09:13:00'; LastLoginIp = '172.16.1.19' },
    [pscustomobject]@{ Id = 910010; Username = 'demo_cn_10'; Nickname = '青衫书屋'; RealName = '唐青'; Gender = 2; City = '天津'; District = '南开区'; Phone = '13900010010'; Email = 'demo_cn_10@demo.local'; Score = 111; CreateTime = '2025-07-03 17:42:00'; LastLoginTime = '2026-03-25 20:02:00'; LastLoginIp = '172.16.1.20' },
    [pscustomobject]@{ Id = 910011; Username = 'demo_cn_11'; Nickname = '芋圆同学'; RealName = '王芋圆'; Gender = 2; City = '重庆'; District = '渝中区'; Phone = '13900010011'; Email = 'demo_cn_11@demo.local'; Score = 88; CreateTime = '2025-07-19 14:20:00'; LastLoginTime = '2026-03-22 18:35:00'; LastLoginIp = '172.16.1.21' },
    [pscustomobject]@{ Id = 910012; Username = 'demo_cn_12'; Nickname = '石头杂货'; RealName = '石磊'; Gender = 1; City = '青岛'; District = '市北区'; Phone = '13900010012'; Email = 'demo_cn_12@demo.local'; Score = 102; CreateTime = '2025-08-01 09:10:00'; LastLoginTime = '2026-04-01 10:12:00'; LastLoginIp = '172.16.1.22' },
    [pscustomobject]@{ Id = 910013; Username = 'demo_cn_13'; Nickname = '阿岚出闲置'; RealName = '宋岚'; Gender = 2; City = '厦门'; District = '思明区'; Phone = '13900010013'; Email = 'demo_cn_13@demo.local'; Score = 147; CreateTime = '2025-08-14 11:55:00'; LastLoginTime = '2026-04-04 19:44:00'; LastLoginIp = '172.16.1.23' },
    [pscustomobject]@{ Id = 910014; Username = 'demo_cn_14'; Nickname = '小溪学姐'; RealName = '顾溪'; Gender = 2; City = '郑州'; District = '金水区'; Phone = '13900010014'; Email = 'demo_cn_14@demo.local'; Score = 128; CreateTime = '2025-08-27 15:40:00'; LastLoginTime = '2026-04-05 08:15:00'; LastLoginIp = '172.16.1.24' },
    [pscustomobject]@{ Id = 910015; Username = 'demo_cn_15'; Nickname = '安宁生活'; RealName = '何安宁'; Gender = 1; City = '合肥'; District = '蜀山区'; Phone = '13900010015'; Email = 'demo_cn_15@demo.local'; Score = 116; CreateTime = '2025-09-06 12:18:00'; LastLoginTime = '2026-03-27 23:00:00'; LastLoginIp = '172.16.1.25' },
    [pscustomobject]@{ Id = 910016; Username = 'demo_cn_16'; Nickname = '阿城数码'; RealName = '魏城'; Gender = 1; City = '佛山'; District = '南海区'; Phone = '13900010016'; Email = 'demo_cn_16@demo.local'; Score = 141; CreateTime = '2025-09-19 18:08:00'; LastLoginTime = '2026-04-03 17:36:00'; LastLoginIp = '172.16.1.26' },
    [pscustomobject]@{ Id = 910017; Username = 'demo_cn_17'; Nickname = '橘子球场'; RealName = '梁橘'; Gender = 2; City = '宁波'; District = '鄞州区'; Phone = '13900010017'; Email = 'demo_cn_17@demo.local'; Score = 93; CreateTime = '2025-10-03 09:36:00'; LastLoginTime = '2026-03-29 16:22:00'; LastLoginIp = '172.16.1.27' },
    [pscustomobject]@{ Id = 910018; Username = 'demo_cn_18'; Nickname = '玖玖美妆'; RealName = '邱玖'; Gender = 2; City = '福州'; District = '仓山区'; Phone = '13900010018'; Email = 'demo_cn_18@demo.local'; Score = 108; CreateTime = '2025-10-15 14:08:00'; LastLoginTime = '2026-03-26 15:41:00'; LastLoginIp = '172.16.1.28' },
    [pscustomobject]@{ Id = 910019; Username = 'demo_cn_19'; Nickname = '松果家居'; RealName = '沈果'; Gender = 1; City = '昆明'; District = '盘龙区'; Phone = '13900010019'; Email = 'demo_cn_19@demo.local'; Score = 132; CreateTime = '2025-10-28 11:30:00'; LastLoginTime = '2026-04-04 21:18:00'; LastLoginIp = '172.16.1.29' },
    [pscustomobject]@{ Id = 910020; Username = 'demo_cn_20'; Nickname = '老周相机'; RealName = '周闻'; Gender = 1; City = '南昌'; District = '红谷滩区'; Phone = '13900010020'; Email = 'demo_cn_20@demo.local'; Score = 145; CreateTime = '2025-11-05 17:55:00'; LastLoginTime = '2026-04-01 13:14:00'; LastLoginIp = '172.16.1.30' },
    [pscustomobject]@{ Id = 910021; Username = 'demo_cn_21'; Nickname = '汐汐书摊'; RealName = '夏汐'; Gender = 2; City = '济南'; District = '历下区'; Phone = '13900010021'; Email = 'demo_cn_21@demo.local'; Score = 107; CreateTime = '2025-11-20 10:42:00'; LastLoginTime = '2026-03-30 11:12:00'; LastLoginIp = '172.16.1.31' },
    [pscustomobject]@{ Id = 910022; Username = 'demo_cn_22'; Nickname = '午后耳机'; RealName = '孟午'; Gender = 1; City = '沈阳'; District = '和平区'; Phone = '13900010022'; Email = 'demo_cn_22@demo.local'; Score = 121; CreateTime = '2025-12-03 16:06:00'; LastLoginTime = '2026-04-02 08:55:00'; LastLoginIp = '172.16.1.32' },
    [pscustomobject]@{ Id = 910023; Username = 'demo_cn_23'; Nickname = '深蓝户外'; RealName = '高深蓝'; Gender = 1; City = '北京'; District = '朝阳区'; Phone = '13900010023'; Email = 'demo_cn_23@demo.local'; Score = 98; CreateTime = '2025-12-18 09:28:00'; LastLoginTime = '2026-04-05 09:02:00'; LastLoginIp = '172.16.1.33' },
    [pscustomobject]@{ Id = 910024; Username = 'demo_cn_24'; Nickname = '阿宁杂货'; RealName = '许宁'; Gender = 2; City = '上海'; District = '杨浦区'; Phone = '13900010024'; Email = 'demo_cn_24@demo.local'; Score = 134; CreateTime = '2026-01-08 12:12:00'; LastLoginTime = '2026-04-04 20:31:00'; LastLoginIp = '172.16.1.34' }
)

foreach ($index in 0..($users.Count - 1)) {
    $u = $users[$index]
    $u | Add-Member -NotePropertyName UserLevel -NotePropertyValue (Get-UserLevel $u.Score)
    $u | Add-Member -NotePropertyName AvatarUrl -NotePropertyValue ("/uploads/demo/avatar/$($u.Username).svg")
    $u | Add-Member -NotePropertyName PasswordHash -NotePropertyValue '$2a$10$PYV1s.0bhYTREwpRZKpJY.M/EbysMgO2XZYObMNTSKoLWXpQUrAMO'
    $pair = $avatarPalette[$index % $avatarPalette.Count]
    Save-Text (Join-Path $avatarDir "$($u.Username).svg") (New-AvatarSvg $u $pair[0] $pair[1])
}
$categories = @(
    [pscustomobject]@{ Id = 1; Name = '电子产品'; Color = '#6366f1'; Items = @(@{ Title = '宿舍投影仪闲置转让'; Original = 629; Price = 339; Quality = 3; TradeMode = 1; Note = '晚上看剧够用，亮度稳定' }, @{ Title = '蓝牙音箱九成新'; Original = 299; Price = 159; Quality = 3; TradeMode = 3; Note = '音质通透，宿舍搬家出' }, @{ Title = 'Type-C 扩展坞'; Original = 199; Price = 88; Quality = 2; TradeMode = 1; Note = '接口齐全，苹果电脑可用' }) },
    [pscustomobject]@{ Id = 2; Name = '书籍教材'; Color = '#2563eb'; Items = @(@{ Title = '考研英语真题套装'; Original = 168; Price = 79; Quality = 3; TradeMode = 3; Note = '笔记不多，适合二轮刷题' }, @{ Title = '高等数学教材三件套'; Original = 136; Price = 66; Quality = 4; TradeMode = 2; Note = '有少量划线，内容完整' }, @{ Title = '计算机网络课程书'; Original = 89; Price = 39; Quality = 3; TradeMode = 1; Note = '考试结束后低价出' }) },
    [pscustomobject]@{ Id = 3; Name = '生活用品'; Color = '#14b8a6'; Items = @(@{ Title = '宿舍收纳箱一组'; Original = 118; Price = 56; Quality = 3; TradeMode = 2; Note = '搬宿舍带不走，两个一起出' }, @{ Title = '保温饭盒加餐具'; Original = 129; Price = 62; Quality = 2; TradeMode = 3; Note = '几乎没用过，适合带饭' }, @{ Title = '小夜灯和桌面风扇'; Original = 149; Price = 69; Quality = 3; TradeMode = 2; Note = '宿舍实用组合，静音风扇' }) },
    [pscustomobject]@{ Id = 4; Name = '服装鞋包'; Color = '#ec4899'; Items = @(@{ Title = '春秋通勤双肩包'; Original = 239; Price = 118; Quality = 3; TradeMode = 3; Note = '容量大，电脑隔层完好' }, @{ Title = '运动板鞋 39 码'; Original = 299; Price = 99; Quality = 4; TradeMode = 2; Note = '鞋底磨损轻，清洗过' }, @{ Title = '羊绒围巾低价转'; Original = 188; Price = 72; Quality = 2; TradeMode = 1; Note = '颜色温柔，几乎没戴' }) },
    [pscustomobject]@{ Id = 5; Name = '运动户外'; Color = '#16a34a'; Items = @(@{ Title = '迪卡侬瑜伽垫'; Original = 99; Price = 45; Quality = 3; TradeMode = 2; Note = '厚度合适，居家健身用' }, @{ Title = '羽毛球拍双拍套装'; Original = 238; Price = 128; Quality = 3; TradeMode = 3; Note = '含拍包和球，适合新手' }, @{ Title = '露营折叠椅'; Original = 159; Price = 88; Quality = 2; TradeMode = 2; Note = '只用过两次，稳固好收纳' }) },
    [pscustomobject]@{ Id = 6; Name = '美妆护肤'; Color = '#f97316'; Items = @(@{ Title = '理肤泉保湿套装'; Original = 268; Price = 132; Quality = 2; TradeMode = 1; Note = '囤货太多，日期新鲜' }, @{ Title = '国货彩妆组合'; Original = 188; Price = 86; Quality = 2; TradeMode = 1; Note = '色号日常，未拆封居多' }, @{ Title = '香水小样礼盒'; Original = 159; Price = 73; Quality = 2; TradeMode = 1; Note = '味道太多用不完' }) },
    [pscustomobject]@{ Id = 7; Name = '家居家电'; Color = '#0f766e'; Items = @(@{ Title = '宿舍小冰箱'; Original = 599; Price = 298; Quality = 4; TradeMode = 2; Note = '制冷正常，毕业自提优先' }, @{ Title = '电热水壶'; Original = 129; Price = 49; Quality = 3; TradeMode = 2; Note = '加热快，内部干净' }, @{ Title = '桌面台灯'; Original = 159; Price = 68; Quality = 2; TradeMode = 3; Note = '三挡亮度，学习很方便' }) },
    [pscustomobject]@{ Id = 8; Name = '其他'; Color = '#64748b'; Items = @(@{ Title = '动漫手办展示架'; Original = 118; Price = 53; Quality = 3; TradeMode = 2; Note = '亚克力板完整，无裂痕' }, @{ Title = '手账材料大礼包'; Original = 168; Price = 76; Quality = 2; TradeMode = 1; Note = '贴纸和胶带很多，适合新手' }, @{ Title = '乐高散件整理盒'; Original = 139; Price = 64; Quality = 3; TradeMode = 2; Note = '分区好用，也适合收纳文具' }) },
    [pscustomobject]@{ Id = 9; Name = '手机'; Color = '#7c3aed'; Items = @(@{ Title = 'iPhone 13 128G 粉色'; Original = 5199; Price = 2699; Quality = 3; TradeMode = 3; Note = '屏幕无维修，电池健康尚可' }, @{ Title = '小米 13 标准版'; Original = 3999; Price = 2280; Quality = 2; TradeMode = 3; Note = '成色很好，附原装充电器' }, @{ Title = '荣耀 Magic5 青色'; Original = 4299; Price = 2399; Quality = 3; TradeMode = 3; Note = '拍照好用，备用机出' }) },
    [pscustomobject]@{ Id = 10; Name = '平板电脑'; Color = '#3b82f6'; Items = @(@{ Title = 'iPad 9 64G Wi-Fi'; Original = 2599; Price = 1688; Quality = 3; TradeMode = 3; Note = '看网课够用，带保护壳' }, @{ Title = '小新 Pad Pro'; Original = 2299; Price = 1299; Quality = 3; TradeMode = 3; Note = '屏幕显示正常，适合追剧' }, @{ Title = '华为 MatePad 11'; Original = 2699; Price = 1499; Quality = 2; TradeMode = 3; Note = '含手写笔，记笔记方便' }) },
    [pscustomobject]@{ Id = 11; Name = '笔记本电脑'; Color = '#1d4ed8'; Items = @(@{ Title = '联想小新 Air14'; Original = 5299; Price = 2899; Quality = 3; TradeMode = 3; Note = '办公学习都能胜任' }, @{ Title = 'MacBook Air M1'; Original = 7999; Price = 4688; Quality = 3; TradeMode = 3; Note = '续航长，日常无暗病' }, @{ Title = '机械革命游戏本'; Original = 6499; Price = 3499; Quality = 4; TradeMode = 2; Note = '风扇声音正常，宿舍自提' }) },
    [pscustomobject]@{ Id = 12; Name = '耳机音箱'; Color = '#0ea5e9'; Items = @(@{ Title = 'AirPods Pro 二代'; Original = 1899; Price = 1099; Quality = 3; TradeMode = 3; Note = '降噪正常，带保护套' }, @{ Title = '索尼 WH-1000XM4'; Original = 2499; Price = 1380; Quality = 3; TradeMode = 1; Note = '头梁完好，通勤神器' }, @{ Title = 'JBL 便携音箱'; Original = 699; Price = 359; Quality = 2; TradeMode = 3; Note = '户外露营用过两次' }) },
    [pscustomobject]@{ Id = 13; Name = '相机摄影'; Color = '#334155'; Items = @(@{ Title = '佳能 M50 套机'; Original = 4199; Price = 2380; Quality = 4; TradeMode = 3; Note = '快门数不高，日常记录够用' }, @{ Title = '富士拍立得 mini'; Original = 699; Price = 368; Quality = 3; TradeMode = 3; Note = '外观可爱，送相纸夹' }, @{ Title = '手机稳定器云台'; Original = 529; Price = 218; Quality = 2; TradeMode = 1; Note = '拍 vlog 很稳，功能正常' }) },
    [pscustomobject]@{ Id = 14; Name = '其他数码'; Color = '#475569'; Items = @(@{ Title = '罗技 MX Master 鼠标'; Original = 699; Price = 328; Quality = 3; TradeMode = 1; Note = '手感很好，办公利器' }, @{ Title = '小米手环 8'; Original = 249; Price = 119; Quality = 2; TradeMode = 1; Note = '佩戴轻便，表带较新' }, @{ Title = '显示器支架'; Original = 189; Price = 82; Quality = 3; TradeMode = 2; Note = '承重稳，宿舍桌面适配' }) },
    [pscustomobject]@{ Id = 15; Name = '教材课本'; Color = '#1e40af'; Items = @(@{ Title = '大学物理上下册'; Original = 98; Price = 42; Quality = 4; TradeMode = 1; Note = '课后题都在，适合备考' }, @{ Title = '线性代数教材'; Original = 45; Price = 18; Quality = 4; TradeMode = 1; Note = '有轻微勾画，不影响阅读' }, @{ Title = '英语专业综合教程'; Original = 136; Price = 58; Quality = 3; TradeMode = 3; Note = '配套习题册一起出' }) },
    [pscustomobject]@{ Id = 16; Name = '考试辅导'; Color = '#2563eb'; Items = @(@{ Title = '公务员行测刷题册'; Original = 188; Price = 86; Quality = 3; TradeMode = 1; Note = '题量多，笔记清晰' }, @{ Title = '教师资格证笔记'; Original = 99; Price = 39; Quality = 3; TradeMode = 1; Note = '考完顺利上岸，低价转' }, @{ Title = '法考客观题资料'; Original = 228; Price = 108; Quality = 3; TradeMode = 1; Note = '真题和错题册都有' }) },
    [pscustomobject]@{ Id = 17; Name = '文学小说'; Color = '#a21caf'; Items = @(@{ Title = '余华作品合集'; Original = 158; Price = 79; Quality = 2; TradeMode = 1; Note = '封面整洁，几乎全新' }, @{ Title = '东野圭吾三册'; Original = 126; Price = 56; Quality = 3; TradeMode = 1; Note = '适合通勤阅读' }, @{ Title = '豆瓣高分小说箱'; Original = 218; Price = 108; Quality = 3; TradeMode = 2; Note = '打包带走更划算' }) },
    [pscustomobject]@{ Id = 18; Name = '专业书籍'; Color = '#0f766e'; Items = @(@{ Title = '数据结构与算法导论'; Original = 128; Price = 68; Quality = 3; TradeMode = 1; Note = '考前整理版，附书签' }, @{ Title = '民法学教材'; Original = 89; Price = 39; Quality = 3; TradeMode = 1; Note = '内容完整，法学生可用' }, @{ Title = '建筑制图参考书'; Original = 118; Price = 52; Quality = 4; TradeMode = 2; Note = '有少量铅笔痕迹' }) },
    [pscustomobject]@{ Id = 19; Name = '其他书籍'; Color = '#f59e0b'; Items = @(@{ Title = '旅行摄影画册'; Original = 96; Price = 48; Quality = 2; TradeMode = 1; Note = '适合做桌面陈列' }, @{ Title = '宝宝绘本一套'; Original = 168; Price = 82; Quality = 3; TradeMode = 2; Note = '纸张完整，适合亲子阅读' }, @{ Title = '心理学入门读物'; Original = 99; Price = 45; Quality = 2; TradeMode = 1; Note = '通俗易读，入门友好' }) }
)

$products = @()
$productImages = @()
$productId = 930001
$imageId = 940001
$productIndex = 0

foreach ($category in $categories) {
    foreach ($item in $category.Items) {
        $seller = $users[($productIndex * 3 + $category.Id) % $users.Count]
        $status = if ($productIndex -lt 12) { 3 } elseif ($productIndex -lt 18) { 2 } else { 1 }
        $created = (Get-Date '2025-09-01 09:00:00').AddDays($productIndex * 3).AddMinutes($category.Id * 11)
        $title = $item.Title
        $qualityText = Get-QualityText $item.Quality
        $tradeModeText = Get-TradeModeText $item.TradeMode
        $description = "$($item.Note)。$qualityText，支持$tradeModeText。"
        $product = [pscustomobject]@{
            Id = $productId; UserId = $seller.Id; CategoryId = $category.Id; CategoryName = $category.Name; Title = $title; Description = $description;
            OriginalPrice = [decimal]$item.Original; Price = [decimal]$item.Price; Quality = $item.Quality; QualityText = $qualityText;
            Location = "$($seller.City)$($seller.District)"; TradeMode = $item.TradeMode; TradeModeText = $tradeModeText;
            ViewCount = 18 + ($productIndex * 7 % 90); FavoriteCount = 0; ProductStatus = $status; AuditStatus = 1;
            AuditRemark = '审核通过'; AuditTime = $created.AddHours(2).ToString('yyyy-MM-dd HH:mm:ss'); AuditUserId = 1;
            CreateTime = $created.ToString('yyyy-MM-dd HH:mm:ss'); UpdateTime = $created.AddHours(6).ToString('yyyy-MM-dd HH:mm:ss'); Deleted = 0;
            CoverUrl = "/uploads/demo/product/p$productId-cover.svg"; DetailUrl = "/uploads/demo/product/p$productId-detail.svg"; ExtraUrl = "/uploads/demo/product/p$productId-extra.svg"
        }
        Assert-NoDemoCopy $product.Title '标题' $product.Id
        Assert-NoDemoCopy $product.Description '描述' $product.Id
        $products += $product
        Save-Text (Join-Path $productDir "p$productId-cover.svg") (New-ProductSvg $product '封面图' $category.Color)
        Save-Text (Join-Path $productDir "p$productId-detail.svg") (New-ProductSvg $product '细节图' '#e2e8f0')
        if ($productIndex -lt 18) { Save-Text (Join-Path $productDir "p$productId-extra.svg") (New-ProductSvg $product '局部图' '#dbeafe') }
        $productImages += [pscustomobject]@{ Id = $imageId; ProductId = $productId; ImageUrl = $product.CoverUrl; IsCover = 1; SortOrder = 1; CreateTime = $product.CreateTime }; $imageId++
        $productImages += [pscustomobject]@{ Id = $imageId; ProductId = $productId; ImageUrl = $product.DetailUrl; IsCover = 0; SortOrder = 2; CreateTime = $product.CreateTime }; $imageId++
        if ($productIndex -lt 18) { $productImages += [pscustomobject]@{ Id = $imageId; ProductId = $productId; ImageUrl = $product.ExtraUrl; IsCover = 0; SortOrder = 3; CreateTime = $product.CreateTime }; $imageId++ }
        $productId++; $productIndex++
    }
}

$addresses = @()
$addressId = 920001
foreach ($user in $users) {
    $addresses += [pscustomobject]@{ Id = $addressId; UserId = $user.Id; ReceiverName = $user.RealName; ReceiverPhone = $user.Phone; Province = $user.City; City = $user.City; District = $user.District; DetailAddress = "演示路$([int]($addressId % 1000))号 $($user.District) 青年公寓"; IsDefault = 1; CreateTime = $user.CreateTime; UpdateTime = $user.LastLoginTime; Deleted = 0 }
    $addressId++
}
$messages = @()
$messageId = 950001
for ($i = 18; $i -lt 30; $i++) {
    $product = $products[$i]
    $buyer = $users[($i + 5) % $users.Count]
    if ($buyer.Id -eq $product.UserId) { $buyer = $users[($i + 6) % $users.Count] }
    $seller = $users | Where-Object Id -eq $product.UserId | Select-Object -First 1
    $askTime = (Get-Date $product.CreateTime).AddDays(2).AddHours(1)
    $replyTime = $askTime.AddHours(3)
    $topId = $messageId
    $messages += [pscustomobject]@{ Id = $topId; ProductId = $product.Id; UserId = $buyer.Id; ParentId = 0; ReplyUserId = $null; Content = "这件$($product.Title.Replace('【演示】',''))还在吗？$($product.Location)可以面交吗？"; Status = 1; CreateTime = $askTime.ToString('yyyy-MM-dd HH:mm:ss'); Deleted = 0 }
    $messageId++
    $messages += [pscustomobject]@{ Id = $messageId; ProductId = $product.Id; UserId = $seller.Id; ParentId = $topId; ReplyUserId = $buyer.Id; Content = '还在的，可以正常联系。时间方便的话今晚或周末都能约。'; Status = 1; CreateTime = $replyTime.ToString('yyyy-MM-dd HH:mm:ss'); Deleted = 0 }
    $messageId++
}

$orders = @()
$reviews = @()
$chatMessages = @()
$orderStatusPlan = @(3, 3, 3, 3, 3, 3, 3, 3, 1, 2, 0, 3)
$orderId = 960001
$reviewId = 970001
$chatId = 995001
for ($i = 0; $i -lt 12; $i++) {
    $product = $products[$i]
    $status = $orderStatusPlan[$i]
    $seller = $users | Where-Object Id -eq $product.UserId | Select-Object -First 1
    $buyer = $users[($i * 2 + 9) % $users.Count]
    if ($buyer.Id -eq $seller.Id) { $buyer = $users[($i * 2 + 10) % $users.Count] }
    $address = $addresses | Where-Object UserId -eq $buyer.Id | Select-Object -First 1
    $createTime = (Get-Date $product.CreateTime).AddDays(7 + $i)
    $payTime = $null; $shipTime = $null; $receiveTime = $null
    if ($status -ge 1) { $payTime = $createTime.AddHours(1) }
    if ($status -ge 2) { $shipTime = $createTime.AddDays(1) }
    if ($status -eq 3) { $receiveTime = $createTime.AddDays(4) }
    $orders += [pscustomobject]@{ Id = $orderId; OrderNo = ('DEMO-CN-20260405-{0:d4}' -f ($i + 1)); ProductId = $product.Id; SellerId = $seller.Id; BuyerId = $buyer.Id; AddressId = $address.Id; Price = $product.Price; TradeMode = $product.TradeMode; OrderStatus = $status; PayTime = $(if ($payTime) { $payTime.ToString('yyyy-MM-dd HH:mm:ss') } else { $null }); ShipTime = $(if ($shipTime) { $shipTime.ToString('yyyy-MM-dd HH:mm:ss') } else { $null }); ReceiveTime = $(if ($receiveTime) { $receiveTime.ToString('yyyy-MM-dd HH:mm:ss') } else { $null }); CancelTime = $null; CancelReason = $null; Remark = '中文演示订单，请勿用于训练'; CreateTime = $createTime.ToString('yyyy-MM-dd HH:mm:ss'); UpdateTime = $(if ($receiveTime) { $receiveTime.AddHours(6).ToString('yyyy-MM-dd HH:mm:ss') } elseif ($shipTime) { $shipTime.AddHours(3).ToString('yyyy-MM-dd HH:mm:ss') } elseif ($payTime) { $payTime.AddHours(2).ToString('yyyy-MM-dd HH:mm:ss') } else { $createTime.AddHours(1).ToString('yyyy-MM-dd HH:mm:ss') }); Deleted = 0 }
    $chatBase = $createTime.AddHours(-20)
    $chatMessages += [pscustomobject]@{ Id = $chatId; SenderId = $buyer.Id; ReceiverId = $seller.Id; ProductId = $product.Id; Content = "你好，这个$($product.Title.Replace('【演示】',''))还能小刀一点吗？"; IsRead = 1; CreateTime = $chatBase.ToString('yyyy-MM-dd HH:mm:ss') }; $chatId++
    $chatMessages += [pscustomobject]@{ Id = $chatId; SenderId = $seller.Id; ReceiverId = $buyer.Id; ProductId = $product.Id; Content = '可以小幅让一点，诚心要的话还能再聊。'; IsRead = 1; CreateTime = $chatBase.AddMinutes(18).ToString('yyyy-MM-dd HH:mm:ss') }; $chatId++
    $chatMessages += [pscustomobject]@{ Id = $chatId; SenderId = $buyer.Id; ReceiverId = $seller.Id; ProductId = $product.Id; Content = '那我直接拍下，收货地址已经填好了。'; IsRead = 1; CreateTime = $chatBase.AddMinutes(31).ToString('yyyy-MM-dd HH:mm:ss') }; $chatId++
    $chatMessages += [pscustomobject]@{ Id = $chatId; SenderId = $seller.Id; ReceiverId = $buyer.Id; ProductId = $product.Id; Content = '好的，看到订单我会尽快处理。'; IsRead = $(if ($status -eq 0) { 0 } else { 1 }); CreateTime = $chatBase.AddMinutes(46).ToString('yyyy-MM-dd HH:mm:ss') }; $chatId++
    if ($status -eq 3) {
        $reviewTime = (Get-Date $receiveTime).AddHours(8)
        $reviews += [pscustomobject]@{ Id = $reviewId; OrderId = $orderId; ProductId = $product.Id; FromUserId = $buyer.Id; ToUserId = $seller.Id; Type = 1; Rating = 5; Content = '卖家回复及时，描述一致，收货体验很好。'; IsAnonymous = 0; Status = 1; CreateTime = $reviewTime.ToString('yyyy-MM-dd HH:mm:ss'); Deleted = 0 }; $reviewId++
        $reviews += [pscustomobject]@{ Id = $reviewId; OrderId = $orderId; ProductId = $product.Id; FromUserId = $seller.Id; ToUserId = $buyer.Id; Type = 2; Rating = 5; Content = '买家沟通顺畅，付款和确认都很及时。'; IsAnonymous = 0; Status = 1; CreateTime = $reviewTime.AddHours(2).ToString('yyyy-MM-dd HH:mm:ss'); Deleted = 0 }; $reviewId++
    }
    $orderId++
}

for ($i = 20; $i -lt 24; $i++) {
    $product = $products[$i]
    $seller = $users | Where-Object Id -eq $product.UserId | Select-Object -First 1
    $buyer = $users[($i + 7) % $users.Count]
    if ($buyer.Id -eq $seller.Id) { $buyer = $users[($i + 8) % $users.Count] }
    $base = (Get-Date $product.CreateTime).AddDays(4).AddHours(10)
    $chatMessages += [pscustomobject]@{ Id = $chatId; SenderId = $buyer.Id; ReceiverId = $seller.Id; ProductId = $product.Id; Content = '请问这件支持当面验货吗？'; IsRead = 1; CreateTime = $base.ToString('yyyy-MM-dd HH:mm:ss') }; $chatId++
    $chatMessages += [pscustomobject]@{ Id = $chatId; SenderId = $seller.Id; ReceiverId = $buyer.Id; ProductId = $product.Id; Content = '支持，方便的话可以约在地铁口见面。'; IsRead = 0; CreateTime = $base.AddMinutes(12).ToString('yyyy-MM-dd HH:mm:ss') }; $chatId++
}

$favorites = @()
$favoriteId = 980001
$seenFavorites = New-Object System.Collections.Generic.HashSet[string]
for ($i = 0; $i -lt 36; $i++) {
    $user = $users[($i + 3) % $users.Count]
    $product = $products[($i * 5 + 11) % $products.Count]
    if ($product.UserId -eq $user.Id) { $product = $products[($i * 5 + 12) % $products.Count] }
    $key = "$($user.Id)-$($product.Id)"
    if ($seenFavorites.Add($key)) {
        $favorites += [pscustomobject]@{ Id = $favoriteId; UserId = $user.Id; ProductId = $product.Id; CreateTime = (Get-Date $product.CreateTime).AddDays(2 + ($i % 4)).ToString('yyyy-MM-dd HH:mm:ss') }
        $favoriteId++
    }
}

$reports = @(
    [pscustomobject]@{ Id = 990001; ReporterId = 910011; TargetType = 1; TargetId = 930020; ReasonType = 1; ReasonDetail = '封面文案有些模糊，管理员可用于演示举报处理流程。'; EvidenceUrls = '/uploads/demo/product/p930020-cover.svg'; HandleStatus = 2; HandleResult = '已核实为演示商品，无需下架，仅记录。'; HandleUserId = 1; HandleTime = '2026-03-08 10:30:00'; CreateTime = '2026-03-08 09:50:00'; Deleted = 0 },
    [pscustomobject]@{ Id = 990002; ReporterId = 910007; TargetType = 1; TargetId = 930034; ReasonType = 4; ReasonDetail = '想测试商品举报列表展示，所以补一条商品维度举报。'; EvidenceUrls = '/uploads/demo/product/p930034-cover.svg'; HandleStatus = 0; HandleResult = $null; HandleUserId = $null; HandleTime = $null; CreateTime = '2026-03-11 15:10:00'; Deleted = 0 },
    [pscustomobject]@{ Id = 990003; ReporterId = 910004; TargetType = 2; TargetId = 910023; ReasonType = 3; ReasonDetail = '用户主页演示中补充一条针对用户的举报记录。'; EvidenceUrls = '/uploads/demo/avatar/demo_cn_23.svg'; HandleStatus = 3; HandleResult = '已驳回，内容仅为演示数据。'; HandleUserId = 1; HandleTime = '2026-03-14 16:20:00'; CreateTime = '2026-03-14 10:22:00'; Deleted = 0 },
    [pscustomobject]@{ Id = 990004; ReporterId = 910018; TargetType = 2; TargetId = 910012; ReasonType = 5; ReasonDetail = '后台用户举报筛选联调样例。'; EvidenceUrls = '/uploads/demo/avatar/demo_cn_12.svg'; HandleStatus = 1; HandleResult = '处理中'; HandleUserId = 1; HandleTime = '2026-03-18 11:00:00'; CreateTime = '2026-03-18 09:40:00'; Deleted = 0 },
    [pscustomobject]@{ Id = 990005; ReporterId = 910002; TargetType = 3; TargetId = 950003; ReasonType = 4; ReasonDetail = '留言区演示举报，目标是商品留言。'; EvidenceUrls = $null; HandleStatus = 2; HandleResult = '留言语气正常，仅用于测试。'; HandleUserId = 1; HandleTime = '2026-03-20 14:10:00'; CreateTime = '2026-03-20 13:45:00'; Deleted = 0 },
    [pscustomobject]@{ Id = 990006; ReporterId = 910014; TargetType = 3; TargetId = 950009; ReasonType = 5; ReasonDetail = '补充一条待处理留言举报，方便后台分页演示。'; EvidenceUrls = $null; HandleStatus = 0; HandleResult = $null; HandleUserId = $null; HandleTime = $null; CreateTime = '2026-03-25 19:08:00'; Deleted = 0 }
)

$notices = @(
    [pscustomobject]@{ Id = 996001; Title = '【演示】春季校园闲置市集开放'; Content = '本公告仅用于首页和通知页联调展示，帮助前端验证中文排版、时间线和状态样式。'; Type = 1; TargetUserId = $null; SenderId = 1; IsRead = 0; Status = 1; CreateTime = '2026-03-01 09:00:00'; UpdateTime = '2026-03-01 09:00:00'; Deleted = 0 },
    [pscustomobject]@{ Id = 996002; Title = '【演示】下单后请尽快完成支付'; Content = '这条通知用于订单页和消息角标联调，不会被接入任何 AI 训练或样本导出流程。'; Type = 2; TargetUserId = 910001; SenderId = 1; IsRead = 0; Status = 1; CreateTime = '2026-03-12 10:00:00'; UpdateTime = '2026-03-12 10:00:00'; Deleted = 0 },
    [pscustomobject]@{ Id = 996003; Title = '【演示】商品举报后台已更新'; Content = '用于管理员后台和站内消息展示，内容仅为系统演示假数据。'; Type = 1; TargetUserId = $null; SenderId = 1; IsRead = 0; Status = 1; CreateTime = '2026-03-20 16:30:00'; UpdateTime = '2026-03-20 16:30:00'; Deleted = 0 }
)
$sql = New-Object System.Collections.Generic.List[string]
$sql.Add('-- ===================================================================')
$sql.Add('-- 中文演示业务数据种子脚本')
$sql.Add('-- 仅用于前端展示、页面联调、系统演示')
$sql.Add('-- 严禁接入 AI 模型训练、训练样本导出或模型文件')
$sql.Add('-- ===================================================================')
$sql.Add('SET NAMES utf8mb4;')
$sql.Add('START TRANSACTION;')
$sql.Add('')
$sql.Add('-- 清理旧的中文演示数据')
$sql.Add('DELETE FROM notice WHERE id BETWEEN 996001 AND 996999 OR title LIKE ''【演示】%'';')
$sql.Add('DELETE FROM report WHERE id BETWEEN 990001 AND 990999;')
$sql.Add('DELETE FROM favorite WHERE id BETWEEN 980001 AND 980999;')
$sql.Add('DELETE FROM review WHERE id BETWEEN 970001 AND 970999 OR order_id BETWEEN 960001 AND 960999;')
$sql.Add('DELETE FROM order_info WHERE id BETWEEN 960001 AND 960999 OR order_no LIKE ''DEMO-CN-%'';')
$sql.Add('DELETE FROM chat_message WHERE id BETWEEN 995001 AND 995999 OR sender_id BETWEEN 910001 AND 910099 OR receiver_id BETWEEN 910001 AND 910099;')
$sql.Add('DELETE FROM message WHERE id BETWEEN 950001 AND 950999 OR product_id BETWEEN 930001 AND 930999;')
$sql.Add('DELETE FROM product_image WHERE id BETWEEN 940001 AND 949999 OR product_id BETWEEN 930001 AND 930999;')
$sql.Add('DELETE FROM product WHERE id BETWEEN 930001 AND 930999 OR title LIKE ''【演示】%'';')
$sql.Add('DELETE FROM user_address WHERE id BETWEEN 920001 AND 920999 OR user_id BETWEEN 910001 AND 910099;')
$sql.Add('DELETE FROM user WHERE id BETWEEN 910001 AND 910099 OR username LIKE ''demo_cn_%'';')
$sql.Add('')
$sql.Add('INSERT INTO `user` (`id`,`username`,`password`,`nickname`,`avatar`,`phone`,`email`,`gender`,`real_name`,`id_card`,`credit_score`,`user_level`,`status`,`role`,`last_login_time`,`last_login_ip`,`create_time`,`update_time`,`deleted`) VALUES')
$sql.Add(($users | ForEach-Object {
    $idCard = ('53010119881212{0:d4}' -f ($_.Id - 910000))
    "  ({0},{1},{2},{3},{4},{5},{6},{7},{8},{9},{10},{11},1,0,{12},{13},{14},{15},0)" -f $_.Id, (Q $_.Username), (Q $_.PasswordHash), (Q $_.Nickname), (Q $_.AvatarUrl), (Q $_.Phone), (Q $_.Email), $_.Gender, (Q $_.RealName), (Q $idCard), $_.Score, $_.UserLevel, (Q $_.LastLoginTime), (Q $_.LastLoginIp), (Q $_.CreateTime), (Q $_.LastLoginTime)
}) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `user_address` (`id`,`user_id`,`receiver_name`,`receiver_phone`,`province`,`city`,`district`,`detail_address`,`is_default`,`create_time`,`update_time`,`deleted`) VALUES')
$sql.Add(($addresses | ForEach-Object { "  ({0},{1},{2},{3},{4},{5},{6},{7},{8},{9},{10},0)" -f $_.Id, $_.UserId, (Q $_.ReceiverName), (Q $_.ReceiverPhone), (Q $_.Province), (Q $_.City), (Q $_.District), (Q $_.DetailAddress), $_.IsDefault, (Q $_.CreateTime), (Q $_.UpdateTime) }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `product` (`id`,`user_id`,`category_id`,`title`,`description`,`original_price`,`price`,`quality`,`location`,`trade_mode`,`view_count`,`favorite_count`,`product_status`,`audit_status`,`audit_remark`,`audit_time`,`audit_user_id`,`create_time`,`update_time`,`deleted`) VALUES')
$sql.Add(($products | ForEach-Object { "  ({0},{1},{2},{3},{4},{5},{6},{7},{8},{9},{10},0,{11},1,{12},{13},1,{14},{15},0)" -f $_.Id, $_.UserId, $_.CategoryId, (Q $_.Title), (Q $_.Description), $_.OriginalPrice.ToString([System.Globalization.CultureInfo]::InvariantCulture), $_.Price.ToString([System.Globalization.CultureInfo]::InvariantCulture), $_.Quality, (Q $_.Location), $_.TradeMode, $_.ViewCount, $_.ProductStatus, (Q $_.AuditRemark), (Q $_.AuditTime), (Q $_.CreateTime), (Q $_.UpdateTime) }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `product_image` (`id`,`product_id`,`image_url`,`is_cover`,`sort_order`,`create_time`) VALUES')
$sql.Add(($productImages | ForEach-Object { "  ({0},{1},{2},{3},{4},{5})" -f $_.Id, $_.ProductId, (Q $_.ImageUrl), $_.IsCover, $_.SortOrder, (Q $_.CreateTime) }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `message` (`id`,`product_id`,`user_id`,`parent_id`,`reply_user_id`,`content`,`status`,`create_time`,`deleted`) VALUES')
$sql.Add(($messages | ForEach-Object { "  ({0},{1},{2},{3},{4},{5},{6},{7},{8})" -f $_.Id, $_.ProductId, $_.UserId, $_.ParentId, (Q $_.ReplyUserId), (Q $_.Content), $_.Status, (Q $_.CreateTime), $_.Deleted }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `chat_message` (`id`,`sender_id`,`receiver_id`,`product_id`,`content`,`is_read`,`create_time`) VALUES')
$sql.Add(($chatMessages | ForEach-Object { "  ({0},{1},{2},{3},{4},{5},{6})" -f $_.Id, $_.SenderId, $_.ReceiverId, $_.ProductId, (Q $_.Content), $_.IsRead, (Q $_.CreateTime) }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `order_info` (`id`,`order_no`,`product_id`,`seller_id`,`buyer_id`,`address_id`,`price`,`trade_mode`,`order_status`,`pay_time`,`ship_time`,`receive_time`,`cancel_time`,`cancel_reason`,`remark`,`create_time`,`update_time`,`deleted`) VALUES')
$sql.Add(($orders | ForEach-Object { "  ({0},{1},{2},{3},{4},{5},{6},{7},{8},{9},{10},{11},{12},{13},{14},{15},{16},0)" -f $_.Id, (Q $_.OrderNo), $_.ProductId, $_.SellerId, $_.BuyerId, $_.AddressId, $_.Price.ToString([System.Globalization.CultureInfo]::InvariantCulture), $_.TradeMode, $_.OrderStatus, (Q $_.PayTime), (Q $_.ShipTime), (Q $_.ReceiveTime), (Q $_.CancelTime), (Q $_.CancelReason), (Q $_.Remark), (Q $_.CreateTime), (Q $_.UpdateTime) }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `review` (`id`,`order_id`,`product_id`,`from_user_id`,`to_user_id`,`type`,`rating`,`content`,`is_anonymous`,`status`,`create_time`,`deleted`) VALUES')
$sql.Add(($reviews | ForEach-Object { "  ({0},{1},{2},{3},{4},{5},{6},{7},{8},{9},{10},{11})" -f $_.Id, $_.OrderId, $_.ProductId, $_.FromUserId, $_.ToUserId, $_.Type, $_.Rating, (Q $_.Content), $_.IsAnonymous, $_.Status, (Q $_.CreateTime), $_.Deleted }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `favorite` (`id`,`user_id`,`product_id`,`create_time`) VALUES')
$sql.Add(($favorites | ForEach-Object { "  ({0},{1},{2},{3})" -f $_.Id, $_.UserId, $_.ProductId, (Q $_.CreateTime) }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('UPDATE `product` p LEFT JOIN (SELECT product_id, COUNT(*) AS cnt FROM favorite WHERE id BETWEEN 980001 AND 980999 GROUP BY product_id) f ON f.product_id = p.id SET p.favorite_count = IFNULL(f.cnt, 0) WHERE p.id BETWEEN 930001 AND 930999;')
$sql.Add('')
$sql.Add('INSERT INTO `report` (`id`,`reporter_id`,`target_type`,`target_id`,`reason_type`,`reason_detail`,`evidence_urls`,`handle_status`,`handle_result`,`handle_user_id`,`handle_time`,`create_time`,`deleted`) VALUES')
$sql.Add(($reports | ForEach-Object { "  ({0},{1},{2},{3},{4},{5},{6},{7},{8},{9},{10},{11},{12})" -f $_.Id, $_.ReporterId, $_.TargetType, $_.TargetId, $_.ReasonType, (Q $_.ReasonDetail), (Q $_.EvidenceUrls), $_.HandleStatus, (Q $_.HandleResult), (Q $_.HandleUserId), (Q $_.HandleTime), (Q $_.CreateTime), $_.Deleted }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('INSERT INTO `notice` (`id`,`title`,`content`,`type`,`target_user_id`,`sender_id`,`is_read`,`status`,`create_time`,`update_time`,`deleted`) VALUES')
$sql.Add(($notices | ForEach-Object { "  ({0},{1},{2},{3},{4},{5},{6},{7},{8},{9},{10})" -f $_.Id, (Q $_.Title), (Q $_.Content), $_.Type, (Q $_.TargetUserId), (Q $_.SenderId), $_.IsRead, $_.Status, (Q $_.CreateTime), (Q $_.UpdateTime), $_.Deleted }) -join ",`n")
$sql.Add(';')
$sql.Add('')
$sql.Add('COMMIT;')
Save-Text $sqlPath ($sql -join "`r`n")
Write-Host "Generated demo SQL: $sqlPath"
Write-Host "Users: $($users.Count)"
Write-Host "Addresses: $($addresses.Count)"
Write-Host "Products: $($products.Count)"
Write-Host "ProductImages: $($productImages.Count)"
Write-Host "Messages: $($messages.Count)"
Write-Host "Orders: $($orders.Count)"
Write-Host "Reviews: $($reviews.Count)"
Write-Host "Favorites: $($favorites.Count)"
Write-Host "Reports: $($reports.Count)"
Write-Host "ChatMessages: $($chatMessages.Count)"
Write-Host "Notices: $($notices.Count)"


