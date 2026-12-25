using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Text;
using System.Text.Json;

namespace ElgonadySetup
{
    public class BrowserConfig
    {
        public string progId { get; set; }
        public string description { get; set; }
    }

    [System.Text.Json.Serialization.JsonSerializable(typeof(SetupConfig))]
    [System.Text.Json.Serialization.JsonSerializable(typeof(BrowserConfig))]
    internal partial class SetupJson : System.Text.Json.Serialization.JsonSerializerContext { }

    /// <summary>بيانات التطبيق اللي المثبت بيحمله في آخره، مع مواضع المحتوى.</summary>
    public class SetupConfig
    {
        public string id { get; set; }
        public string name { get; set; }
        public string tagline { get; set; }
        public string version { get; set; }
        public string publisher { get; set; }
        public string installDirName { get; set; }
        public string entryPoint { get; set; }
        public string shortcutName { get; set; }
        public string dataDir { get; set; }
        public bool offerDefaultApps { get; set; }
        public bool launchAfterInstall { get; set; }
        public bool removeDataPrompt { get; set; }
        public BrowserConfig browser { get; set; }

        public long PayloadOffset;
        public long PayloadLength;
        public long IconOffset;
        public long IconLength;
        public string SelfPath;

        // ٩ بايت بالظبط عن قصد: payloadOffset بيبدأ عند البايت ٩
        public const string Magic = "ELGNSETUP";
        public const int FooterSize = 9 + 48;

        public string ShortcutName
        {
            get { return string.IsNullOrWhiteSpace(shortcutName) ? name : shortcutName; }
        }

        public string PublisherName
        {
            get { return string.IsNullOrWhiteSpace(publisher) ? "الجنيدي" : publisher; }
        }

        static IEnumerable<string> CandidatePaths()
        {
            var list = new List<string>();
            try { var p = Environment.ProcessPath; if (!string.IsNullOrEmpty(p)) list.Add(p); } catch { }
            try
            {
                var p = Process.GetCurrentProcess().MainModule == null ? null : Process.GetCurrentProcess().MainModule.FileName;
                if (!string.IsNullOrEmpty(p)) list.Add(p);
            }
            catch { }
            try { var p = Assembly.GetEntryAssembly() == null ? null : Assembly.GetEntryAssembly().Location; if (!string.IsNullOrEmpty(p)) list.Add(p); } catch { }
            try
            {
                var dir = AppContext.BaseDirectory;
                if (!string.IsNullOrEmpty(dir))
                {
                    list.Add(Path.Combine(dir, "ElgonadySetup.exe"));
                    list.Add(Path.Combine(dir, "ElgonadySetup"));
                }
            }
            catch { }
            return list.Where(p => !string.IsNullOrEmpty(p)).Distinct(StringComparer.OrdinalIgnoreCase);
        }

        public static SetupConfig Load()
        {
            foreach (var path in CandidatePaths())
            {
                try
                {
                    if (!File.Exists(path)) { Log.Write("load: no file at " + path); continue; }
                    var cfg = TryLoadFrom(path);
                    if (cfg != null) return cfg;
                }
                catch (Exception ex)
                {
                    Log.Write("load: " + path + " threw " + ex.GetType().Name + ": " + ex.Message);
                }
            }
            Log.Write("load: gave up, no candidate had a valid footer");
            return null;
        }

        static SetupConfig TryLoadFrom(string path)
        {
            using (var fs = File.OpenRead(path))
            {
                Log.Write("load: " + path + " length=" + fs.Length);
                if (fs.Length < FooterSize + 2) { Log.Write("load: file too small"); return null; }

                fs.Seek(-FooterSize, SeekOrigin.End);
                var buf = ReadExactly(fs, FooterSize);
                if (buf == null) { Log.Write("load: could not read the footer"); return null; }

                var magic = Encoding.ASCII.GetString(buf, 0, 9);
                if (magic != Magic) { Log.Write("load: footer magic mismatch (" + magic + ")"); return null; }

                long payloadOffset = BitConverter.ToInt64(buf, 9);
                long payloadLength = BitConverter.ToInt64(buf, 17);
                long iconOffset = BitConverter.ToInt64(buf, 25);
                long iconLength = BitConverter.ToInt64(buf, 33);
                long configOffset = BitConverter.ToInt64(buf, 41);
                long configLength = BitConverter.ToInt64(buf, 49);
                Log.Write("load: payload=" + payloadOffset + "+" + payloadLength +
                          " icon=" + iconOffset + "+" + iconLength +
                          " config=" + configOffset + "+" + configLength);

                if (configOffset <= 0 || configLength <= 0 || configOffset + configLength > fs.Length)
                {
                    Log.Write("load: config offsets out of range");
                    return null;
                }

                fs.Seek(configOffset, SeekOrigin.Begin);
                var json = ReadExactly(fs, (int)configLength);
                if (json == null) { Log.Write("load: could not read the config bytes"); return null; }
                Log.Write("load: config bytes=" + json.Length);

                SetupConfig cfg = null;
                try
                {
                    cfg = JsonSerializer.Deserialize(json, SetupJson.Default.SetupConfig);
                }
                catch (Exception ex)
                {
                    Log.Write("load: json failed: " + ex.GetType().Name + ": " + ex.Message);
                    return null;
                }

                if (cfg == null) { Log.Write("load: json produced null"); return null; }
                if (string.IsNullOrWhiteSpace(cfg.entryPoint) || string.IsNullOrWhiteSpace(cfg.installDirName))
                {
                    Log.Write("load: config missing entryPoint/installDirName");
                    return null;
                }

                cfg.PayloadOffset = payloadOffset;
                cfg.PayloadLength = payloadLength;
                cfg.IconOffset = iconOffset;
                cfg.IconLength = iconLength;
                cfg.SelfPath = path;
                Log.Write("load: ok " + cfg.name + " " + cfg.version);
                return cfg;
            }
        }

        static byte[] ReadExactly(FileStream fs, int count)
        {
            var buf = new byte[count];
            int read = 0;
            while (read < count)
            {
                int n = fs.Read(buf, read, count - read);
                if (n <= 0) return null;
                read += n;
            }
            return buf;
        }

        public byte[] ReadIcon()
        {
            if (IconLength <= 0) return null;
            try
            {
                using (var fs = File.OpenRead(SelfPath))
                {
                    fs.Seek(IconOffset, SeekOrigin.Begin);
                    return ReadExactly(fs, (int)IconLength);
                }
            }
            catch { return null; }
        }
    }
}
