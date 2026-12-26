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
            try
            {
                return Run(args);
            }
            catch (Exception ex)
            {
                Log.Write("fatal: " + ex);
                try
                {
                    ApplicationConfiguration.Initialize();
                    Theme.Init();
                    Application.Run(new FatalForm("حصل خطأ في المثبت.\nالتفاصيل في: " + Log.Path_));
                }
                catch { }
                return 4;
            }
        }

        static int Run(string[] args)
        {
            ApplicationConfiguration.Initialize();
            Theme.Init();

            var cfg = SetupConfig.Load();
            Log.Write("start: cfg=" + (cfg == null ? "null" : cfg.name + " " + cfg.version) + " args=" + string.Join(" ", args));
            if (cfg == null)
            {
                Log.Write("setup: config missing or broken, showing error screen");
                Application.Run(new FatalForm("ملف التثبيت ناقص أو تالف.\nنزّل المثبت تاني."));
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
            Log.Write("screenshot -> " + path);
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
                Log.Write("screenshot failed: " + ex);
                try { File.WriteAllText(path + ".error.txt", ex.ToString()); } catch { }
                return 3;
            }
        }

        static int SilentInstall(SetupConfig cfg, string dir)
        {
            var error = Installer.Install(cfg, dir, null, m => Log.Write("install-warn: " + m));
            Log.Write("silent install -> " + dir + " : " + (error == null ? "OK" : "FAIL " + error));
            return error == null ? 0 : 1;
        }
    }
}
