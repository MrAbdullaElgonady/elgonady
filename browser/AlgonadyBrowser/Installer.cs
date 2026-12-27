using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Runtime.InteropServices;
using System.Windows.Forms;
using Microsoft.Win32;

namespace AlgonadyBrowser
{
    /// <summary>تثبيت وإلغاء تثبيت لكل مستخدم (HKCU) — من غير صلاحيات أدمن.</summary>
    public static class Installer
    {
        public const string AppName = "متصفح الجنيدي";
        public const string Version = "0.9.13";
        public const string ExeName = "AlgonadyBrowser.exe";
        const string RegKey = @"Software\AlgonadyBrowser";
        const string UninstallKey = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\AlgonadyBrowser";

        public static string DataDir =>
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "AlgonadyBrowser");

        public static string DefaultInstallDir =>
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", "AlgonadyBrowser");

        public static string CurrentExe =>
            Environment.ProcessPath ?? Application.ExecutablePath;

        public static string InstallDir
        {
            get
            {
                try
                {
                    using (var k = Registry.CurrentUser.OpenSubKey(RegKey))
                    {
                        return k?.GetValue("InstallPath") as string;
                    }
                }
                catch { return null; }
            }
        }

        public static string InstalledVersion
        {
            get
            {
                try
                {
                    using (var k = Registry.CurrentUser.OpenSubKey(RegKey))
                    {
                        return k?.GetValue("Version") as string;
                    }
                }
                catch { return null; }
            }
        }

        public static string RunningVersion
        {
            get
            {
                try
                {
                    var v = System.Reflection.Assembly.GetExecutingAssembly().GetName().Version;
                    return v.Major + "." + v.Minor + "." + v.Build;
                }
                catch { return Version; }
            }
        }

        public static int CompareVersions(string a, string b)
        {
            int[] Parse(string v)
            {
                var parts = (v ?? "").Split('.');
                var res = new int[3];
                for (int i = 0; i < 3; i++)
                {
                    int n = 0;
                    if (i < parts.Length) int.TryParse(parts[i], out n);
                    res[i] = n;
                }
                return res;
            }
            var pa = Parse(a);
            var pb = Parse(b);
            for (int i = 0; i < 3; i++)
            {
                if (pa[i] != pb[i]) return pa[i] > pb[i] ? 1 : -1;
            }
            return 0;
        }

        public static bool IsInstalled
        {
            get
            {
                var dir = InstallDir;
                return !string.IsNullOrEmpty(dir) && File.Exists(Path.Combine(dir, ExeName));
            }
        }

        public static bool RunningFromInstall
        {
            get
            {
                var dir = InstallDir;
                if (string.IsNullOrEmpty(dir)) return false;
                try
                {
                    return string.Equals(
                        Path.GetFullPath(CurrentExe),
                        Path.GetFullPath(Path.Combine(dir, ExeName)),
                        StringComparison.OrdinalIgnoreCase);
                }
                catch { return false; }
            }
        }

        /* -------------------------------- التثبيت -------------------------------- */

        public static bool Install(string targetDir, out string error)
        {
            error = null;
            try
            {
                Directory.CreateDirectory(targetDir);
                var target = Path.Combine(targetDir, ExeName);
                var source = CurrentExe;

                if (!string.Equals(Path.GetFullPath(source), Path.GetFullPath(target), StringComparison.OrdinalIgnoreCase))
                {
                    File.Copy(source, target, true);
                }

                CreateShortcuts(target);
                RegisterAsBrowser(target);

                using (var k = Registry.CurrentUser.CreateSubKey(RegKey))
                {
                    k.SetValue("InstallPath", targetDir);
                    k.SetValue("Version", Version);
                }

                long sizeKb = 0;
                try { sizeKb = new FileInfo(target).Length / 1024; } catch { }

                using (var u = Registry.CurrentUser.CreateSubKey(UninstallKey))
                {
                    u.SetValue("DisplayName", AppName);
                    u.SetValue("DisplayVersion", Version);
                    u.SetValue("Publisher", "الجنيدي");
                    u.SetValue("DisplayIcon", target);
                    u.SetValue("InstallLocation", targetDir);
                    u.SetValue("UninstallString", "\"" + target + "\" --uninstall");
                    u.SetValue("QuietUninstallString", "\"" + target + "\" --uninstall --quiet");
                    u.SetValue("NoModify", 1, RegistryValueKind.DWord);
                    u.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                    if (sizeKb > 0) u.SetValue("EstimatedSize", (int)sizeKb, RegistryValueKind.DWord);
                }

                return true;
            }
            catch (Exception ex)
            {
                error = ex.Message;
                return false;
            }
        }

