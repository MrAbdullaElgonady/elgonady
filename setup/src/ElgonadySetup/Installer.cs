using System;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.Json;
using System.Windows.Forms;
using Microsoft.Win32;

namespace ElgonadySetup
{
    /// <summary>التثبيت لكل مستخدم (HKCU) — من غير صلاحيات أدمن.</summary>
    public static class Installer
    {
        public static string DefaultDir(SetupConfig c)
        {
            return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                                "Programs", c.installDirName);
        }

        public static string RegApp(SetupConfig c) { return @"Software\" + c.installDirName; }
        public static string RegUninstall(SetupConfig c)
        {
            return @"Software\Microsoft\Windows\CurrentVersion\Uninstall\" + c.installDirName;
        }

        public static string InstalledPath(SetupConfig c)
        {
            try
            {
                using (var k = Registry.CurrentUser.OpenSubKey(RegApp(c)))
                {
                    var p = k == null ? null : k.GetValue("InstallPath") as string;
                    if (string.IsNullOrEmpty(p)) return null;
                    return Directory.Exists(p) ? p : null;
                }
            }
            catch { return null; }
        }

        public static bool IsRunning(string exePath)
        {
            try
            {
                var name = Path.GetFileNameWithoutExtension(exePath);
                foreach (var p in Process.GetProcessesByName(name))
                {
                    try
                    {
                        var file = p.MainModule == null ? null : p.MainModule.FileName;
                        if (file != null && string.Equals(Path.GetFullPath(file), Path.GetFullPath(exePath),
                                                          StringComparison.OrdinalIgnoreCase))
                            return true;
                    }
                    catch { }
                }
            }
            catch { }
            return false;
        }

        /// <summary>بيرجع null لو نجح، أو رسالة الخطأ.</summary>
        public static string Install(SetupConfig c, string targetDir, Action<int> progress, Action<string> warn = null)
        {
            try
            {
                targetDir = Path.GetFullPath(targetDir.Trim().TrimEnd('\\'));
                var parent = Path.GetDirectoryName(targetDir);
                if (string.IsNullOrEmpty(parent)) return "المسار غير صالح.";

                var existingExe = Path.Combine(targetDir, c.entryPoint);
                if (File.Exists(existingExe) && IsRunning(existingExe))
                    return "التطبيق شغال دلوقتي. اقفله وجرب تاني.";

                // نسخة قديمة بمثبت تاني (NSIS مثلاً): نشيلها قبل التثبيت عشان ما يبقوش نسختين
                var legacy = Legacy.Find(c);
                if (legacy.Count > 0)
                {
                    warn?.Invoke("فيه نسخة قديمة متثبتة — هتتشال وتتحل محلها.");
                    foreach (var old in legacy)
                    {
                        var err = Legacy.Remove(old, c, warn);
                        if (err != null)
                        {
                            Log.Write("legacy-remove-failed: " + err);
                            warn?.Invoke("تحذير: " + err + " — التثبيت هيكمل.");
                        }
                        else
                        {
                            Log.Write("legacy-removed: " + old.Why);
                        }
                    }
                }

                Directory.CreateDirectory(parent);
                var temp = Path.Combine(parent, ".elgonady-" + Guid.NewGuid().ToString("N").Substring(0, 8));
                Directory.CreateDirectory(temp);

                try
                {
                    Payload.ExtractTo(c, temp, progress);

                    string old = null;
                    if (Directory.Exists(targetDir) && Directory.EnumerateFileSystemEntries(targetDir).Any())
                    {
                        old = targetDir + ".old-" + Guid.NewGuid().ToString("N").Substring(0, 6);
                        Directory.Move(targetDir, old);
                    }

                    try
                    {
                        Directory.Move(temp, targetDir);
                    }
                    catch
                    {
                        if (old != null && !Directory.Exists(targetDir)) Directory.Move(old, targetDir);
                        throw;
                    }

                    if (old != null) TryDeleteDir(old);
                }
                finally
                {
                    if (Directory.Exists(temp)) TryDeleteDir(temp);
                }

                var exe = Path.Combine(targetDir, c.entryPoint);
                if (!File.Exists(exe)) return "مفيش ملف تشغيل بعد التثبيت: " + c.entryPoint;

                Shortcuts.Create(c.ShortcutName, exe);
                WriteUninstaller(targetDir);
                UninstallInfo.Write(targetDir, c);
                WriteRegistry(c, targetDir, exe);
                if (c.browser != null) Browser.Register(c, exe);

                // بعد التثبيت: نتأكد مفيش مدخل تاني بنفس الاسم
                var left = Legacy.Leftovers(c);
                if (left.Count > 0)
                {
                    var msg = "فيه مدخل تاني في إزالة البرامج: " + string.Join(" | ", left.ToArray());
                    Log.Write("legacy-leftover: " + msg);
                    warn?.Invoke("تحذير: " + msg);
                }
                return null;
            }
            catch (Exception ex)
            {
                return ex.Message;
            }
        }

        static void WriteRegistry(SetupConfig c, string targetDir, string exe)
        {
            using (var k = Registry.CurrentUser.CreateSubKey(RegApp(c)))
            {
                k.SetValue("InstallPath", targetDir);
                k.SetValue("Version", c.version);
                k.SetValue("Exe", exe);
            }

            long sizeKb = 0;
            try
            {
                sizeKb = new DirectoryInfo(targetDir).EnumerateFiles("*", SearchOption.AllDirectories)
                                                     .Sum(f => f.Length) / 1024;
            }
            catch { }

            var uninstaller = Path.Combine(targetDir, "Uninstall.exe");
            using (var u = Registry.CurrentUser.CreateSubKey(RegUninstall(c)))
            {
                u.SetValue("DisplayName", c.name);
                u.SetValue("DisplayVersion", c.version);
                u.SetValue("Publisher", c.PublisherName);
                u.SetValue("DisplayIcon", exe + ",0");
                u.SetValue("InstallLocation", targetDir);
                if (File.Exists(uninstaller))
                {
                    u.SetValue("UninstallString", "\"" + uninstaller + "\"");
                    u.SetValue("QuietUninstallString", "\"" + uninstaller + "\" --quiet");
                }
                else
                {
                    u.SetValue("UninstallString", "\"" + exe + "\" --uninstall");
                    u.SetValue("QuietUninstallString", "\"" + exe + "\" --uninstall --quiet");
                }
                u.SetValue("NoModify", 1, RegistryValueKind.DWord);
                u.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                if (sizeKb > 0) u.SetValue("EstimatedSize", (int)sizeKb, RegistryValueKind.DWord);
            }
        }

        static void WriteUninstaller(string targetDir)
        {
            try
            {
                using (var s = Assembly.GetExecutingAssembly().GetManifestResourceStream("ElgonadyUninstall.exe"))
                {
                    if (s == null) return;
                    var dest = Path.Combine(targetDir, "Uninstall.exe");
                    using (var f = File.Create(dest)) s.CopyTo(f);
                }
            }
            catch { }
        }

        public static void Launch(string dir, string entryPoint)
        {
            try
            {
                var exe = Path.Combine(dir, entryPoint);
                if (File.Exists(exe))
                    Process.Start(new ProcessStartInfo(exe)
                    {
                        UseShellExecute = true,
                        WorkingDirectory = dir
                    });
            }
            catch { }
        }

        public static void OpenDefaultAppsSettings()
        {
            try { Process.Start(new ProcessStartInfo("ms-settings:defaultapps") { UseShellExecute = true }); }
            catch { }
        }

        public static void TryDeleteDir(string dir)
        {
            try { if (Directory.Exists(dir)) Directory.Delete(dir, true); }
            catch
            {
                try
                {
                    Process.Start(new ProcessStartInfo("cmd.exe",
                        "/c timeout /t 2 /nobreak >nul & rmdir /s /q \"" + dir + "\"")
                    { CreateNoWindow = true, UseShellExecute = false });
                }
                catch { }
            }
        }
    }

