using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading;
using Microsoft.Win32;

namespace ElgonadySetup
{
    /// <summary>نسخة قديمة متثبتة بمثبت مختلف (NSIS بتاع electron-builder مثلاً).</summary>
    public class LegacyInstall
    {
        public string DisplayName;
        public string InstallLocation;
        public string UninstallString;
        public RegistryHive Hive;
        public RegistryView View;
        public string RegSubKey;
        public string Why;
    }

    /// <summary>
    /// بيدوّر على نسخ قديمة متثبتة بمثبت تاني ويشيلها قبل التثبيت،
    /// عشان المستخدم ما يبقاش عنده نسختين ومدخلين في «إزالة البرامج».
    /// </summary>
    public static class Legacy
    {
        const string UninstallRoot = @"Software\Microsoft\Windows\CurrentVersion\Uninstall";

        static string Norm(string s)
        {
            if (string.IsNullOrEmpty(s)) return "";
            var sb = new StringBuilder(s.Length);
            foreach (var ch in s)
            {
                if (char.IsWhiteSpace(ch) || ch == '-' || ch == '_' || ch == '.' || ch == '(' || ch == ')' || ch == '™' || ch == '®')
                    continue;
                sb.Append(char.ToLowerInvariant(ch));
            }
            return sb.ToString();
        }

        static HashSet<string> Names(SetupConfig c)
        {
            var raw = new List<string> { c.name, c.ShortcutName, c.installDirName, c.id };
            foreach (var n in raw.ToArray())
            {
                if (string.IsNullOrWhiteSpace(n)) continue;
                raw.Add(n.Replace(" ", ""));
                raw.Add(n.Replace(" ", "-"));
                raw.Add(n.Replace(" ", "_"));
            }
            return new HashSet<string>(raw.Where(x => !string.IsNullOrWhiteSpace(x)).Select(Norm));
        }

        static bool SameDir(string a, string b)
        {
            if (string.IsNullOrWhiteSpace(a) || string.IsNullOrWhiteSpace(b)) return false;
            try
            {
                return string.Equals(Path.GetFullPath(a).TrimEnd('\\'),
                                     Path.GetFullPath(b).TrimEnd('\\'),
                                     StringComparison.OrdinalIgnoreCase);
            }
            catch { return false; }
        }

        public static List<LegacyInstall> Find(SetupConfig c)
        {
            var found = new List<LegacyInstall>();
            var names = Names(c);
            var ourDir = Installer.DefaultDir(c);
            var ourInstalled = Installer.InstalledPath(c);

            foreach (var hive in new[] { RegistryHive.CurrentUser, RegistryHive.LocalMachine })
            {
                foreach (var view in new[] { RegistryView.Registry64, RegistryView.Registry32 })
                {
                    try
                    {
                        using (var baseKey = RegistryKey.OpenBaseKey(hive, view))
                        using (var root = baseKey.OpenSubKey(UninstallRoot))
                        {
                            if (root == null) continue;
                            foreach (var sub in root.GetSubKeyNames())
                            {
                                try
                                {
                                    // مفتاحنا إحنا — مش نسخة قديمة
                                    if (hive == RegistryHive.CurrentUser &&
                                        string.Equals(sub, c.installDirName, StringComparison.OrdinalIgnoreCase))
                                        continue;

                                    using (var k = root.OpenSubKey(sub))
                                    {
                                        if (k == null) continue;
                                        var dn = k.GetValue("DisplayName") as string;
                                        if (string.IsNullOrWhiteSpace(dn)) continue;
                                        if (!names.Contains(Norm(dn))) continue;

                                        var loc = k.GetValue("InstallLocation") as string;
                                        if (SameDir(loc, ourDir) || SameDir(loc, ourInstalled)) continue;

                                        found.Add(new LegacyInstall
                                        {
                                            DisplayName = dn,
                                            InstallLocation = loc,
                                            UninstallString = k.GetValue("UninstallString") as string,
                                            Hive = hive,
                                            View = view,
                                            RegSubKey = sub,
                                            Why = "uninstall key " + hive + "\\" + UninstallRoot + "\\" + sub
                                        });
                                    }
                                }
                                catch { }
                            }
                        }
                    }
                    catch { }
                }
            }

            // المسارات المعتادة — لو المفتاح مش موجود أو مالوش InstallLocation
            try
            {
                var programs = Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs");
                var dirNames = new HashSet<string>(StringComparer.OrdinalIgnoreCase)
                {
                    c.installDirName, c.name, c.name.Replace(" ", ""), c.name.Replace(" ", "-"), c.name.Replace(" ", "_")
                };
                foreach (var d in dirNames)
                {
                    if (string.IsNullOrWhiteSpace(d)) continue;
                    var p = Path.Combine(programs, d);
                    if (!Directory.Exists(p)) continue;
                    if (SameDir(p, ourDir) || SameDir(p, ourInstalled)) continue;
                    if (!File.Exists(Path.Combine(p, c.entryPoint))) continue;
                    if (found.Any(f => SameDir(f.InstallLocation, p))) continue;
                    found.Add(new LegacyInstall
                    {
                        DisplayName = c.name,
                        InstallLocation = p,
                        Why = "conventional path " + p
                    });
                }
            }
            catch { }

            return found;
        }