        static void CreateShortcuts(string exePath)
        {
            var desktop = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
            var programs = Environment.GetFolderPath(Environment.SpecialFolder.Programs);
            CreateShortcut(Path.Combine(desktop, AppName + ".lnk"), exePath);
            CreateShortcut(Path.Combine(programs, AppName + ".lnk"), exePath);
        }

        static void CreateShortcut(string lnkPath, string target)
        {
            try
            {
                var type = Type.GetTypeFromProgID("WScript.Shell");
                if (type == null) return;
                object shell = Activator.CreateInstance(type);
                object sc = type.InvokeMember("CreateShortcut", System.Reflection.BindingFlags.InvokeMethod,
                    null, shell, new object[] { lnkPath });
                var scType = sc.GetType();
                scType.InvokeMember("TargetPath", System.Reflection.BindingFlags.SetProperty, null, sc, new object[] { target });
                scType.InvokeMember("WorkingDirectory", System.Reflection.BindingFlags.SetProperty, null, sc,
                    new object[] { Path.GetDirectoryName(target) });
                scType.InvokeMember("IconLocation", System.Reflection.BindingFlags.SetProperty, null, sc, new object[] { target });
                scType.InvokeMember("Description", System.Reflection.BindingFlags.SetProperty, null, sc, new object[] { AppName });
                scType.InvokeMember("Save", System.Reflection.BindingFlags.InvokeMethod, null, sc, null);

                if (Marshal.IsComObject(sc)) Marshal.ReleaseComObject(sc);
                if (Marshal.IsComObject(shell)) Marshal.ReleaseComObject(shell);
            }
            catch { }
        }

        /* ----------------------------- إلغاء التثبيت ----------------------------- */

