$ErrorActionPreference = 'Stop'

$root = 'E:\CargoCO'
$manifestPath = Join-Path $root 'sql\demo_real_asset_manifest.json'
$sqlPath = Join-Path $root 'sql\demo_seed_cn_real_patch.sql'
$seedSqlPath = Join-Path $root 'sql\demo_seed_cn.sql'

if (-not (Test-Path $manifestPath)) {
  throw "Missing manifest: $manifestPath"
}
if (-not (Test-Path $seedSqlPath)) {
  throw "Missing seed sql: $seedSqlPath"
}

$manifest = Get-Content -Path $manifestPath -Raw | ConvertFrom-Json
$seedLines = Get-Content -Path $seedSqlPath -Encoding utf8

$visibleProductIds = @()
$productTitleMap = @{}
$productDescriptionMap = @{}
$productImagesSql = New-Object System.Collections.Generic.List[string]

foreach ($line in $seedLines) {
  if ($line -match "^\s*\((\d+),\d+,\d+,'((?:''|[^'])*)','((?:''|[^'])*)',") {
    $productId = [int64]$matches[1]
    $productDescriptionMap[$productId] = $matches[3].Replace("''", "'")
  }
}

foreach ($product in $manifest.products) {
  $visibleProductIds += [int64]$product.id
  $productTitleMap[[int64]$product.id] = [string]$product.title

  $productImagesSql.Add("DELETE FROM product_image WHERE product_id = $($product.id);")
  for ($i = 0; $i -lt $product.images.Count; $i++) {
    $image = $product.images[$i]
    $isCover = if ($i -eq 0) { 1 } else { 0 }
    $sortOrder = $i + 1
    $productImagesSql.Add("INSERT INTO product_image (product_id, image_url, is_cover, sort_order, create_time) VALUES ($($product.id), '$($image.dbPath)', $isCover, $sortOrder, NOW());")
  }
}

$avatarPool = @()
foreach ($avatar in $manifest.avatars) {
  $avatarPool += [string]$avatar.dbPath
}

$demoUsers = @(910001,910002,910003,910004,910005,910006,910007,910008,910009,910010,910011,910012,910013,910014,910015,910016,910017,910018,910019,910020,910021,910022,910023,910024)

$userAvatarSql = New-Object System.Collections.Generic.List[string]
for ($i = 0; $i -lt $demoUsers.Count; $i++) {
  $avatarPath = $avatarPool[$i % $avatarPool.Count]
  $userAvatarSql.Add("UPDATE `user` SET avatar = '$avatarPath' WHERE id = $($demoUsers[$i]);")
}

$titleSql = New-Object System.Collections.Generic.List[string]
foreach ($id in $productTitleMap.Keys) {
  $escapedTitle = $productTitleMap[$id].Replace("'", "''")
  if (-not $productDescriptionMap.ContainsKey($id)) {
    throw "Missing product description in seed SQL for product id: $id"
  }
  $escapedDescription = $productDescriptionMap[$id].Replace("'", "''")
  $titleSql.Add("UPDATE product SET title = '$escapedTitle', description = '$escapedDescription', audit_status = 1, product_status = 1 WHERE id = $id;")
}

$visibleIdList = ($visibleProductIds | Sort-Object) -join ','
$hideSql = @(
  "UPDATE product SET product_status = 0 WHERE id BETWEEN 1 AND 80;",
  "UPDATE product SET product_status = 0 WHERE id BETWEEN 930019 AND 930057 AND id NOT IN ($visibleIdList);"
)

