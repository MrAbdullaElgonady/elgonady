using System;
using System.Linq;
using System.Windows.Forms;

namespace AlgonadyBrowser
{
    internal static class Program
    {
        [STAThread]
        static void Main(string[] args)
        {
            ApplicationConfiguration.Initialize();
            Application.SetUnhandledExceptionMode(UnhandledExceptionMode.CatchException);
            Log.Install();
            Log.Crash("start", "بدء التشغيل " + Installer.RunningVersion, null);

            var uninstall = args.Any(a => a.Equals("--uninstall", StringComparison.OrdinalIgnoreCase));
            var quiet = args.Any(a => a.Equals("--quiet", StringComparison.OrdinalIgnoreCase));
            if (uninstall)
            {
                RunUninstall(quiet);
                return;
            }

            Store.Load();
            Log.Write("start", "النسخة " + Installer.RunningVersion + " | " + Environment.OSVersion);

            string startupUrl = args.FirstOrDefault(a =>
                !string.IsNullOrEmpty(a) && (a.StartsWith("http://") || a.StartsWith("https://")));

            var installed = Installer.IsInstalled;
            var fromInstall = Installer.RunningFromInstall;

            if (!installed)
            {
                // أول مرة: شاشة تثبيت
                using (var form = new InstallForm())
                {
                    form.ShowDialog();
                    if (form.InstallRequested) return;        // النسخة المثبتة اتفتحت خلاص
                    if (!form.ContinueWithoutInstall) return; // المستخدم قفل الشاشة
                }
            }
            else if (!fromInstall)
            {
                // فيه نسخة متثبتة، واللي بيتشغّل ده ملف تاني (تنزيل جديد مثلًا)
                var compare = Installer.CompareVersions(Installer.RunningVersion, Installer.InstalledVersion);

                if (compare > 0)
                {
                    using (var form = new InstallForm(true, Installer.InstalledVersion))
                    {
                        form.ShowDialog();
                        if (form.InstallRequested) return; // التحديث اتعمل والنسخة الجديدة اتفتحت
                        return;                            // إلغاء التحديث
                    }
                }

                if (compare < 0)
                {
                    MessageBox.Show(
                        "فيه نسخة أحدث متاحة على الجهاز: " + Installer.InstalledVersion + ".\n\n" +
                        "افتح المتصفح من الاختصار اللي على سطح المكتب أو قائمة ابدأ عشان تستخدم أحدث نسخة.",
                        "متصفح الجنيدي", MessageBoxButtons.OK, MessageBoxIcon.Information);
                }
                // نفس النسخة: بيفتح عادي
            }

            Application.Run(new MainForm(startupUrl));
        }

        static void RunUninstall(bool quiet)
        {
            if (!Installer.IsInstalled) return;

            var removeData = false;
            if (!quiet)
            {
                var answer = MessageBox.Show(
                    "هيتم إزالة «متصفح الجنيدي» من الجهاز: الملفات والاختصارات.\n\n" +
                    "تحب تمسح كمان بياناتك (الإشارات والتاريخ والإعدادات)؟",
                    "إلغاء تثبيت متصفح الجنيدي",
                    MessageBoxButtons.YesNoCancel, MessageBoxIcon.Question);

                if (answer == DialogResult.Cancel) return;
                removeData = answer == DialogResult.Yes;
            }

            Installer.Uninstall(removeData);

            if (!quiet)
            {
                MessageBox.Show("تم إلغاء التثبيت.", "متصفح الجنيدي",
                    MessageBoxButtons.OK, MessageBoxIcon.Information);
            }
        }
    }
}