        public static void RemoveShortcuts()
        {
            try { File.Delete(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), AppName + ".lnk")); } catch { }
            try { File.Delete(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), AppName + ".lnk")); } catch { }
        }

        public static void Uninstall(bool removeData)
        {
            var dir = InstallDir;

            RemoveShortcuts();
            RemoveBrowserRegistration();

            try { Registry.CurrentUser.DeleteSubKeyTree(UninstallKey, false); } catch { }
            try { Registry.CurrentUser.DeleteSubKeyTree(RegKey, false); } catch { }

            if (removeData)
            {
                try
                {
                    if (Directory.Exists(DataDir)) Directory.Delete(DataDir, true);
                }
                catch { }
            }

            if (!string.IsNullOrEmpty(dir) && Directory.Exists(dir))
            {
                try
                {
                    // الملف شغال، فبنستنى لحد ما العملية تقفل وبعدها نمسح المجلد
                    var psi = new ProcessStartInfo("cmd.exe",
                        "/c timeout /t 2 /nobreak >nul & rmdir /s /q \"" + dir + "\"")
                    {
                        CreateNoWindow = true,
                        UseShellExecute = false
                    };
                    Process.Start(psi);
                }
                catch { }
            }
        }

        /* --------------------------- التسجيل كمتصفح ----------------------------- */

        const string ProgId = "AlgonadyBrowser.html";
        const string ClientsKey = @"Software\Clients\StartMenuInternet\AlgonadyBrowser";

        public static void RegisterAsBrowser(string exePath)
        {
            try
            {
                var command = "\"" + exePath + "\"";
                using (var c = Registry.CurrentUser.CreateSubKey(ClientsKey))
                {
                    c.SetValue(null, AppName);
                }
                using (var c = Registry.CurrentUser.CreateSubKey(ClientsKey + @"\shell\open\command"))
                {
                    c.SetValue(null, command);
                }
                using (var c = Registry.CurrentUser.CreateSubKey(ClientsKey + @"\DefaultIcon"))
                {
                    c.SetValue(null, exePath + ",0");
                }
                using (var c = Registry.CurrentUser.CreateSubKey(ClientsKey + @"\Capabilities"))
                {
                    c.SetValue("ApplicationName", AppName);
                    c.SetValue("ApplicationDescription", "متصفح الجنيدي — متصفح عربي كامل");
                    c.SetValue("ApplicationIcon", exePath + ",0");
                }
                using (var c = Registry.CurrentUser.CreateSubKey(ClientsKey + @"\Capabilities\URLAssociations"))
                {
                    c.SetValue("http", ProgId);
                    c.SetValue("https", ProgId);
                }
                using (var c = Registry.CurrentUser.CreateSubKey(ClientsKey + @"\Capabilities\FileAssociations"))
                {
                    c.SetValue(".html", ProgId);
                    c.SetValue(".htm", ProgId);
                }
                using (var r = Registry.CurrentUser.CreateSubKey(@"Software\RegisteredApplications"))
                {
                    r.SetValue("AlgonadyBrowser", ClientsKey + @"\Capabilities");
                }
                using (var c = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + ProgId))
                {
                    c.SetValue(null, "متصفح الجنيدي — صفحة");
                }
                using (var c = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + ProgId + @"\shell\open\command"))
                {
                    c.SetValue(null, command + " \"%1\"");
                }
                using (var c = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + ProgId + @"\DefaultIcon"))
                {
                    c.SetValue(null, exePath + ",0");
                }
                foreach (var ext in new[] { ".html", ".htm" })
                {
                    using (var c = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + ext + @"\OpenWithProgids"))
                    {
                        if (c != null) c.SetValue(ProgId, new byte[0], RegistryValueKind.Binary);
                    }
                }
            }
            catch { }
        }

        public static void RemoveBrowserRegistration()
        {
            try { Registry.CurrentUser.DeleteSubKeyTree(ClientsKey, false); } catch { }
            try { Registry.CurrentUser.DeleteSubKeyTree(@"Software\Classes\" + ProgId, false); } catch { }
            try
            {
                using (var r = Registry.CurrentUser.OpenSubKey(@"Software\RegisteredApplications", true))
                {
                    r?.DeleteValue("AlgonadyBrowser", false);
                }
            }
            catch { }
        }

        public static bool IsDefaultBrowser
        {
            get
            {
                try
                {
                    using (var k = Registry.CurrentUser.OpenSubKey(
                        @"Software\Microsoft\Windows\Shell\Associations\UrlAssociations\https\UserChoice"))
                    {
                        var v = k?.GetValue("ProgId") as string;
                        return string.Equals(v, ProgId, StringComparison.OrdinalIgnoreCase);
                    }
                }
                catch { return false; }
            }
        }

        public static void OpenDefaultAppsSettings()
        {
            try { Process.Start(new ProcessStartInfo("ms-settings:defaultapps") { UseShellExecute = true }); }
            catch { }
        }

        public static void LaunchInstalled()
        {
            try
            {
                var exe = Path.Combine(InstallDir ?? DefaultInstallDir, ExeName);
                if (File.Exists(exe))
                {
                    Process.Start(new ProcessStartInfo(exe) { UseShellExecute = true, WorkingDirectory = Path.GetDirectoryName(exe) });
                }
            }
            catch { }
        }
    }

    /// <summary>شاشة التثبيت اللي بتظهر أول مرة.</summary>
    public class InstallForm : Form
    {
        public bool InstallRequested { get; private set; }
        public bool ContinueWithoutInstall { get; private set; }

        readonly TextBox txtPath;
        readonly Label lblStatus;
        readonly Button btnInstall;
        readonly Button btnPortable;

        readonly bool updateMode;
        readonly string installedVersion;

        public InstallForm() : this(false, null) { }

        public InstallForm(bool updateMode, string installedVersion)
        {
            this.updateMode = updateMode;
            this.installedVersion = installedVersion;
            Text = updateMode ? "تحديث " + Installer.AppName : "تثبيت " + Installer.AppName;
            Width = 580;
            Height = 430;
            StartPosition = FormStartPosition.CenterScreen;
            FormBorderStyle = FormBorderStyle.FixedDialog;
            MaximizeBox = false;
            MinimizeBox = false;
            RightToLeft = RightToLeft.Yes;
            RightToLeftLayout = true;
            BackColor = Color.FromArgb(250, 247, 240);
            Font = new Font("Segoe UI", 9.5f);
            try { Icon = Icon.ExtractAssociatedIcon(Installer.CurrentExe); } catch { }

            var logo = new PictureBox
            {
                Width = 72,
                Height = 72,
                Left = 240,
                Top = 26,
                SizeMode = PictureBoxSizeMode.Zoom
            };
            logo.Image = Icons.Get("logo-64", 64);
            Controls.Add(logo);

            var title = new Label
            {
                Text = updateMode ? "تحديث المتصفح" : "متصفح الجنيدي",
                Font = new Font("Segoe UI", 20f, FontStyle.Bold),
                ForeColor = Color.FromArgb(11, 61, 46),
                AutoSize = false,
                Width = 520,
                Height = 44,
                Left = 20,
                Top = 108,
                TextAlign = ContentAlignment.MiddleCenter
            };
            Controls.Add(title);

            var sub = new Label
            {
                Text = updateMode
                    ? "عندك " + (installedVersion ?? "نسخة أقدم") + " وهتثبت " + Installer.RunningVersion +
                      ".\nالإشارات والتاريخ والإعدادات هتفضل زي ما هي."
                    : "ثبّت المتصفح عشان يبقى في قائمة ابدأ وعلى سطح المكتب، ويظهر في «إضافة وإزالة البرامج».",
                ForeColor = Color.FromArgb(108, 122, 115),
                AutoSize = false,
                Width = 500,
                Height = 44,
                Left = 30,
                Top = 152,
                TextAlign = ContentAlignment.MiddleCenter
            };
            Controls.Add(sub);

            var pathLabel = new Label
            {
                Text = "مكان التثبيت",
                ForeColor = Color.FromArgb(108, 122, 115),
                AutoSize = true,
                Left = 30,
                Top = 208
            };
            Controls.Add(pathLabel);

            txtPath = new TextBox
            {
                Left = 30,
                Top = 230,
                Width = 430,
                Height = 30,
                Text = updateMode ? (Installer.InstallDir ?? Installer.DefaultInstallDir) : Installer.DefaultInstallDir,
                ReadOnly = updateMode,
                RightToLeft = RightToLeft.No
            };
            Controls.Add(txtPath);

            var browse = new Button { Text = "تغيير", Left = 468, Top = 229, Width = 72, Height = 30 };
            browse.Click += (s, e) =>
            {
                using (var dlg = new FolderBrowserDialog())
                {
                    dlg.Description = "اختار مكان التثبيت";
                    if (dlg.ShowDialog(this) == DialogResult.OK) txtPath.Text = dlg.SelectedPath;
                }
            };
            Controls.Add(browse);

            btnInstall = new Button
            {
                Text = updateMode ? "تحديث" : "تثبيت",
                Left = 30,
                Top = 288,
                Width = 200,
                Height = 42,
                BackColor = Color.FromArgb(11, 122, 72),
                ForeColor = Color.White,
                FlatStyle = FlatStyle.Flat,
                Font = new Font("Segoe UI", 11f, FontStyle.Bold)
            };
            btnInstall.FlatAppearance.BorderSize = 0;
            btnInstall.Click += (s, e) => DoInstall();
            Controls.Add(btnInstall);

            btnPortable = new Button
            {
                Text = updateMode ? "إلغاء" : "تشغيل من غير تثبيت",
                Left = 246,
                Top = 288,
                Width = 200,
                Height = 42,
                BackColor = Color.FromArgb(243, 238, 226),
                ForeColor = Color.FromArgb(11, 61, 46),
                FlatStyle = FlatStyle.Flat
            };
            btnPortable.FlatAppearance.BorderSize = 1;
            btnPortable.Click += (s, e) =>
            {
                if (!updateMode) ContinueWithoutInstall = true;
                DialogResult = DialogResult.Cancel;
                Close();
            };
            Controls.Add(btnPortable);

            lblStatus = new Label
            {
                AutoSize = false,
                Width = 510,
                Height = 40,
                Left = 30,
                Top = 340,
                ForeColor = Color.FromArgb(176, 58, 46),
                TextAlign = ContentAlignment.MiddleRight
            };
            Controls.Add(lblStatus);
        }

        void DoInstall()
        {
            var dir = txtPath.Text.Trim();
            if (string.IsNullOrWhiteSpace(dir))
            {
                lblStatus.Text = "اكتب مكان التثبيت الأول.";
                return;
            }

            btnInstall.Enabled = false;
            lblStatus.ForeColor = Color.FromArgb(108, 122, 115);
            lblStatus.Text = "جاري التثبيت...";
            Application.DoEvents();

            string error;
            if (!Installer.Install(dir, out error))
            {
                lblStatus.ForeColor = Color.FromArgb(176, 58, 46);
                lblStatus.Text = "التثبيت فشل: " + error;
                btnInstall.Enabled = true;
                return;
            }

            InstallRequested = true;
            lblStatus.Text = "تم التثبيت. بفتح النسخة المثبتة...";
            var ask = MessageBox.Show(
                "تم التثبيت.\n\nتحب تخليه المتصفح الافتراضي؟ هفتحلك صفحة إعدادات ويندوز وتختاره بنفسك من هناك (ويندوز مش بيسمح بالتعيين التلقائي).",
                "المتصفح الافتراضي", MessageBoxButtons.YesNo, MessageBoxIcon.Question);
            if (ask == DialogResult.Yes) Installer.OpenDefaultAppsSettings();
            Application.DoEvents();
            Installer.LaunchInstalled();
            DialogResult = DialogResult.OK;
            Close();
        }
    }
}
