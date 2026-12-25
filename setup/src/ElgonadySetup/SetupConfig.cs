using System;
using System.IO;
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

        public const string Magic = "ELGNSETUP1";
        public const int FooterSize = 9 + 48;

        public string ShortcutName
        {
            get { return string.IsNullOrWhiteSpace(shortcutName) ? name : shortcutName; }
        }

        public string PublisherName
        {
            get { return string.IsNullOrWhiteSpace(publisher) ? "الجنيدي" : publisher; }
        }

        public static SetupConfig Load()
        {
            try
            {
                var path = Environment.ProcessPath;
                if (string.IsNullOrEmpty(path) || !File.Exists(path)) return null;

                using (var fs = File.OpenRead(path))
                {
                    if (fs.Length < FooterSize + 2) return null;
                    fs.Seek(-FooterSize, SeekOrigin.End);
                    var buf = ReadExactly(fs, FooterSize);
                    if (buf == null) return null;
                    if (Encoding.ASCII.GetString(buf, 0, 9) != Magic) return null;

                    long payloadOffset = BitConverter.ToInt64(buf, 9);
                    long payloadLength = BitConverter.ToInt64(buf, 17);
                    long iconOffset = BitConverter.ToInt64(buf, 25);
                    long iconLength = BitConverter.ToInt64(buf, 33);
                    long configOffset = BitConverter.ToInt64(buf, 41);
                    long configLength = BitConverter.ToInt64(buf, 49);

                    if (configOffset <= 0 || configLength <= 0 || configOffset + configLength > fs.Length)
                    {
                        Log.Write("footer/config offsets out of range: " + configOffset + "/" + configLength);
                        return null;
                    }

                    fs.Seek(configOffset, SeekOrigin.Begin);
                    var json = ReadExactly(fs, (int)configLength);
                    if (json == null)
                    {
                        Log.Write("could not read config bytes");
                        return null;
                    }

                    var cfg = JsonSerializer.Deserialize(json, SetupJson.Default.SetupConfig);
                    if (cfg == null) return null;
                    cfg.PayloadOffset = payloadOffset;
                    cfg.PayloadLength = payloadLength;
                    cfg.IconOffset = iconOffset;
                    cfg.IconLength = iconLength;
                    cfg.SelfPath = path;
                    if (string.IsNullOrWhiteSpace(cfg.entryPoint) || string.IsNullOrWhiteSpace(cfg.installDirName))
                    {
                        Log.Write("config missing entryPoint/installDirName");
                        return null;
                    }
                    return cfg;
                }
            }
            catch (Exception ex)
            {
                Log.Write("config load failed: " + ex);
                return null;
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
                    var buf = new byte[IconLength];
                    int read = 0;
                    while (read < buf.Length)
                    {
                        int n = fs.Read(buf, read, buf.Length - read);
                        if (n <= 0) break;
                        read += n;
                    }
                    return read == buf.Length ? buf : null;
                }
            }
            catch { return null; }
        }
    }
}
