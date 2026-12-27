using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace AlgonadyBrowser
{
    public class Settings
    {
        public string SearchEngine { get; set; } = "google";
        public bool Adblock { get; set; } = true;
        public bool DarkMode { get; set; } = false;
        public int FontSize { get; set; } = 100;
        public string HomePage { get; set; } = "";
        public bool GpuEnabled { get; set; } = true;
    }

    public class HistoryItem
    {
        public string Id { get; set; }
        public string Url { get; set; }
        public string Title { get; set; }
        public long Ts { get; set; }
    }

    public class Bookmark
    {
        public string Id { get; set; }
        public string Url { get; set; }
        public string Title { get; set; }
        public string Folder { get; set; } = "";
        public long Added { get; set; }
    }

    public class ShortcutItem
    {
        public string Id { get; set; }
        public string Url { get; set; }
        public string Title { get; set; }
    }

    public class DownloadItem
    {
        public string Id { get; set; }
        public string FileName { get; set; }
        public string Url { get; set; }
        public string Path { get; set; }
        public long Total { get; set; }
        public long Received { get; set; }
        public string State { get; set; } = "progressing";
        public long Started { get; set; }
    }

    public class AppData
    {
        public Settings Settings { get; set; } = new Settings();
        public List<HistoryItem> History { get; set; } = new List<HistoryItem>();
        public List<Bookmark> Bookmarks { get; set; } = new List<Bookmark>();
        public List<ShortcutItem> Shortcuts { get; set; } = new List<ShortcutItem>();
        public List<DownloadItem> Downloads { get; set; } = new List<DownloadItem>();
        public Dictionary<string, string> SitePermissions { get; set; } = new Dictionary<string, string>();
        public List<string> LastSession { get; set; } = new List<string>();
    }

    public static class Store
    {
        public static string Dir { get; private set; }
        public static string DataFile { get; private set; }
        public static AppData Data { get; private set; } = new AppData();

        static readonly JsonSerializerOptions JsonOpts = new JsonSerializerOptions
        {
            WriteIndented = false,
            Encoder = System.Text.Encodings.Web.JavaScriptEncoder.UnsafeRelaxedJsonEscaping,
            PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
            PropertyNameCaseInsensitive = true,
            DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull
        };

        static void SeedDefaults()
        {
            if (Data.Shortcuts != null && Data.Shortcuts.Count > 0) return;
            Data.Shortcuts = new List<ShortcutItem>
            {
                new ShortcutItem { Id = NewId("s"), Title = "المنصة", Url = "https://elgonady.com/apps/platform" },
                new ShortcutItem { Id = NewId("s"), Title = "نور", Url = "https://elgonady.com/apps/noor" },
                new ShortcutItem { Id = NewId("s"), Title = "وتر", Url = "https://elgonady.com/apps/watr" },
                new ShortcutItem { Id = NewId("s"), Title = "لمحة", Url = "https://elgonady.com/apps/lamha" },
                new ShortcutItem { Id = NewId("s"), Title = "يوتيوب", Url = "https://www.youtube.com" },
                new ShortcutItem { Id = NewId("s"), Title = "فيسبوك", Url = "https://www.facebook.com" }
            };
            Save();
        }

        public static void Load()
        {
            Dir = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "AlgonadyBrowser");
            Directory.CreateDirectory(Dir);
            DataFile = Path.Combine(Dir, "data.json");
            try
            {
                if (File.Exists(DataFile))
                {
                    var json = File.ReadAllText(DataFile);
                    var loaded = JsonSerializer.Deserialize<AppData>(json, JsonOpts);
                    if (loaded != null)
                    {
                        Data = loaded;
                        if (Data.Settings == null) Data.Settings = new Settings();
                        if (Data.History == null) Data.History = new List<HistoryItem>();
                        if (Data.Bookmarks == null) Data.Bookmarks = new List<Bookmark>();
                        if (Data.Shortcuts == null) Data.Shortcuts = new List<ShortcutItem>();
                        if (Data.Downloads == null) Data.Downloads = new List<DownloadItem>();
                        if (Data.SitePermissions == null) Data.SitePermissions = new Dictionary<string, string>();
                        if (Data.LastSession == null) Data.LastSession = new List<string>();
                    }
                }
            }
            catch
            {
                Data = new AppData();
            }
            SeedDefaults();
        }

        public static void Save()
        {
            try
            {
                var json = JsonSerializer.Serialize(Data, JsonOpts);
                File.WriteAllText(DataFile, json);
            }
            catch
            {
                // الحفظ مش حرج: لو فشل منسقطش التطبيق
            }
        }

        public static string NewId(string prefix)
        {
            return prefix + "-" + Guid.NewGuid().ToString("n").Substring(0, 12);
        }

        public static void AddHistory(string url, string title)
        {
            if (string.IsNullOrEmpty(url)) return;
            if (!url.StartsWith("http")) return;
            if (url.StartsWith("https://jb.local")) return;
            var first = Data.History.FirstOrDefault();
            if (first != null && first.Url == url)
            {
                first.Ts = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
                if (!string.IsNullOrEmpty(title)) first.Title = title;
                Save();
                return;
            }
            Data.History.Insert(0, new HistoryItem
            {
                Id = NewId("h"),
                Url = url,
                Title = string.IsNullOrEmpty(title) ? url : title,
                Ts = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()
            });
            if (Data.History.Count > 3000) Data.History.RemoveRange(3000, Data.History.Count - 3000);
            Save();
        }

        public static bool IsBookmarked(string url)
        {
            return Data.Bookmarks.Any(b => b.Url == url);
        }
    }
}
