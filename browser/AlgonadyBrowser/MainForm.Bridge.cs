using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.Json;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace AlgonadyBrowser
{
    public partial class MainForm
    {
        readonly Dictionary<string, CoreWebView2DownloadOperation> liveDownloads = new Dictionary<string, CoreWebView2DownloadOperation>();
        DateTime lastDownloadBroadcast = DateTime.MinValue;

        /* ------------------------------ إنشاء المحرك ----------------------------- */

        async Task<WebView2> EnsureViewAsync(BrowserTab tab)
        {
            if (tab.View != null) return tab.View;

            var view = new WebView2 { Dock = DockStyle.Fill, Visible = false };
            contentHost.Controls.Add(view);
            await view.EnsureCoreWebView2Async(env);

            tab.View = view;
            WireCore(tab, view.CoreWebView2);
            ApplySettingsTo(view.CoreWebView2);

            if (ReferenceEquals(tab, active))
            {
                view.Visible = true;
                view.BringToFront();
            }
            return view;
        }

        void ApplySettingsTo(CoreWebView2 core)
        {
            try
            {
                core.Profile.PreferredColorScheme = Store.Data.Settings.DarkMode
                    ? CoreWebView2PreferredColorScheme.Dark
                    : CoreWebView2PreferredColorScheme.Light;
            }
            catch { }
            try
            {
                core.Settings.AreDevToolsEnabled = true;
                core.Settings.IsStatusBarEnabled = false;
                core.Settings.AreDefaultContextMenusEnabled = true;
                core.Settings.IsPasswordAutosaveEnabled = true;
                core.Settings.IsGeneralAutofillEnabled = true;
                core.Settings.IsZoomControlEnabled = true;
                core.Settings.AreBrowserAcceleratorKeysEnabled = true;
            }
            catch { }
        }

        void WireCore(BrowserTab tab, CoreWebView2 core)
        {
            core.AddWebResourceRequestedFilter("*", CoreWebView2WebResourceContext.All);
            core.WebResourceRequested += (s, e) => OnResourceRequested(core, e);

            core.SourceChanged += (s, e) =>
            {
                tab.Url = core.Source ?? tab.Url;
                if (ReferenceEquals(tab, active))
                {
                    SyncAddressBar();
                    SyncStarButton();
                }
            };

            core.DocumentTitleChanged += (s, e) =>
            {
                tab.Title = string.IsNullOrEmpty(core.DocumentTitle) ? tab.Url : core.DocumentTitle;
                UpdateTabHeader(tab);
            };

            core.NavigationStarting += (s, e) =>
            {
                tab.Navigating = true;
                tab.Url = e.Uri ?? tab.Url;
                UpdateTabHeader(tab);
                if (ReferenceEquals(tab, active)) SyncAddressBar();
            };

            core.NavigationCompleted += (s, e) =>
            {
                tab.Navigating = false;
                tab.Url = core.Source ?? tab.Url;
                if (e.IsSuccess)
                {
                    if (!incognito) Store.AddHistory(core.Source, core.DocumentTitle);
                }
                else if (e.WebErrorStatus != CoreWebView2WebErrorStatus.OperationCanceled)
                {
                    ShowErrorPage(tab, tab.Url, "كود الخطأ: " + e.WebErrorStatus);
                }
                UpdateTabHeader(tab);
                if (ReferenceEquals(tab, active))
                {
                    SyncAddressBar();
                    SyncStarButton();
                    SyncNavButtons();
                }
            };

            core.NewWindowRequested += (s, e) =>
            {
                e.Handled = true;
                if (!string.IsNullOrEmpty(e.Uri)) CreateTab(e.Uri);
            };

            core.DownloadStarting += OnDownloadStarting;
            core.PermissionRequested += (s, e) => OnPermissionRequested(core, e);
            core.WebMessageReceived += (s, e) => OnWebMessage(tab, e);

            core.StatusBarTextChanged += (s, e) =>
            {
                ShowStatus(core.StatusBarText);
            };

            core.ProcessFailed += (s, e) =>
            {
                if (e.ProcessFailedKind == CoreWebView2ProcessFailedKind.RenderProcessExited ||
                    e.ProcessFailedKind == CoreWebView2ProcessFailedKind.RenderProcessUnresponsive)
                {
                    try { core.Reload(); } catch { }
                }
            };
        }

        /* ------------------------- الصفحات الداخلية ومانع الإعلانات --------------- */

        static readonly string[] BlockedHosts = new[]
        {
            "doubleclick.net","googlesyndication.com","googleadservices.com","google-analytics.com",
            "googletagmanager.com","googletagservices.com","adservice.google.com","amazon-adsystem.com",
            "adnxs.com","adsrvr.org","rubiconproject.com","pubmatic.com","openx.net","criteo.com",
            "criteo.net","taboola.com","outbrain.com","scorecardresearch.com","quantserve.com",
            "moatads.com","zedo.com","adform.net","smartadserver.com","teads.tv","sharethrough.com",
            "3lift.com","casalemedia.com","contextweb.com","adsafeprotected.com","advertising.com",
            "adroll.com","mgid.com","revcontent.com","propellerads.com","popads.net","hotjar.com",
            "fullstory.com","mixpanel.com","segment.io","branch.io","app-measurement.com",
            "connect.facebook.net","analytics.tiktok.com","ads.linkedin.com","analytics.twitter.com",
            "static.ads-twitter.com","an.yandex.ru","adfox.ru","bat.bing.com","clarity.ms"
        };

        static bool IsBlockedUri(string uri)
        {
            try
            {
                var host = new Uri(uri).Host.ToLowerInvariant();
                foreach (var b in BlockedHosts)
                {
                    if (host == b || host.EndsWith("." + b)) return true;
                }
            }
            catch { }
            return false;
        }

        void OnResourceRequested(CoreWebView2 core, CoreWebView2WebResourceRequestedEventArgs e)
        {
            string uri = e.Request.Uri ?? "";

            if (uri.StartsWith(InternalPages.Host, StringComparison.OrdinalIgnoreCase))
            {
                var path = uri.Substring(InternalPages.Host.Length);
                int q = path.IndexOf('?');
                if (q >= 0) path = path.Substring(0, q);
                var html = InternalPages.Get(path);
                var bytes = Encoding.UTF8.GetBytes(html);
                e.Response = core.Environment.CreateWebResourceResponse(
                    new MemoryStream(bytes), 200, "OK", "Content-Type: text/html; charset=utf-8");
                return;
            }

            if (!Store.Data.Settings.Adblock) return;
            if (e.ResourceContext == CoreWebView2WebResourceContext.Document) return;
            if (IsBlockedUri(uri))
            {
                try
                {
                    e.Response = core.Environment.CreateWebResourceResponse(null, 403, "Blocked", "");
                }
                catch { }
            }
        }

        /* ------------------------------ رسائل الصفحات ---------------------------- */

        static string JStr(JsonElement root, string name)
        {
            try
            {
                if (root.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String) return v.GetString();
            }
            catch { }
            return "";
        }

        static bool JBool(JsonElement root, string name)
        {
            try
            {
                if (root.TryGetProperty(name, out var v))
                {
                    if (v.ValueKind == JsonValueKind.True) return true;
                    if (v.ValueKind == JsonValueKind.False) return false;
                }
            }
            catch { }
            return false;
        }

        static int JInt(JsonElement root, string name, int fallback)
        {
            try
            {
                if (root.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.Number) return v.GetInt32();
            }
            catch { }
            return fallback;
        }

        void Post(BrowserTab tab, object payload)
        {
            try
            {
                if (tab?.View?.CoreWebView2 == null) return;
                tab.View.CoreWebView2.PostWebMessageAsJson(JsonSerializer.Serialize(payload));
            }
            catch { }
        }

        void PostToPage(string pagePath, object payload)
        {
            foreach (var t in tabs)
            {
                if (t.Url != null && t.Url.StartsWith(InternalPages.Host + pagePath, StringComparison.OrdinalIgnoreCase))
                {
                    Post(t, payload);
                }
            }
        }

        void OnWebMessage(BrowserTab tab, CoreWebView2WebMessageReceivedEventArgs e)
        {
            JsonElement root;
            try
            {
                using (var doc = JsonDocument.Parse(e.WebMessageAsJson))
                {
                    root = doc.RootElement.Clone();
                }
            }
            catch { return; }

            var cmd = JStr(root, "cmd");
            switch (cmd)
            {
                case "init":
                    SendInit(tab, JStr(root, "page"));
                    break;

                case "navigate":
                {
                    var url = JStr(root, "url");
                    if (string.IsNullOrWhiteSpace(url)) return;
                    if (JBool(root, "newTab")) CreateTab(NormalizeInput(url));
                    else NavigateTab(tab, url);
                    break;
                }

                case "addShortcutPrompt":
                    AddShortcutPrompt(tab);
                    break;

                case "deleteShortcut":
                {
                    var id = JStr(root, "id");
                    Store.Data.Shortcuts.RemoveAll(s => s.Id == id);
                    Store.Save();
                    SendShortcuts(tab);
                    break;
                }

                case "deleteBookmark":
                {
                    var id = JStr(root, "id");
                    Store.Data.Bookmarks.RemoveAll(b => b.Id == id);
                    Store.Save();
                    SendBookmarks(tab);
                    SyncStarButton();
                    break;
                }

                case "setBookmarkFolder":
                {
                    var id = JStr(root, "id");
                    var folder = JStr(root, "folder");
                    var bm = Store.Data.Bookmarks.FirstOrDefault(b => b.Id == id);
                    if (bm != null)
                    {
                        bm.Folder = folder ?? "";
                        Store.Save();
                        SendBookmarks(tab);
                    }
                    break;
                }

                case "deleteHistory":
                {
                    var id = JStr(root, "id");
                    Store.Data.History.RemoveAll(h => h.Id == id);
                    Store.Save();
                    SendHistory(tab);
                    break;
                }

                case "clearHistory":
                    Store.Data.History.Clear();
                    Store.Save();
                    SendHistory(tab);
                    break;

                case "downloadAction":
                    DownloadAction(JStr(root, "id"), JStr(root, "action"));
                    SendDownloads(tab);
                    break;

                case "setSetting":
                    ApplySetting(JStr(root, "key"), root);
                    break;

                case "measure":
                    _ = MeasureCoreAsync(JBool(root, "save"));
                    break;
            }
        }

        void SendInit(BrowserTab tab, string page)
        {
            switch (page)
            {
                case "newtab":
                    SendShortcuts(tab);
                    Post(tab, new { type = "settings", engineName = EngineName() });
                    break;
                case "bookmarks":
                    SendBookmarks(tab);
                    break;
                case "history":
                    SendHistory(tab);
                    break;
                case "downloads":
                    SendDownloads(tab);
                    break;
                case "settings":
                    Post(tab, new
                    {
                        type = "settings",
                        settings = Store.Data.Settings,
                        version = "0.1.0 — نسخة تجريبية",
                        coreVersion = coreVersion
                    });
                    break;
                case "diag":
                    _ = MeasureCoreAsync(false);
                    break;
            }
        }

        string EngineName()
        {
            switch (Store.Data.Settings.SearchEngine)
            {
                case "bing": return "بينج";
                case "duckduckgo": return "دك دك جو";
                default: return "جوجل";
            }
        }

        void SendShortcuts(BrowserTab tab)
        {
            Post(tab, new
            {
                type = "shortcuts",
                items = Store.Data.Shortcuts.Select(s => new { id = s.Id, url = s.Url, title = s.Title })
            });
        }

        void SendBookmarks(BrowserTab tab)
        {
            Post(tab, new
            {
                type = "bookmarks",
                items = Store.Data.Bookmarks.Select(b => new { id = b.Id, url = b.Url, title = b.Title, folder = b.Folder })
            });
        }

        void SendHistory(BrowserTab tab)
        {
            Post(tab, new
            {
                type = "history",
                items = Store.Data.History.Take(600).Select(h => new { id = h.Id, url = h.Url, title = h.Title, ts = h.Ts })
            });
        }

        void SendDownloads(BrowserTab tab)
        {
            Post(tab, new
            {
                type = "downloads",
                items = Store.Data.Downloads.Select(d => new
                {
                    id = d.Id,
                    fileName = d.FileName,
                    url = d.Url,
                    total = d.Total,
                    received = d.Received,
                    state = d.State,
                    path = d.Path
                })
            });
        }

        /* -------------------------------- التحميلات ------------------------------- */

        void OnDownloadStarting(object sender, CoreWebView2DownloadStartingEventArgs e)
        {
            var op = e.DownloadOperation;
            var item = new DownloadItem
            {
                Id = Store.NewId("dl"),
                FileName = Path.GetFileName(e.ResultFilePath ?? ""),
                Url = op.Uri,
                Path = e.ResultFilePath,
                Total = (long)(op.TotalBytesToReceive ?? 0),
                Received = 0,
                State = "progressing",
                Started = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()
            };
            Store.Data.Downloads.Insert(0, item);
            if (Store.Data.Downloads.Count > 200)
                Store.Data.Downloads.RemoveRange(200, Store.Data.Downloads.Count - 200);
            Store.Save();
            liveDownloads[item.Id] = op;

            op.BytesReceivedChanged += (s, a) =>
            {
                item.Received = op.BytesReceived;
                if (op.TotalBytesToReceive.HasValue && op.TotalBytesToReceive.Value > 0) item.Total = (long)op.TotalBytesToReceive.Value;
                BroadcastDownloadsThrottled();
            };

            op.StateChanged += (s, a) =>
            {
                item.State = DownloadStateName(op.State);
                item.Path = op.ResultFilePath;
                item.Received = op.BytesReceived;
                if (op.TotalBytesToReceive.HasValue && op.TotalBytesToReceive.Value > 0) item.Total = (long)op.TotalBytesToReceive.Value;
                Store.Save();
                BroadcastDownloadsThrottled(true);
            };

            BroadcastDownloadsThrottled(true);
        }

        static string DownloadStateName(CoreWebView2DownloadState state)
        {
            switch (state)
            {
                case CoreWebView2DownloadState.InProgress: return "progressing";
                case CoreWebView2DownloadState.Interrupted: return "interrupted";
                case CoreWebView2DownloadState.Completed: return "completed";
                default: return "progressing";
            }
        }

        void BroadcastDownloadsThrottled(bool force = false)
        {
            if (!force && (DateTime.Now - lastDownloadBroadcast).TotalMilliseconds < 400) return;
            lastDownloadBroadcast = DateTime.Now;
            PostToPage("downloads", new
            {
                type = "downloads",
                items = Store.Data.Downloads.Select(d => new
                {
                    id = d.Id,
                    fileName = d.FileName,
                    url = d.Url,
                    total = d.Total,
                    received = d.Received,
                    state = d.State,
                    path = d.Path
                })
            });
        }

        void DownloadAction(string id, string action)
        {
            var item = Store.Data.Downloads.FirstOrDefault(d => d.Id == id);
            if (item == null) return;
            liveDownloads.TryGetValue(id, out var op);

            switch (action)
            {
                case "pause":
                    try { op?.Pause(); item.State = "paused"; } catch { }
                    break;
                case "resume":
                    try { op?.Resume(); item.State = "progressing"; } catch { }
                    break;
                case "cancel":
                    try { op?.Cancel(); item.State = "cancelled"; } catch { }
                    break;
                case "open":
                    try { if (!string.IsNullOrEmpty(item.Path)) Process.Start(new ProcessStartInfo(item.Path) { UseShellExecute = true }); } catch { }
                    break;
                case "show":
                    try
                    {
                        if (!string.IsNullOrEmpty(item.Path))
                            Process.Start("explorer.exe", "/select,\"" + item.Path + "\"");
                    }
                    catch { }
                    break;
                case "remove":
                    Store.Data.Downloads.RemoveAll(d => d.Id == id);
                    liveDownloads.Remove(id);
                    break;
            }
            Store.Save();
        }

        /* --------------------------------- التشخيص -------------------------------- */

        static string Mb(long bytes) => (bytes / 1048576.0).ToString("0.0") + " ميجا";

        async Task MeasureCoreAsync(bool saveFile)
        {
            var rows = new List<string[]>();
            try
            {
                var self = Process.GetCurrentProcess();
                self.Refresh();

                long selfRam = self.WorkingSet64;
                long selfPrivate = self.PrivateMemorySize64;
                double selfCpu = self.TotalProcessorTime.TotalSeconds;

                long webRam = 0, webPrivate = 0;
                int webCount = 0;
                foreach (var p in Process.GetProcessesByName("msedgewebview2"))
                {
                    try
                    {
                        webRam += p.WorkingSet64;
                        webPrivate += p.PrivateMemorySize64;
                        webCount++;
                    }
                    catch { }
                }

                // قياس المعالج على ثانية واحدة
                var cpuBefore = self.TotalProcessorTime;
                await Task.Delay(1000);
                self.Refresh();
                var cpuAfter = self.TotalProcessorTime;
                var usedMs = (cpuAfter - cpuBefore).TotalMilliseconds;
                var cores = Environment.ProcessorCount;
                var cpuPercent = cores > 0 ? (usedMs / (1000.0 * cores)) * 100.0 : 0;

                rows.Add(new[] { "الرام — التطبيق نفسه", Mb(selfRam) });
                rows.Add(new[] { "الرام — محرك WebView2", Mb(webRam) });
                rows.Add(new[] { "الرام — الإجمالي", Mb(selfRam + webRam) });
                rows.Add(new[] { "ذاكرة خاصة — التطبيق", Mb(selfPrivate) });
                rows.Add(new[] { "ذاكرة خاصة — المحرك", Mb(webPrivate) });
                rows.Add(new[] { "المعالج وقت الخمول (ثانية واحدة)", cpuPercent.ToString("0.0") + "%" });
                rows.Add(new[] { "وقت المعالج التراكمي", selfCpu.ToString("0.0") + " ثانية" });
                rows.Add(new[] { "عدد عمليات المحرك", webCount.ToString() });
                rows.Add(new[] { "عدد التابات المفتوحة", tabs.Count.ToString() });
                rows.Add(new[] { "تابات مجمّدة", tabs.Count(t => t.Suspended).ToString() });
                rows.Add(new[] { "مدة التشغيل", (DateTime.Now - Process.GetCurrentProcess().StartTime).ToString(@"hh\:mm\:ss") });
                rows.Add(new[] { "نسخة المحرك", string.IsNullOrEmpty(coreVersion) ? "—" : coreVersion });
                rows.Add(new[] { "تسريع الرسومات", Store.Data.Settings.GpuEnabled ? "مفعّل" : "متوقف" });
                rows.Add(new[] { "محرك البحث", EngineName() });
                rows.Add(new[] { "مانع الإعلانات", Store.Data.Settings.Adblock ? "مفعّل" : "متوقف" });

                var file = Path.Combine(Store.Dir, "diagnostics.txt");
                if (saveFile || true)
                {
                    var sb = new StringBuilder();
                    sb.AppendLine("=== " + DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + " ===");
                    foreach (var r in rows) sb.AppendLine(r[0] + ": " + r[1]);
                    sb.AppendLine();
                    File.AppendAllText(file, sb.ToString());
                }

                PostToPage("diag", new { type = "diag", rows = rows, file = file });
            }
            catch (Exception ex)
            {
                rows.Add(new[] { "خطأ في القياس", ex.Message });
                PostToPage("diag", new { type = "diag", rows = rows, file = "" });
            }
        }

        void MeasureAndLog(string context)
        {
            _ = MeasureCoreAsync(false);
        }

        /* --------------------------------- الحالة --------------------------------- */

        void ShowStatus(string text)
        {
            try
            {
                if (string.IsNullOrEmpty(text))
                {
                    statusLabel.Visible = false;
                    return;
                }
                statusLabel.Text = text;
                statusLabel.Width = Math.Min(600, TextRenderer.MeasureText(text, statusLabel.Font).Width + 20);
                statusLabel.Left = 0;
                statusLabel.Top = ClientSize.Height - statusLabel.Height;
                statusLabel.Visible = true;
                statusLabel.BringToFront();
            }
            catch { }
        }

        void ShowErrorPage(BrowserTab tab, string url, string details)
        {
            _ = ShowErrorPageAsync(tab, url, details);
        }

        async Task ShowErrorPageAsync(BrowserTab tab, string url, string details)
        {
            try
            {
                var view = await EnsureViewAsync(tab);
                var html =
                    "<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\">" +
                    "<style>body{font-family:'Segoe UI',Tahoma,Arial;background:#f2f4f7;color:#16202b;" +
                    "display:flex;align-items:center;justify-content:center;height:100vh;margin:0}" +
                    ".b{max-width:560px;text-align:center;padding:24px}h1{font-size:21px}" +
                    "p{color:#64748b;line-height:1.9}.u{direction:ltr;word-break:break-all;color:#334155;font-size:12.5px}" +
                    ".c{color:#94a3b8;font-size:11.5px;margin-top:14px}</style></head><body><div class=\"b\">" +
                    "<h1>تعذر فتح الصفحة</h1><p>الصفحة مش راضية تحمّل. اتأكد من الاتصال بالإنترنت وجرّب تاني.</p>" +
                    "<div class=\"u\">" + System.Security.SecurityElement.Escape(url ?? "") + "</div>" +
                    "<div class=\"c\">" + System.Security.SecurityElement.Escape(details ?? "") + "</div>" +
                    "</div></body></html>";
                view.CoreWebView2.NavigateToString(html);
            }
            catch { }
        }
    }
}
