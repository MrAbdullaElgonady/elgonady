using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;
using System.Threading;
using System.Windows.Forms;

namespace ElgonadySetup
{
    internal static class Program
    {
        [STAThread]
        static int Main(string[] args)
        {
            ApplicationConfiguration.Initialize();
            Theme.Init();

            var cfg = SetupConfig.Load();
            if (cfg == null)
            {
                MessageBox.Show("ملف التثبيت ناقص أو تالف. نزّل المثبت تاني.", "خطأ",
                    MessageBoxButtons.OK, MessageBoxIcon.Error);
                return 2;
            }

            var screenshot = Value(args, "--screenshot");
            if (screenshot != null) return TakeScreenshot(cfg, screenshot);

            var silent = Value(args, "--silent-install");
            if (silent != null) return SilentInstall(cfg, silent);

            Application.Run(new SetupForm(cfg));
            return 0;
        }

        static string Value(string[] args, string flag)
        {
            for (int i = 0; i < args.Length; i++)
            {
                if (string.Equals(args[i], flag, StringComparison.OrdinalIgnoreCase))
                    return i + 1 < args.Length ? args[i + 1] : "";
                if (args[i].StartsWith(flag + "=", StringComparison.OrdinalIgnoreCase))
                    return args[i].Substring(flag.Length + 1);
            }
            return null;
        }

        /// <summary>يرسم الشاشة ويحفظها صورة — للتحقق البصري في البناء الآلي.</summary>
        static int TakeScreenshot(SetupConfig cfg, string path)
        {
            try
            {
                var form = new SetupForm(cfg)
                {
                    StartPosition = FormStartPosition.Manual,
                    Location = new Point(-4000, -4000),
                    ShowInTaskbar = false
                };
                form.Show();
                for (int i = 0; i < 24; i++)
                {
                    Application.DoEvents();
                    Thread.Sleep(40);
                }
                using (var bmp = new Bitmap(form.Width, form.Height))
                {
                    form.DrawToBitmap(bmp, new Rectangle(0, 0, form.Width, form.Height));
                    bmp.Save(path, ImageFormat.Png);
                }
                form.Close();
                return 0;
            }
            catch (Exception ex)
            {
                try { File.WriteAllText(path + ".error.txt", ex.ToString()); } catch { }
                return 3;
            }
        }

        static int SilentInstall(SetupConfig cfg, string dir)
        {
            var error = Installer.Install(cfg, dir, null);
            var log = Path.Combine(Path.GetTempPath(), "elgonady-setup-silent.log");
            try
            {
                File.AppendAllText(log, DateTime.Now.ToString("s") + " -> " + dir + " : " +
                    (error == null ? "OK" : "FAIL " + error) + Environment.NewLine);
            }
            catch { }
            return error == null ? 0 : 1;
        }
    }
}
