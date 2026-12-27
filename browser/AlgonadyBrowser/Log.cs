using System;
using System.IO;
using System.Linq;
using System.Text;

namespace AlgonadyBrowser
{
    /// <summary>سجل أخطاء بسيط في ملف — عشان نعرف إيه اللي بيحصل على جهاز المستخدم.</summary>
    public static class Log
    {
        static readonly object Gate = new object();

        public static string FilePath =>
            Path.Combine(Store.Dir ?? Path.GetTempPath(), "logs", "app.log");

        public static string CrashPath =>
            Path.Combine(Store.Dir ?? Path.GetTempPath(), "logs", "crash.log");

        /// <summary>العنوان المفتوح حاليًا — بيتسجل مع أي كراش عشان نعرف الصفحة اللي وقع عندها.</summary>
        public static Func<string> UrlProvider;

        public static void Write(string tag, string message)
        {
            try
            {
                lock (Gate)
                {
                    var dir = Path.GetDirectoryName(FilePath);
                    if (!Directory.Exists(dir)) Directory.CreateDirectory(dir);
                    var fi = new FileInfo(FilePath);
                    if (fi.Exists && fi.Length > 1024 * 1024) fi.Delete();
                    File.AppendAllText(FilePath,
                        DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + " [" + tag + "] " + message + Environment.NewLine,
                        Encoding.UTF8);
                }
            }
            catch { }
        }

        public static void Crash(string kind, string context, Exception ex)
        {
            try
            {
                lock (Gate)
                {
                    var path = CrashPath;
                    var dir = Path.GetDirectoryName(path);
                    if (!Directory.Exists(dir)) Directory.CreateDirectory(dir);
                    var fi = new FileInfo(path);
                    if (fi.Exists && fi.Length > 2 * 1024 * 1024) fi.Delete();

                    var sb = new StringBuilder();
                    sb.AppendLine("===== " + DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + " =====");
                    sb.AppendLine("kind: " + kind);
                    string url = "";
                    try { if (UrlProvider != null) url = UrlProvider() ?? ""; } catch { }
                    if (!string.IsNullOrEmpty(url)) sb.AppendLine("url: " + url);
                    if (!string.IsNullOrEmpty(context)) sb.AppendLine("context: " + context);
                    sb.AppendLine("version: " + Installer.RunningVersion);
                    if (ex != null) sb.AppendLine(ex.ToString());
                    sb.AppendLine();
                    File.AppendAllText(path, sb.ToString(), Encoding.UTF8);
                }
            }
            catch { }
        }

        public static string CrashTail(int lines)
        {
            try
            {
                if (!File.Exists(CrashPath)) return "";
                var all = File.ReadAllLines(CrashPath);
                if (all.Length <= lines) return string.Join(Environment.NewLine, all);
                return string.Join(Environment.NewLine, all.Skip(all.Length - lines));
            }
            catch { return ""; }
        }

        /// <summary>أثر خطوة — عشان لو البرنامج مات نعرف آخر حاجة اتعملت.</summary>
        public static void Step(string message) { Write("step", message); }

        public static void Exception(string tag, Exception ex)
        {
            Write(tag, ex == null ? "null" : (ex.GetType().Name + ": " + ex.Message + " | " + ex.StackTrace));
        }

        public static void Install()
        {
            AppDomain.CurrentDomain.UnhandledException += (s, e) =>
            {
                var ex = e.ExceptionObject as Exception;
                Exception("unhandled", ex);
                Crash("AppDomain.UnhandledException", e.IsTerminating ? "terminating" : "", ex);
            };
            System.Windows.Forms.Application.ThreadException += (s, e) =>
            {
                Exception("ui-thread", e.Exception);
                Crash("Application.ThreadException", "", e.Exception);
            };
            System.Threading.Tasks.TaskScheduler.UnobservedTaskException += (s, e) =>
            {
                Exception("task", e.Exception);
                Crash("UnobservedTaskException", "", e.Exception);
                try { e.SetObserved(); } catch { }
            };
        }
    }
}