$commentTemplates = @{
  '930019' = @{
    top = @('还在吗，压缩机声音大不大？','宿舍用会不会太重，方便搬吗？')
    reply = @('还在，夜里运行声音不大。','一个人可以搬，宿舍换寝时抬过一次。')
  }
  '930020' = @{
    top = @('壶内胆是不锈钢的吗？','烧一壶水大概多久？')
    reply = @('是 304 不锈钢内胆。','满壶差不多五六分钟。')
  }
  '930021' = @{
    top = @('亮度够写作业吗？','有几档调光？')
    reply = @('够用，我之前晚自习就在宿舍桌上用。')
  }
  '930022' = @{
    top = @('层板高度能调吗？','有划痕吗？')
    reply = @('层板可以自己调整，正面挺新。')
  }
  '930023' = @{
    top = @('里面有和纸胶带吗？','适合新手入坑吗？')
    reply = @('有几卷基础款胶带，新手够用了。')
  }
  '930024' = @{
    top = @('格子尺寸多大，能放小零件吗？','盖子扣得紧吗？')
    reply = @('能放小颗粒，带出门也不会乱。')
  }
  '930025' = @{
    top = @('电池健康多少？','屏幕有磕碰吗？','支持小刀吗？')
    reply = @('电池健康还不错，正常一天一充。','边框有轻微痕迹，屏幕没有裂。')
  }
  '930026' = @{
    top = @('有原装充电器吗？','拍照成像正常吗？')
    reply = @('有原装充电器，镜头也没进灰。')
  }
  '930027' = @{
    top = @('这台是几成新？','支持同城自提吗？')
    reply = @('整体九成新，可以同城当面验机。')
  }
  '930028' = @{
    top = @('还有保修吗？','配件齐吗？','适合上课记笔记吗？')
    reply = @('平时就是拿来上课记笔记和追剧。','盒子和充电头都在。')
  }
}

$commentUsers = @(910001,910002,910004,910005,910007,910008,910009,910011,910012,910015,910018,910019,910021,910022,910023,910024)
$messageSql = New-Object System.Collections.Generic.List[string]
$messageSql.Add('DELETE FROM message WHERE product_id BETWEEN 930019 AND 930028;')

$messageId = 952001
$commentUserIndex = 0

foreach ($productId in ($visibleProductIds | Sort-Object)) {
  $template = $commentTemplates[[string]$productId]
  $createdTopIds = @()
  for ($i = 0; $i -lt $template.top.Count; $i++) {
    $userId = $commentUsers[$commentUserIndex % $commentUsers.Count]
    $commentUserIndex++
    $createTime = (Get-Date '2026-04-03 10:00:00').AddHours($productId % 6).AddMinutes($i * 14).ToString('yyyy-MM-dd HH:mm:ss')
    $content = $template.top[$i].Replace("'", "''")
    $messageSql.Add("INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES ($messageId, $productId, $userId, 0, NULL, '$content', 1, '$createTime', 0);")
    $createdTopIds += $messageId
    $messageId++
  }

  for ($i = 0; $i -lt $template.reply.Count; $i++) {
    $userId = $commentUsers[$commentUserIndex % $commentUsers.Count]
    $replyTo = $createdTopIds[$i % $createdTopIds.Count]
    $commentUserIndex++
    $createTime = (Get-Date '2026-04-03 12:00:00').AddHours($productId % 5).AddMinutes($i * 17).ToString('yyyy-MM-dd HH:mm:ss')
    $content = $template.reply[$i].Replace("'", "''")
    $messageSql.Add("INSERT INTO message (id, product_id, user_id, parent_id, reply_user_id, content, status, create_time, deleted) VALUES ($messageId, $productId, $userId, $replyTo, NULL, '$content', 1, '$createTime', 0);")
    $messageId++
  }
}

$sql = @()
$sql += '-- demo real-asset patch: for UI/demo only, not for AI training'
$sql += 'SET NAMES utf8mb4;'
$sql += 'SET SQL_SAFE_UPDATES = 0;'
$sql += ''
$sql += '-- keep only curated demo products visible on the public homepage'
$sql += $hideSql
$sql += ''
$sql += '-- update curated demo product titles and visibility'
$sql += $titleSql
$sql += ''
$sql += '-- replace demo user SVG avatars with real photo paths'
$sql += $userAvatarSql
$sql += ''
$sql += '-- replace curated product images with downloaded real files'
$sql += $productImagesSql
$sql += ''
$sql += '-- rebuild comments so every visible curated product has top-level comments and at least half have replies'
$sql += $messageSql
$sql += ''
$sql += 'SET SQL_SAFE_UPDATES = 1;'

$sql -join [Environment]::NewLine | Set-Content -Path $sqlPath -Encoding utf8
Write-Host "SQL patch written to $sqlPath"
