$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$root = 'E:\CargoCO'
$productDir = Join-Path $root 'uploads\demo\product'
$avatarDir = Join-Path $root 'uploads\demo\avatar'
$manifestPath = Join-Path $root 'sql\demo_real_asset_manifest.json'

New-Item -ItemType Directory -Force -Path $productDir | Out-Null
New-Item -ItemType Directory -Force -Path $avatarDir | Out-Null

$headers = @{
  'User-Agent' = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0 Safari/537.36'
}

$allowedDomains = @(
  '360buyimg.com',
  'suning.cn',
  'itc.cn',
  'zhimg.com',
  'alicdn.com',
  'yzcdn.cn',
  'sohucs.com',
  'duitang.com',
  'dtstatic.com',
  'touxiangkong.com',
  'shetu66.com',
  'bobopic.com',
  'keaiming.com',
  'bcebos.com',
  'sinaimg.cn',
  'gtimg.cn',
  'huabanimg.com'
)

$products = @(
  @{ id = 930019; search = '宿舍 小冰箱 京东 商品图'; searchEncoded = '%E5%AE%BF%E8%88%8D%20%E5%B0%8F%E5%86%B0%E7%AE%B1%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = '宿舍小冰箱冷藏静音小型' },
  @{ id = 930020; search = '电热水壶 京东 商品图'; searchEncoded = '%E7%94%B5%E7%83%AD%E6%B0%B4%E5%A3%B6%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = '电热水壶家用宿舍烧水壶' },
  @{ id = 930021; search = '桌面台灯 京东 商品图'; searchEncoded = '%E6%A1%8C%E9%9D%A2%E5%8F%B0%E7%81%AF%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = '护眼桌面台灯宿舍书桌灯' },
  @{ id = 930022; search = '手办 展示架 京东 商品图'; searchEncoded = '%E6%89%8B%E5%8A%9E%20%E5%B1%95%E7%A4%BA%E6%9E%B6%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = '动漫手办透明展示架防尘' },
  @{ id = 930023; search = '手账 材料 礼包 京东 商品图'; searchEncoded = '%E6%89%8B%E8%B4%A6%20%E6%9D%90%E6%96%99%20%E7%A4%BC%E5%8C%85%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = '手账材料大礼包贴纸胶带套装' },
  @{ id = 930024; search = '乐高 散件 整理盒 京东 商品图'; searchEncoded = '%E4%B9%90%E9%AB%98%20%E6%95%A3%E4%BB%B6%20%E6%95%B4%E7%90%86%E7%9B%92%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = '乐高散件整理盒分格收纳盒' },
  @{ id = 930025; search = 'iPhone 13 粉色 京东 商品图'; searchEncoded = 'iPhone%2013%20%E7%B2%89%E8%89%B2%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = 'iPhone 13 128G 粉色国行' },
  @{ id = 930026; search = '小米 13 手机 京东 商品图'; searchEncoded = '%E5%B0%8F%E7%B1%B3%2013%20%E6%89%8B%E6%9C%BA%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = '小米 13 标准版 8G+256G' },
  @{ id = 930027; search = '荣耀 Magic5 手机 京东 商品图'; searchEncoded = '%E8%8D%A3%E8%80%80%20Magic5%20%E6%89%8B%E6%9C%BA%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = '荣耀 Magic5 青色 12G+256G' },
  @{ id = 930028; search = 'iPad 9 京东 商品图'; searchEncoded = 'iPad%209%20%E4%BA%AC%E4%B8%9C%20%E5%95%86%E5%93%81%E5%9B%BE'; newTitle = 'iPad 9 64G WiFi 平板电脑' }
)

$avatars = @(
  @{ key = 'avatar_01'; search = '女生 真人 头像 生活照'; searchEncoded = '%E5%A5%B3%E7%94%9F%20%E7%9C%9F%E4%BA%BA%20%E5%A4%B4%E5%83%8F%20%E7%94%9F%E6%B4%BB%E7%85%A7'; file = 'avatar_01.jpg' },
  @{ key = 'avatar_02'; search = '男生 真人 头像 生活照'; searchEncoded = '%E7%94%B7%E7%94%9F%20%E7%9C%9F%E4%BA%BA%20%E5%A4%B4%E5%83%8F%20%E7%94%9F%E6%B4%BB%E7%85%A7'; file = 'avatar_02.jpg' },
  @{ key = 'avatar_03'; search = '女生 半身照 人物写真'; searchEncoded = '%E5%A5%B3%E7%94%9F%20%E5%8D%8A%E8%BA%AB%E7%85%A7%20%E4%BA%BA%E7%89%A9%E5%86%99%E7%9C%9F'; file = 'avatar_03.jpg' },
  @{ key = 'avatar_04'; search = '男生 半身照 人物写真'; searchEncoded = '%E7%94%B7%E7%94%9F%20%E5%8D%8A%E8%BA%AB%E7%85%A7%20%E4%BA%BA%E7%89%A9%E5%86%99%E7%9C%9F'; file = 'avatar_04.jpg' },
  @{ key = 'avatar_05'; search = '年轻女生 头像 写真'; searchEncoded = '%E5%B9%B4%E8%BD%BB%E5%A5%B3%E7%94%9F%20%E5%A4%B4%E5%83%8F%20%E5%86%99%E7%9C%9F'; file = 'avatar_05.jpg' },
  @{ key = 'avatar_06'; search = '年轻男生 头像 写真'; searchEncoded = '%E5%B9%B4%E8%BD%BB%E7%94%B7%E7%94%9F%20%E5%A4%B4%E5%83%8F%20%E5%86%99%E7%9C%9F'; file = 'avatar_06.jpg'; sourceUrl = 'https://pic3.zhimg.com/v2-fd85b956ba1e0a1c21131d7ffd24e91e_r.jpg' },
  @{ key = 'avatar_07'; search = '女生 近景 人像'; searchEncoded = '%E5%A5%B3%E7%94%9F%20%E8%BF%91%E6%99%AF%20%E4%BA%BA%E5%83%8F'; file = 'avatar_07.jpg'; sourceUrl = 'https://img.touxiangkong.com/uploads/allimg/2023030411/fybl0dj2ujj.jpg' },
  @{ key = 'avatar_08'; search = '男生 近景 人像'; searchEncoded = '%E7%94%B7%E7%94%9F%20%E8%BF%91%E6%99%AF%20%E4%BA%BA%E5%83%8F'; file = 'avatar_08.jpg'; sourceUrl = 'https://pic1.zhimg.com/v2-f986c3363d4a9401422670c7a9533aac_r.jpg' },
  @{ key = 'avatar_09'; search = '女生 自拍 生活照'; searchEncoded = '%E5%A5%B3%E7%94%9F%20%E8%87%AA%E6%8B%8D%20%E7%94%9F%E6%B4%BB%E7%85%A7'; file = 'avatar_09.jpg'; sourceUrl = 'https://i.bobopic.com/tx_bobopic/113845269_touxiang_bobopic.jpg' },
  @{ key = 'avatar_10'; search = '男生 生活照 头像'; searchEncoded = '%E7%94%B7%E7%94%9F%20%E7%94%9F%E6%B4%BB%E7%85%A7%20%E5%A4%B4%E5%83%8F'; file = 'avatar_10.jpg'; sourceUrl = 'https://www.keaitupian.cn/cjpic/frombd/1/253/3005712204/3113899778.jpg' }
)

function Get-BingCandidates {
  param(
    [Parameter(Mandatory = $true)][string]$QueryEncoded
  )

  $uri = 'https://www.bing.com/images/search?q=' + $QueryEncoded
  $html = Invoke-WebRequest -Uri $uri -Headers $headers -UseBasicParsing
  $matches = [regex]::Matches($html.Content, 'murl&quot;:&quot;([^&]+)')

  $urls = foreach ($match in $matches) {
    $decoded = [System.Net.WebUtility]::HtmlDecode($match.Groups[1].Value)
    if (-not $decoded.StartsWith('http')) { continue }
    if ($decoded -notmatch '\.(jpg|jpeg)') { continue }
    try {
      $imageHost = ([uri]$decoded).Host.ToLowerInvariant()
    } catch {
      continue
    }
    if ($allowedDomains | Where-Object { $imageHost -like "*$_" }) {
      $decoded
    }
  }

  $urls | Select-Object -Unique
}

function Save-Image {
  param(
    [Parameter(Mandatory = $true)][string]$Url,
    [Parameter(Mandatory = $true)][string]$TargetPath
  )

  Invoke-WebRequest -Uri $Url -Headers $headers -OutFile $TargetPath -UseBasicParsing
  $file = Get-Item $TargetPath
  if ($file.Length -lt 15000) {
    Remove-Item -LiteralPath $TargetPath -Force -ErrorAction SilentlyContinue
    throw "Downloaded file too small: $Url"
  }
}

$usedUrls = [System.Collections.Generic.HashSet[string]]::new()
$manifest = [ordered]@{
  generatedAt = (Get-Date).ToString('yyyy-MM-dd HH:mm:ss')
  products = @()
  avatars = @()
}

foreach ($product in $products) {
  $candidates = Get-BingCandidates -QueryEncoded $product.searchEncoded
  Write-Host ("Product {0} candidates: {1}" -f $product.id, $candidates.Count)
  $saved = @()
  foreach ($candidate in $candidates) {
    if ($usedUrls.Contains($candidate)) { continue }
    $index = $saved.Count
    if ($index -eq 0) {
      $fileName = '{0}-cover.jpg' -f $product.id
    } else {
      $fileName = '{0}-detail-{1}.jpg' -f $product.id, $index
    }
    $target = Join-Path $productDir $fileName
    try {
      Save-Image -Url $candidate -TargetPath $target
      $usedUrls.Add($candidate) | Out-Null
      $saved += [ordered]@{
        sourceUrl = $candidate
        fileName = $fileName
        dbPath = '/uploads/demo/product/' + $fileName
      }
      Write-Host ("Saved product {0}: {1}" -f $product.id, $candidate)
      if ($saved.Count -ge 3) { break }
    } catch {
      Write-Host ("Failed product {0}: {1}" -f $product.id, $candidate)
      Remove-Item -LiteralPath $target -Force -ErrorAction SilentlyContinue
    }
  }

  if ($saved.Count -lt 3) {
    throw "Product $($product.id) real images not enough. Search term: $($product.search)"
  }

  $manifest.products += [ordered]@{
    id = $product.id
    title = $product.newTitle
    search = $product.search
    images = $saved
  }
}

foreach ($avatar in $avatars) {
  if ($avatar.ContainsKey('sourceUrl') -and $avatar.sourceUrl) {
    $candidates = @($avatar.sourceUrl)
  } else {
    $candidates = Get-BingCandidates -QueryEncoded $avatar.searchEncoded
  }
  Write-Host ("Avatar {0} candidates: {1}" -f $avatar.file, $candidates.Count)
  $savedAvatar = $null
  foreach ($candidate in $candidates) {
    if ($usedUrls.Contains($candidate)) { continue }
    $target = Join-Path $avatarDir $avatar.file
    try {
      Save-Image -Url $candidate -TargetPath $target
      $usedUrls.Add($candidate) | Out-Null
      $savedAvatar = [ordered]@{
        key = $avatar.key
        search = $avatar.search
        sourceUrl = $candidate
        fileName = $avatar.file
        dbPath = '/uploads/demo/avatar/' + $avatar.file
      }
      Write-Host ("Saved avatar {0}: {1}" -f $avatar.file, $candidate)
      break
    } catch {
      Write-Host ("Failed avatar {0}: {1}" -f $avatar.file, $candidate)
      Remove-Item -LiteralPath $target -Force -ErrorAction SilentlyContinue
    }
  }

  if (-not $savedAvatar) {
    throw "Avatar real image not enough. Search term: $($avatar.search)"
  }

  $manifest.avatars += $savedAvatar
}

$manifest | ConvertTo-Json -Depth 8 | Set-Content -Path $manifestPath -Encoding utf8
Write-Host "Manifest written to $manifestPath"
