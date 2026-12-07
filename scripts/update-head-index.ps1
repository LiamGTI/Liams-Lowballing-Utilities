param(
    [Parameter(Mandatory = $true)]
    [string]$Archive
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$workspace = Split-Path -Parent $PSScriptRoot
$destination = Join-Path $workspace 'src/main/resources/assets/visitorping'
$index = [Collections.Generic.Dictionary[string,string]]::new([StringComparer]::Ordinal)
$ambiguous = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
$encoding = [Text.UTF8Encoding]::new($false)
$zip = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Archive).Path)
try {
    $license = $zip.Entries | Where-Object FullName -Match '^[^/]+/LICENSE$' | Select-Object -First 1
    if (!$license -or $license.FullName -notmatch '^NotEnoughUpdates-REPO-([a-f0-9]{40})/LICENSE$') {
        throw 'Use a GitHub ZIP of a specific NotEnoughUpdates-REPO commit.'
    }
    $commit = $Matches[1]
    foreach ($entry in $zip.Entries) {
        if ($entry.FullName -notmatch '^[^/]+/items/[^/]+\.json$') {
            continue
        }
        $reader = [IO.StreamReader]::new($entry.Open())
        try { $json = $reader.ReadToEnd() } finally { $reader.Dispose() }
        if ($json -notmatch 'SkullOwner') {
            continue
        }
        $item = ConvertFrom-Json -InputObject $json
        if (!$item.displayname -or $item.itemid -notmatch '^(minecraft:)?(skull|player_head)$') {
            continue
        }
        $name = ([regex]::Replace($item.displayname, '(?i)\u00a7[0-9a-fk-or]', '')).ToLowerInvariant()
        $name = ([regex]::Replace($name, '[^a-z0-9]+', '_')).Trim('_')
        foreach ($match in [regex]::Matches($item.nbttag, '(?i)\bValue"?\s*:\s*"([A-Za-z0-9+/=]+)"')) {
            try {
                $profile = ConvertFrom-Json -InputObject ($encoding.GetString([Convert]::FromBase64String($match.Groups[1].Value)))
            } catch {
                continue
            }
            if (!$name -or $profile.textures.SKIN.url -notmatch '^https?://textures\.minecraft\.net/texture/([a-f0-9]{32,64})$') {
                continue
            }
            $hash = $Matches[1].ToLowerInvariant()
            if ($index.ContainsKey($name) -and $index[$name] -cne $hash) {
                [void]$ambiguous.Add($name)
            } else {
                $index[$name] = $hash
            }
        }
    }
    if (!$index.ContainsKey('harmony_rune_iii') -or $ambiguous.Contains('harmony_rune_iii')) {
        throw 'The archive did not yield the expected Harmony Rune III entry.'
    }
    $header = "# Source https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/tree/$commit"
    $rows = $index.Keys | Sort-Object | Where-Object { !$ambiguous.Contains($_) } |
        ForEach-Object { $_ + [char]9 + $index[$_] }
    [IO.File]::WriteAllLines((Join-Path $destination 'head-skins.tsv'), [string[]](@($header) + $rows), $encoding)
    $reader = [IO.StreamReader]::new($license.Open())
    try {
        [IO.File]::WriteAllText((Join-Path $destination 'NEU-LICENSE.txt'), $reader.ReadToEnd(), $encoding)
    } finally { $reader.Dispose() }
    Write-Output "Wrote $($rows.Count) unambiguous item names from $commit. Omitted $($ambiguous.Count) ambiguous names."
} finally {
    $zip.Dispose()
}
