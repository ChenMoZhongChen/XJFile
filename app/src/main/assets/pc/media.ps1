# 介质真值（快，不读扇区、不用 SPTI、不枚举其它光驱）：
#   IOCTL_DISK_GET_LENGTH_INFO 直接问这台驱动器「现在这张盘有多长」。
# 为什么不能只信 Explorer：换盘/卡盘时 Shell 的「总大小」会给上一张盘留下的旧值，
# 只按它分档就会把数据 CD 判成 DVD（真机 N: 踩过：CD 后面挂着上一张 DVD 的 2.39GB 元数据）。
# 这一段只读这一台设备，不碰别的光驱，单盘卡住也只拖自己。
# __DRIVES__ 会被替换成光驱盘符数组，例如 @('M','N')。
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.Encoding]::UTF8

Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;
using Microsoft.Win32.SafeHandles;
public static class XjMedia {
    [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    public static extern SafeFileHandle CreateFileW(string n, uint a, uint s, IntPtr sa, uint d, uint f, IntPtr t);
    [DllImport("kernel32.dll", SetLastError = true, EntryPoint = "DeviceIoControl")]
    public static extern bool Io(SafeHandle h, uint code, IntPtr inBuf, int inSize, IntPtr outBuf, int outSize, out int ret, IntPtr ov);
    // 返回介质字节数；负数是错误码（-1 打不开设备，-2 不支持该 IOCTL）
    public static long MediaLength(string letter) {
        var h = CreateFileW(@"\\.\" + letter + ":", 0x80000000, 3, IntPtr.Zero, 3, 0, IntPtr.Zero);
        if (h.IsInvalid) return -1;
        IntPtr buf = Marshal.AllocHGlobal(16);
        try {
            int ret;
            // IOCTL_DISK_GET_LENGTH_INFO：对光驱返回当前介质的真实长度
            if (!Io(h, 0x7405C, IntPtr.Zero, 0, buf, 8, out ret, IntPtr.Zero)) return -2;
            return Marshal.ReadInt64(buf, 0);
        } finally {
            Marshal.FreeHGlobal(buf);
            h.Close();
        }
    }
}
"@

$drives = __DRIVES__
$result = @()
foreach ($d in $drives) {
    $l = ([string]$d).Substring(0, 1).ToUpper()
    $len = -1
    try { $len = [XjMedia]::MediaLength($l) } catch { }
    $media = 'unknown'
    # 和 drives.ps1 同一套分档：CD 上限 900MB、DVD 上限 17GB、BD 下限 25GB
    if ($len -gt 0) {
        if ($len -ge 17GB) { $media = 'bd' }
        elseif ($len -ge 1GB) { $media = 'dvd' }
        else { $media = 'cd' }
    }
    # 只有长度已经确认是 DVD 才碰文件系统（音频 CD / 空盘上 Test-Path 会卡）
    $videoTs = $false
    if ($media -eq 'dvd') {
        try { if (Test-Path "$($l):\VIDEO_TS") { $videoTs = $true } } catch { }
    }
    $result += [ordered]@{ letter = $d; len = $len; media = $media; videoTs = $videoTs }
}

ConvertTo-Json -InputObject @($result) -Depth 3 -Compress
