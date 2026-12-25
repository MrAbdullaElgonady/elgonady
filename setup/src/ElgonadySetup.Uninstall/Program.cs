using System;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text.Json;
using Microsoft.Win32;

namespace ElgonadySetup.Uninstall
{
    public class UninstallInfo
    {
        public string id { get; set; }
        public string name { get; set; }
        public string version { get; set; }
        public string entryPoint { get; set; }
        public string shortcutName { get; set; }
        public string dataDir { get; set; }
        public string regApp { get; set; }
        public string regUninstall { get; set; }
        public bool removeDataPrompt { get; set; }
        public string browserProgId { get; set; }
        public string browserClientsKey { get; set; }
    }

    [System.Text.Json.Serialization.JsonSerializable(typeof(UninstallInfo))]
    internal partial class UninstallJson : System.Text.Json.Serialization.JsonSerializerContext { }

    internal static class Program
    {
        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        static extern int MessageBoxW(IntPtr hWnd, string text, string caption, uint type);

        const uint MB_OK = 0x0;
        const uint MB_YESNOCANCEL = 0x3;
        const uint MB_ICONQUESTION = 0x20;
        const uint MB_ICONINFORMATION = 0x40;
        const uint MB_ICONERROR = 0x10;
        const uint MB_TOPMOST = 0x40000;
        const int IDYES = 6;
        const int IDCANCEL = 2;

        [STAThread]
        static int Main(string[] args)
        {
            bool quiet = false;
            foreach (var a in args)
                if (string.Equals(a, "--quiet", StringComparison.OrdinalIgnoreCase)) quiet = true;

            var dir = AppContext.BaseDirectory.TrimEnd('\\');
            var infoPath = Path.Combine(dir, "uninstall.json");
            UninstallInfo info;
            try
            {
                info = JsonSerializer.Deserialize(File.ReadAllText(infoPath), UninstallJson.Default.UninstallInfo);
            }
            catch
            {
                if (!quiet)
                    MessageBoxW(IntPtr.Zero, "ملف إلغاء التثبيت مش موجود جنب البرنامج.", "إلغاء التثبيت",
                        MB_OK | MB_ICONERROR | MB_TOPMOST);
                return 2;
            }
            if (info == null) return 2;

            var name = string.IsNullOrWhiteSpace(info.name) ? "التطبيق" : info.name;
            bool removeData = false;

            if (!quiet)
            {
                var answer = MessageBoxW(IntPtr.Zero,
                    "هيتم إزالة «" + name + "» من الجهاز: الملفات والاختصارات.\n\n" +
                    "تحب تمسح كمان بياناتك وإعداداتك؟",
                    "إلغاء تثبيت " + name,
                    MB_YESNOCANCEL | MB_ICONQUESTION | MB_TOPMOST);

                if (answer == IDCANCEL) return 0;
                removeData = answer == IDYES;
            }

            try { StopRunning(dir, info.entryPoint); } catch { }
            try { RemoveShortcuts(info.shortcutName ?? name); } catch { }
            try { RemoveRegistry(info); } catch { }

            if (removeData && !string.IsNullOrWhiteSpace(info.dataDir))
            {
                try { if (Directory.Exists(info.dataDir)) Directory.Delete(info.dataDir, true); } catch { }
            }

            try
            {
                Process.Start(new ProcessStartInfo("cmd.exe",
                    "/c timeout /t 2 /nobreak >nul & rmdir /s /q \"" + dir + "\"")
                { CreateNoWindow = true, UseShellExecute = false });
            }
            catch { }

            if (!quiet)
                MessageBoxW(IntPtr.Zero, "تم إلغاء تثبيت «" + name + "».", "إلغاء التثبيت",
                    MB_OK | MB_ICONINFORMATION | MB_TOPMOST);
            return 0;
        }

        static void StopRunning(string dir, string entryPoint)
        {
            if (string.IsNullOrWhiteSpace(entryPoint)) return;
            var name = Path.GetFileNameWithoutExtension(entryPoint);
            foreach (var p in Process.GetProcessesByName(name))
            {
                try
                {
                    var file = p.MainModule == null ? null : p.MainModule.FileName;
                    if (file != null && file.StartsWith(dir, StringComparison.OrdinalIgnoreCase))
                    {
                        p.Kill();
                        p.WaitForExit(4000);
                    }
                }
                catch { }
            }
        }

        static void RemoveShortcuts(string shortcutName)
        {
            var desktop = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
            var programs = Environment.GetFolderPath(Environment.SpecialFolder.Programs);
            foreach (var p in new[]
            {
                Path.Combine(desktop, shortcutName + ".lnk"),
                Path.Combine(programs, shortcutName + ".lnk")
            })
            {
                try { if (File.Exists(p)) File.Delete(p); } catch { }
            }
        }

        static void RemoveRegistry(UninstallInfo info)
        {
            if (!string.IsNullOrWhiteSpace(info.regUninstall))
                try { Registry.CurrentUser.DeleteSubKeyTree(info.regUninstall, false); } catch { }
            if (!string.IsNullOrWhiteSpace(info.regApp))
                try { Registry.CurrentUser.DeleteSubKeyTree(info.regApp, false); } catch { }

            if (!string.IsNullOrWhiteSpace(info.browserClientsKey))
            {
                try { Registry.CurrentUser.DeleteSubKeyTree(info.browserClientsKey, false); } catch { }
                try
                {
                    using (var r = Registry.CurrentUser.OpenSubKey(@"Software\RegisteredApplications", true))
                        if (r != null) r.DeleteValue(info.id ?? "", false);
                }
                catch { }
            }
            if (!string.IsNullOrWhiteSpace(info.browserProgId))
            {
                try { Registry.CurrentUser.DeleteSubKeyTree(@"Software\Classes\" + info.browserProgId, false); } catch { }
            }
        }
    }
}