    /// <summary>اختصارات سطح المكتب وقائمة ابدأ.</summary>
    public static class Shortcuts
    {
        public static void Create(string name, string exePath)
        {
            var desktop = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
            var programs = Environment.GetFolderPath(Environment.SpecialFolder.Programs);
            CreateOne(Path.Combine(desktop, name + ".lnk"), exePath, name);
            CreateOne(Path.Combine(programs, name + ".lnk"), exePath, name);
        }

        static void CreateOne(string lnkPath, string target, string name)
        {
            try
            {
                // COM مباشر بـinterfaces معرّفة هنا: النداء المتأخر (reflection على __ComObject)
                // وdynamic الاتنين بيفشلوا/بيكراشوا في .NET 8 بعد الـtrimming.
                var link = (IShellLinkW)new ShellLinkCoClass();
                try
                {
                    link.SetPath(target);
                    link.SetWorkingDirectory(Path.GetDirectoryName(target));
                    link.SetIconLocation(target, 0);
                    link.SetDescription(name);
                    ((IPersistFile)link).Save(lnkPath, true);
                }
                finally
                {
                    if (Marshal.IsComObject(link)) Marshal.ReleaseComObject(link);
                }
            }
            catch (Exception ex)
            {
                // الاختصار مش حرج للتثبيت، بس فشله لازم يبان في اللوج بدل ما يختفي
                Log.Write("shortcut-failed " + lnkPath + " : " + ex.GetType().Name + ": " + ex.Message +
                    " | inner: " + (ex.InnerException == null ? "-" : ex.InnerException.GetType().Name + ": " + ex.InnerException.Message));
            }
        }
    }

