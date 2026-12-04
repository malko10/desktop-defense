# Only read shortcut metadata and local icon resources. Paths arrive as UTF-8 data, never as commands.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Namespace DesktopDefense -Name IconResource -MemberDefinition @'
[DllImport("shell32.dll", CharSet=CharSet.Unicode)]
public static extern uint ExtractIconEx(string path, int index, out System.IntPtr large, System.IntPtr small, uint count);
[DllImport("user32.dll")]
public static extern bool DestroyIcon(System.IntPtr icon);
[StructLayout(LayoutKind.Sequential, CharSet=CharSet.Unicode)]
private struct FileInfo {
    public System.IntPtr icon;
    public int index;
    public uint attributes;
    [MarshalAs(UnmanagedType.ByValTStr, SizeConst=260)] public string displayName;
    [MarshalAs(UnmanagedType.ByValTStr, SizeConst=80)] public string typeName;
}
[DllImport("shell32.dll", CharSet=CharSet.Unicode)]
private static extern System.IntPtr SHGetFileInfo(string name, uint attributes, out FileInfo info, uint size, uint flags);
public static System.IntPtr TypeIcon(string extension) {
    FileInfo info;
    // SHGFI_ICON | SHGFI_USEFILEATTRIBUTES: ask about the extension without opening its target.
    SHGetFileInfo("item" + extension, 0x80, out info, (uint)Marshal.SizeOf(typeof(FileInfo)), 0x110);
    return info.icon;
}
'@
$shell = New-Object -ComObject WScript.Shell

function LocalFile([string]$value) {
    if (!$value) { return }
    $value = [Environment]::ExpandEnvironmentVariables($value.Trim('"'))
    if ($value -notmatch '^[A-Za-z]:[\\/]' -or $value.Substring(2).Contains(':')) { return }
    $file = [IO.Path]::GetFullPath($value)
    $root = [IO.Path]::GetPathRoot($file)
    if ([IO.DriveInfo]::new($root).DriveType -ne 'Fixed') { return }
    $part = $root
    foreach ($name in $file.Substring($root.Length).Split('\')) {
        $part = [IO.Path]::Combine($part, $name)
        if ([IO.File]::GetAttributes($part) -band [IO.FileAttributes]::ReparsePoint) { return }
    }
    return $file
}

function EncodeIcon([IntPtr]$handle) {
    if ($handle -eq [IntPtr]::Zero) { return }
    try {
        $icon = [Drawing.Icon]::FromHandle($handle)
        $bitmap = $icon.ToBitmap()
        $stream = [IO.MemoryStream]::new()
        try {
            $bitmap.Save($stream, [Drawing.Imaging.ImageFormat]::Png)
            return [Convert]::ToBase64String($stream.ToArray())
        } finally { $stream.Dispose(); $bitmap.Dispose(); $icon.Dispose() }
    } finally {
        [void][DesktopDefense.IconResource]::DestroyIcon($handle)
    }
}

function IconPixels([string]$location, [int]$index) {
    if ([IO.Path]::GetExtension($location) -notin '.ico','.exe','.dll','.icl') { return }
    $file = LocalFile $location
    if (!$file) { return }
    $handle = [IntPtr]::Zero
    [void][DesktopDefense.IconResource]::ExtractIconEx($file, $index, [ref]$handle, [IntPtr]::Zero, 1)
    return EncodeIcon $handle
}

function ShortcutPixels([string]$path) {
    $path = LocalFile $path
    if (!$path) { return }
    if ([IO.Path]::GetExtension($path) -eq '.lnk') {
        $link = $shell.CreateShortcut($path)
        try {
            if ($link.IconLocation -match '^(.*),\s*(-?\d+)$' -and $Matches[1]) {
                try { $png = IconPixels $Matches[1] ([int]$Matches[2]); if ($png) { return $png } } catch {}
            }
            $target = LocalFile $link.TargetPath
            if (!$target) { return }
            $png = IconPixels $target 0
            if ($png) { return $png }
            return EncodeIcon ([DesktopDefense.IconResource]::TypeIcon([IO.Path]::GetExtension($target)))
        } finally { [void][Runtime.InteropServices.Marshal]::ReleaseComObject($link) }
    }
    if ((Get-Item -LiteralPath $path).Length -gt 65536) { return }
    $location = ''; $index = 0
    foreach ($line in [IO.File]::ReadAllLines($path, [Text.Encoding]::Default)) {
        if ($line -match '^IconFile\s*=(.*)$') { $location = $Matches[1].Trim() }
        if ($line -match '^IconIndex\s*=\s*(-?\d+)$') { $index = [int]$Matches[1] }
    }
    try { $png = IconPixels $location $index; if ($png) { return $png } } catch {}
    return EncodeIcon ([DesktopDefense.IconResource]::TypeIcon('.url'))
}

while ($null -ne ($line = [Console]::ReadLine())) {
    $png = ''
    try { $png = ShortcutPixels ([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($line))) } catch {}
    [Console]::WriteLine([string]$png)
}
