# Checks which movies on the Giga IPTV server (wizzitv.ly) actually have a playable file.
# Run it yourself; it asks for your IPTV username and password and sends them only to the server.
# Output: $PSScriptRoot\movies-working.csv, $PSScriptRoot\movies-broken.csv and a summary per category.

$server = 'http://wizzitv.ly'
$user = Read-Host 'IPTV username'
$pass = Read-Host 'IPTV password'

Add-Type -AssemblyName System.Net.Http
$code = @'
using System; using System.Net.Http; using System.Threading; using System.Threading.Tasks; using System.Collections.Generic;
public static class MovieCheck {
    public static int[] Run(string[] urls, int parallel) {
        var results = new int[urls.Length];
        var handler = new HttpClientHandler(); handler.AllowAutoRedirect = true;
        var client = new HttpClient(handler); client.Timeout = TimeSpan.FromSeconds(10);
        var gate = new SemaphoreSlim(parallel);
        var tasks = new List<Task>();
        for (int i = 0; i < urls.Length; i++) {
            int idx = i;
            tasks.Add(Task.Run(async () => {
                await gate.WaitAsync();
                try {
                    var req = new HttpRequestMessage(HttpMethod.Get, urls[idx]);
                    req.Headers.Range = new System.Net.Http.Headers.RangeHeaderValue(0, 0);
                    using (var resp = await client.SendAsync(req, HttpCompletionOption.ResponseHeadersRead))
                        results[idx] = (int)resp.StatusCode;
                } catch { results[idx] = -1; }
                finally { gate.Release(); }
            }));
        }
        Task.WaitAll(tasks.ToArray());
        return results;
    }
}
'@
Add-Type -TypeDefinition $code -ReferencedAssemblies System.Net.Http

$u = [uri]::EscapeDataString($user); $p = [uri]::EscapeDataString($pass)
Write-Host 'Downloading movie list...'
$cats = Invoke-RestMethod "$server/player_api.php?username=$u&password=$p&action=get_vod_categories" -TimeoutSec 60
$catName = @{}; foreach ($c in $cats) { $catName["$($c.category_id)"] = $c.category_name }
$movies = Invoke-RestMethod "$server/player_api.php?username=$u&password=$p&action=get_vod_streams" -TimeoutSec 120
if (-not $movies) { Write-Host 'No movies returned - check username/password.'; return }
Write-Host "Checking $($movies.Count) movies (takes a few minutes)..."

$urls = foreach ($m in $movies) { "$server/movie/$u/$p/$($m.stream_id).$($m.container_extension)" }
$codes = [MovieCheck]::Run([string[]]$urls, 20)

$rows = for ($i = 0; $i -lt $movies.Count; $i++) {
    $m = $movies[$i]; $c = $codes[$i]
    [pscustomobject]@{
        Category = $catName["$($m.category_id)"]
        Name     = $m.name
        Id       = $m.stream_id
        Works    = ($c -eq 200 -or $c -eq 206)
        Status   = if ($c -eq -1) { 'no response' } else { $c }
    }
}
$rows | Where-Object Works | Sort-Object Category, Name | Export-Csv $PSScriptRoot\movies-working.csv -NoTypeInformation -Encoding UTF8
$rows | Where-Object { -not $_.Works } | Sort-Object Category, Name | Export-Csv $PSScriptRoot\movies-broken.csv -NoTypeInformation -Encoding UTF8

$ok = ($rows | Where-Object Works).Count
Write-Host ""
Write-Host "Working: $ok of $($rows.Count) movies"
$rows | Group-Object Category | Sort-Object Name | ForEach-Object {
    $w = ($_.Group | Where-Object Works).Count
    '{0,-40} {1,5} / {2,-5} working' -f $_.Name, $w, $_.Count
}
Write-Host ""
Write-Host 'Saved: $PSScriptRoot\movies-working.csv and $PSScriptRoot\movies-broken.csv (open in Excel)'