    [ComImport, Guid("00021401-0000-0000-C000-000000000046")]
    internal class ShellLinkCoClass { }

    [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("000214F9-0000-0000-C000-000000000046")]
    internal interface IShellLinkW
    {
        void GetPath([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszFile, int cch, IntPtr pfd, uint fFlags);
        void GetIDList(out IntPtr ppidl);
        void SetIDList(IntPtr pidl);
        void GetDescription([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszName, int cch);
        void SetDescription([MarshalAs(UnmanagedType.LPWStr)] string pszName);
        void GetWorkingDirectory([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszDir, int cch);
        void SetWorkingDirectory([MarshalAs(UnmanagedType.LPWStr)] string pszDir);
        void GetArguments([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszArgs, int cch);
        void SetArguments([MarshalAs(UnmanagedType.LPWStr)] string pszArgs);
        void GetHotkey(out short pwHotkey);
        void SetHotkey(short wHotkey);
        void GetShowCmd(out int piShowCmd);
        void SetShowCmd(int iShowCmd);
        void GetIconLocation([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszIconPath, int cch, out int piIcon);
        void SetIconLocation([MarshalAs(UnmanagedType.LPWStr)] string pszIconPath, int iIcon);
        void SetRelativePath([MarshalAs(UnmanagedType.LPWStr)] string pszPathRel, uint dwReserved);
        void Resolve(IntPtr hwnd, uint fFlags);
        void SetPath([MarshalAs(UnmanagedType.LPWStr)] string pszFile);
    }

    [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("0000010b-0000-0000-C000-000000000046")]
    internal interface IPersistFile
    {
        void GetClassID(out Guid pClassID);
        void IsDirty();
        void Load([MarshalAs(UnmanagedType.LPWStr)] string pszFileName, uint dwMode);
        void Save([MarshalAs(UnmanagedType.LPWStr)] string pszFileName, [MarshalAs(UnmanagedType.Bool)] bool fRemember);
        void SaveCompleted([MarshalAs(UnmanagedType.LPWStr)] string pszFileName);
        void GetCurFile([MarshalAs(UnmanagedType.LPWStr)] out string ppszFileName);
    }

    /// <summary>الملف اللي بيقراه برنامج إلغاء التثبيت من جوه مجلد التثبيت.</summary>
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

        // التسلسل هنا مصدره مولّد (source-generated) لأن النشر بيقفل الـreflection-based serialization،
        // وده اللي كان بيكسر التثبيت الصامت برسالة TypeInfoResolver.
        public static void Write(string targetDir, SetupConfig c)
        {
            var info = new UninstallInfo
            {
                id = c.id,
                name = c.name,
                version = c.version,
                entryPoint = c.entryPoint,
                shortcutName = c.ShortcutName,
                dataDir = c.dataDir,
                regApp = Installer.RegApp(c),
                regUninstall = Installer.RegUninstall(c),
                removeDataPrompt = c.removeDataPrompt,
                browserProgId = c.browser == null ? null : c.browser.progId,
                browserClientsKey = c.browser == null ? null : Browser.ClientsKey(c)
            };
            var json = JsonSerializer.Serialize(info, UninstallInfoJson.Default.UninstallInfo);
            File.WriteAllText(Path.Combine(targetDir, "uninstall.json"), json, new UTF8Encoding(false));
        }
    }

    [System.Text.Json.Serialization.JsonSerializable(typeof(UninstallInfo))]
    [System.Text.Json.Serialization.JsonSourceGenerationOptions(WriteIndented = true)]
    internal partial class UninstallInfoJson : System.Text.Json.Serialization.JsonSerializerContext { }

    /// <summary>تسجيل التطبيق كمتصفح (للمتصفح بس).</summary>
    public static class Browser
    {
        public static string ClientsKey(SetupConfig c)
        {
            return @"Software\Clients\StartMenuInternet\" + c.installDirName;
        }

        public static void Register(SetupConfig c, string exePath)
        {
            try
            {
                var progId = c.browser.progId;
                var key = ClientsKey(c);
                var command = "\"" + exePath + "\"";

                using (var k = Registry.CurrentUser.CreateSubKey(key)) k.SetValue(null, c.name);
                using (var k = Registry.CurrentUser.CreateSubKey(key + @"\shell\open\command")) k.SetValue(null, command);
                using (var k = Registry.CurrentUser.CreateSubKey(key + @"\DefaultIcon")) k.SetValue(null, exePath + ",0");
                using (var k = Registry.CurrentUser.CreateSubKey(key + @"\Capabilities"))
                {
                    k.SetValue("ApplicationName", c.name);
                    k.SetValue("ApplicationDescription", c.browser.description ?? c.tagline ?? c.name);
                    k.SetValue("ApplicationIcon", exePath + ",0");
                }
                using (var k = Registry.CurrentUser.CreateSubKey(key + @"\Capabilities\URLAssociations"))
                {
                    k.SetValue("http", progId);
                    k.SetValue("https", progId);
                }
                using (var k = Registry.CurrentUser.CreateSubKey(key + @"\Capabilities\FileAssociations"))
                {
                    k.SetValue(".html", progId);
                    k.SetValue(".htm", progId);
                }
                using (var r = Registry.CurrentUser.CreateSubKey(@"Software\RegisteredApplications"))
                    r.SetValue(c.installDirName, key + @"\Capabilities");

                using (var k = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + progId))
                    k.SetValue(null, c.name);
                using (var k = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + progId + @"\shell\open\command"))
                    k.SetValue(null, command + " \"%1\"");
                using (var k = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + progId + @"\DefaultIcon"))
                    k.SetValue(null, exePath + ",0");
                foreach (var ext in new[] { ".html", ".htm" })
                {
                    using (var k = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + ext + @"\OpenWithProgids"))
                        if (k != null) k.SetValue(progId, new byte[0], RegistryValueKind.Binary);
                }
            }
            catch { }
        }
    }
}