        static void SplitCommand(string command, out string exe, out string args)
        {
            exe = null; args = "";
            var s = (command ?? "").Trim();
            if (s.Length == 0) return;
            if (s[0] == '"')
            {
                var end = s.IndexOf('"', 1);
                if (end > 0)
                {
                    exe = s.Substring(1, end - 1);
                    args = s.Substring(end + 1).Trim();
                    return;
                }
            }
            var sp = s.IndexOf(' ');
            if (sp < 0) { exe = s; return; }
            exe = s.Substring(0, sp);
            args = s.Substring(sp + 1).Trim();
        }

        /// <summary>بيشيل النسخة القديمة. بيرجّع null لو نجح، أو سبب الفشل.</summary>
        public static string Remove(LegacyInstall l, SetupConfig c, Action<string> log)
        {
            Log.Write("legacy-remove: " + l.Why + " | loc=" + (l.InstallLocation ?? "-") +
                      " | uninstall=" + (l.UninstallString ?? "-"));

            // ١) نشغّل مزيل التثبيت القديم صامت لو موجود (NSIS بيفهم /S)
            string exe, args;
            SplitCommand(l.UninstallString, out exe, out args);
            if (!string.IsNullOrEmpty(exe) && File.Exists(exe))
            {
                try
                {
                    var line = string.IsNullOrWhiteSpace(args) ? "/S" : args + " /S";
                    var psi = new ProcessStartInfo(exe, line)
                    {
                        UseShellExecute = false,
                        CreateNoWindow = true,
                        WorkingDirectory = Path.GetDirectoryName(exe)
                    };
                    Log.Write("legacy-uninstall-run: " + exe + " " + line);
                    var p = Process.Start(psi);
                    if (p != null && !p.WaitForExit(300000))
                    {
                        try { p.Kill(); } catch { }
                        log?.Invoke("مزيل التثبيت القديم ما خلصش في ٥ دقايق.");
                    }
                }
                catch (Exception ex)
                {
                    Log.Write("legacy-uninstall-threw: " + ex.GetType().Name + ": " + ex.Message);
                    log?.Invoke("مش قادر أشغّل مزيل التثبيت القديم.");
                }
            }

            // ٢) نستنى المجلد يختفي، وبعدين نمسح اللي فاضل
            if (!string.IsNullOrWhiteSpace(l.InstallLocation))
            {
                for (int i = 0; i < 45 && Directory.Exists(l.InstallLocation); i++) Thread.Sleep(1000);
                if (Directory.Exists(l.InstallLocation))
                {
                    try { Directory.Delete(l.InstallLocation, true); }
                    catch (Exception ex) { Log.Write("legacy-dir-delete-failed: " + ex.Message); }
                }
            }

            // ٣) مفتاح الإزالة
            if (!string.IsNullOrEmpty(l.RegSubKey))
            {
                try
                {
                    using (var baseKey = RegistryKey.OpenBaseKey(l.Hive, l.View))
                        baseKey.DeleteSubKeyTree(UninstallRoot + "\\" + l.RegSubKey, false);
                }
                catch (Exception ex) { Log.Write("legacy-key-delete-failed: " + ex.Message); }
            }

            // ٤) اختصارات قديمة (التثبيت الجديد بيعمل غيرها)
            foreach (var lnk in ShortcutPaths(c))
            {
                try { if (File.Exists(lnk)) File.Delete(lnk); } catch { }
            }

            // ٥) تحقق
            if (!string.IsNullOrWhiteSpace(l.InstallLocation) && Directory.Exists(l.InstallLocation))
                return "النسخة القديمة لسه موجودة في " + l.InstallLocation;
            return null;
        }

        static IEnumerable<string> ShortcutPaths(SetupConfig c)
        {
            var list = new List<string>();
            try
            {
                list.Add(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory),
                                      c.ShortcutName + ".lnk"));
                list.Add(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs),
                                      c.ShortcutName + ".lnk"));
            }
            catch { }
            return list;
        }

        /// <summary>بعد التثبيت: نتأكد مفيش مدخل تاني بنفس الاسم في «إزالة البرامج».</summary>
        public static List<string> Leftovers(SetupConfig c)
        {
            var list = new List<string>();
            foreach (var l in Find(c))
                list.Add((l.DisplayName ?? "?") + " — " + (l.InstallLocation ?? l.RegSubKey ?? "?"));
            return list;
        }
    }
}
