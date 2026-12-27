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
using System.Net.Http;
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

            // قفل على التاب: ممنوع يتعمل أكتر من WebView2 لنفس التاب لو اتنادت مرتين في نفس اللحظة.
            Task<WebView2> pending;
            lock (tab)
            {
                if (tab.View != null) return tab.View;
                if (tab.ViewTask == null) tab.ViewTask = CreateViewAsync(tab);
                pending = tab.ViewTask;
            }
            try { return await pending; }
            catch { lock (tab) { tab.ViewTask = null; } throw; }
        }

        async Task<WebView2> CreateViewAsync(BrowserTab tab)
        {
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
                core.Settings.AreDefaultContextMenusEnabled = false;
                core.Settings.IsPasswordAutosaveEnabled = true;
                core.Settings.IsGeneralAutofillEnabled = true;
                core.Settings.IsZoomControlEnabled = true;
                core.Settings.AreBrowserAcceleratorKeysEnabled = false; // اختصاراتنا هي اللي شغالة، وF11 ميتعارضش
            }
            catch { }
        }

        void WireCore(BrowserTab tab, CoreWebView2 core)
        {
            core.AddWebResourceRequestedFilter("*", CoreWebView2WebResourceContext.All);
            core.WebResourceRequested += (s, e) => OnResourceRequested(core, e);

            core.SourceChanged += (s, e) =>
            {
                var src = core.Source ?? "";
                if (!string.IsNullOrEmpty(src) && !IsInternalUri(src))
                {
                    tab.Url = src;
                    tab.ShowingError = false;
                }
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
                var uri = e.Uri ?? "";
                if (!string.IsNullOrEmpty(uri) && !IsInternalUri(uri))
                {
                    if (!string.Equals(tab.RealUrl, uri, StringComparison.Ordinal))
                    {
                        tab.RealUrl = uri;
                        tab.RetryCount = 0;
                    }
                    tab.Url = uri;
                    tab.ShowingError = false;
                }
                UpdateTabHeader(tab);
                if (ReferenceEquals(tab, active)) SyncAddressBar();
            };

            core.NavigationCompleted += (s, e) =>
            {
                tab.Navigating = false;
                var src = core.Source ?? "";
                if (!string.IsNullOrEmpty(src) && !IsInternalUri(src)) tab.Url = src;

                if (e.IsSuccess)
                {
                    if (!IsInternalUri(src))
                    {
                        tab.ShowingError = false;
                        tab.RetryCount = 0;
                        if (!incognito) Store.AddHistory(src, core.DocumentTitle);
                    }
                }
                else if (IsRealNetworkError(e.WebErrorStatus) && !tab.ShowingError)
                {
                    // صفحة الخطأ بتاعتنا بتظهر بس لما يكون فيه فشل شبكة حقيقي.
                    // أي حالة تانية (Unknown / Canceled / صفحة تحقق زي reCAPTCHA) بتتعرض زي ما هي.
                    Log.Write("nav-failed", (tab.Url ?? "") + " | " + e.WebErrorStatus + " | " + (int)e.HttpStatusCode);
                    if (e.WebErrorStatus == CoreWebView2WebErrorStatus.ConnectionAborted &&
                        tab.RetryCount < 1 && !string.IsNullOrEmpty(tab.Url))
                    {
                        // ConnectionAborted غالبًا بيبقى قطع مؤقت في أول اتصال (خصوصًا مع HTTP/3).
                        // بنعيد المحاولة مرة واحدة قبل ما نعرض صفحة الخطأ.
                        tab.RetryCount++;
                        var retryUrl = tab.Url;
                        Log.Write("nav-retry", (retryUrl ?? "") + " | محاولة تانية");
                        var timer = new System.Windows.Forms.Timer { Interval = 600 };
                        timer.Tick += (s2, e2) =>
                        {
                            timer.Stop();
                            timer.Dispose();
                            try { core.Navigate(retryUrl); } catch { }
                        };
                        timer.Start();
                    }
                    else
                    {
                        ShowErrorPage(tab, tab.Url, e.WebErrorStatus);
                    }
                }
                else
                {
                    Log.Write("nav-soft-fail", (tab.Url ?? "") + " | " + e.WebErrorStatus + " | " + (int)e.HttpStatusCode);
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

            core.FaviconChanged += async (s, e) =>
            {
                try
                {
                    var uri = core.FaviconUri;
                    if (string.IsNullOrEmpty(uri)) return;
                    using (var http = new HttpClient { Timeout = TimeSpan.FromSeconds(4) })
                    {
                        var bytes = await http.GetByteArrayAsync(uri);
                        if (bytes == null || bytes.Length == 0 || bytes.Length > 512000) return;

                        // لازم ننسخ الصورة لـBitmap قبل ما نقفل الستريم،
                        // وإلا GDI+ بيرمي «A generic error occurred in GDI+» وقت الرسم.
                        Bitmap copy = null;
                        using (var ms = new MemoryStream(bytes))
                        using (var loaded = Image.FromStream(ms))
                        {
                            copy = new Bitmap(loaded);
                        }

                        var previous = tab.FaviconImage;
                        tab.FaviconImage = copy;
                        UpdateTabHeader(tab); // الهيدر ياخد الجديدة الأول
                        try { if (previous != null) previous.Dispose(); } catch { }
                    }
                }
                catch { }
            };

            core.DownloadStarting += OnDownloadStarting;
            core.PermissionRequested += (s, e) => OnPermissionRequested(core, e);
            core.ContextMenuRequested += (s, e) => ShowPageContextMenu(core, tab, e);

            // ملء الشاشة من الصفحة (فيديو، مشغلات، أي موقع بيستخدم Fullscreen API)
            core.ContainsFullScreenElementChanged += (s, e) =>
            {
                try { SetFullScreen(core.ContainsFullScreenElement); } catch { }
            };
            core.WebMessageReceived += (s, e) => OnWebMessage(tab, e);

            core.StatusBarTextChanged += (s, e) =>
            {
                ShowStatus(core.StatusBarText);
            };

            core.ProcessFailed += (s, e) =>
            {
                var kind = e.ProcessFailedKind;
                var reason = "";
                try { reason = e.Reason.ToString(); } catch { }
                Log.Write("process-failed", (tab.Url ?? "") + " | " + kind + " | " + reason);
                Log.Crash("ProcessFailed:" + kind, "reason=" + reason + " exit=" + SafeExitCode(e), null);

                if (kind == CoreWebView2ProcessFailedKind.BrowserProcessExited)
                {
                    // العملية الأساسية وقعت — مش ممكن نكمل في نفس النافذة.
                    try
                    {
                        System.Windows.Forms.MessageBox.Show(
                            "محرك العرض وقف فجأة. المتصفح هيتقفل، ولو تكرر معاك نفس الصفحة ابعتها لنا من صفحة التشخيص.\n\n" +
                            "السجل محفوظ في: " + Log.CrashPath,
                            "توقف محرك العرض", System.Windows.Forms.MessageBoxButtons.OK,
                            System.Windows.Forms.MessageBoxIcon.Warning);
                    }
                    catch { }
                    try { System.Windows.Forms.Application.Exit(); } catch { }
                    return;
                }

                if (kind == CoreWebView2ProcessFailedKind.RenderProcessExited ||
                    kind == CoreWebView2ProcessFailedKind.FrameRenderProcessExited ||
                    kind == CoreWebView2ProcessFailedKind.RenderProcessUnresponsive)
                {
                    // العملية دي بتاعة الصفحة نفسها: بنعيد تحميل التاب بدل ما البرنامج يقع.
                    if (tab.CrashReloads >= 2)
                    {
                        Log.Write("process-failed", "تخطّي إعادة التحميل — تكرر " + tab.CrashReloads + " مرات على " + (tab.Url ?? ""));
                        return;
                    }
                    tab.CrashReloads++;
                    try
                    {
                        var t = new System.Windows.Forms.Timer { Interval = 400 };
                        t.Tick += (s2, e2) =>
                        {
                            t.Stop();
                            t.Dispose();
                            if (tab.View == null || tab.View.CoreWebView2 == null) return;
                            try { core.Reload(); } catch (Exception ex) { Log.Exception("reload-after-crash", ex); }
                        };
                        t.Start();
                    }
                    catch { }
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

            if (uri.StartsWith(InternalPages.Host + "fonts/", StringComparison.OrdinalIgnoreCase))
            {
                var name = uri.Substring((InternalPages.Host + "fonts/").Length);
                int fq = name.IndexOf('?');
                if (fq >= 0) name = name.Substring(0, fq);
                try
                {
                    using (var res = typeof(InternalPages).Assembly
                               .GetManifestResourceStream("AlgonadyBrowser.fonts." + name))
                    {
                        if (res != null)
                        {
                            var ms = new MemoryStream();
                            res.CopyTo(ms);
                            ms.Position = 0;
                            e.Response = core.Environment.CreateWebResourceResponse(ms, 200, "OK", "Content-Type: font/woff2");
                            return;
                        }
                    }
                }
                catch { }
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

                case "openCrashLog":
                {
                    try
                    {
                        if (File.Exists(Log.CrashPath))
                            System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(Log.CrashPath) { UseShellExecute = true });
                        else
                            MessageBox.Show("مفيش كراشات مسجلة. ده معناه إن المتصفح ما وقعش من آخر مرة اتسجلت فيها البيانات.",
                                "ملف الكراشات", MessageBoxButtons.OK, MessageBoxIcon.Information);
                    }
                    catch (Exception ex) { Log.Exception("open-crash-log", ex); }
                    break;
                }

                case "copyCrashTail":
                {
                    var tail = Log.CrashTail(50);
                    try
                    {
                        if (string.IsNullOrEmpty(tail))
                            MessageBox.Show("مفيش كراشات مسجلة لحد دلوقتي.", "ملف الكراشات",
                                MessageBoxButtons.OK, MessageBoxIcon.Information);
                        else
                        {
                            Clipboard.SetText(tail);
                            MessageBox.Show("اتنسخ آخر ٥٠ سطر من ملف الكراشات.", "تم النسخ",
                                MessageBoxButtons.OK, MessageBoxIcon.Information);
                        }
                    }
                    catch (Exception ex) { Log.Exception("copy-crash-tail", ex); }
                    break;
                }

                case "retryError":
                    tab.ShowingError = false;
                    if (!string.IsNullOrEmpty(tab.Url)) NavigateTab(tab, tab.Url);
                    break;

                case "goHome":
                {
                    tab.ShowingError = false;
                    var home = Store.Data.Settings.HomePage;
                    NavigateTab(tab, string.IsNullOrWhiteSpace(home) ? InternalPages.Host + "newtab" : NormalizeInput(home));
                    break;
                }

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

                case "openDefaultApps":
                    Installer.OpenDefaultAppsSettings();
                    break;

                case "voiceSearch":
                    VoiceSearch();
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
                    SendTopSites(tab);
                    SendRecentlyClosed(tab);
                    Post(tab, new { type = "settings", engineName = EngineName(), version = Installer.Version });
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
                        version = Installer.Version + " — نسخة تجريبية",
                        coreVersion = coreVersion,
                        defaultBrowser = Installer.IsDefaultBrowser,
                        installed = Installer.IsInstalled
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

        void SendTopSites(BrowserTab tab)
        {
            var sites = Store.Data.History
                .Where(h => !string.IsNullOrEmpty(h.Url) && h.Url.StartsWith("http"))
                .GroupBy(h =>
                {
                    try { return new Uri(h.Url).Host.Replace("www.", ""); }
                    catch { return h.Url; }
                })
                .Select(g => new
                {
                    host = g.Key,
                    url = g.First().Url,
                    title = g.First().Title,
                    visits = g.Count()
                })
                .OrderByDescending(x => x.visits)
                .Take(8)
                .ToList();
            Post(tab, new { type = "topsites", items = sites });
        }

        void SendRecentlyClosed(BrowserTab tab)
        {
            var items = closedTabs
                .Take(8)
                .Select(c => new { url = c[0], title = c.Length > 1 ? c[1] : c[0] })
                .ToList();
            Post(tab, new { type = "recent", items = items });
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

        [System.Runtime.InteropServices.DllImport("user32.dll")]
        static extern uint GetGuiResources(IntPtr hProcess, uint uiFlags);

        static string HandleCount(Process self, uint flags)
        {
            try { return GetGuiResources(self.Handle, flags).ToString(); }
            catch { return "—"; }
        }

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
                rows.Add(new[] { "مقابض GDI", HandleCount(self, 0) });
                rows.Add(new[] { "مقابض USER", HandleCount(self, 1) });
                rows.Add(new[] { "عدد عمليات المحرك", webCount.ToString() });
                rows.Add(new[] { "عدد التابات المفتوحة", tabs.Count.ToString() });
                rows.Add(new[] { "تابات مجمّدة", tabs.Count(t => t.Suspended).ToString() });
                rows.Add(new[] { "مدة التشغيل", (DateTime.Now - Process.GetCurrentProcess().StartTime).ToString(@"hh\:mm\:ss") });
                rows.Add(new[] { "نسخة المحرك", string.IsNullOrEmpty(coreVersion) ? "—" : coreVersion });
                try
                {
                    var ua = active?.View?.CoreWebView2?.Settings?.UserAgent;
                    rows.Add(new[] { "هوية المتصفح (User-Agent)", string.IsNullOrEmpty(ua) ? "—" : ua });
                }
                catch { rows.Add(new[] { "هوية المتصفح (User-Agent)", "—" }); }
                rows.Add(new[] { "ملف السجل", Log.FilePath });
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

        static string SafeExitCode(CoreWebView2ProcessFailedEventArgs e)
        {
            try
            {
                var p = e.GetType().GetProperty("ExitCode");
                if (p != null) return Convert.ToString(p.GetValue(e));
            }
            catch { }
            return "";
        }

        static bool IsRealNetworkError(CoreWebView2WebErrorStatus status)
        {
            switch (status)
            {
                case CoreWebView2WebErrorStatus.HostNameNotResolved:
                case CoreWebView2WebErrorStatus.CannotConnect:
                case CoreWebView2WebErrorStatus.Timeout:
                case CoreWebView2WebErrorStatus.ConnectionAborted:
                case CoreWebView2WebErrorStatus.ConnectionReset:
                case CoreWebView2WebErrorStatus.Disconnected:
                case CoreWebView2WebErrorStatus.ServerUnreachable:
                case CoreWebView2WebErrorStatus.ClientCertificateContainsErrors:
                case CoreWebView2WebErrorStatus.CertificateCommonNameIsIncorrect:
                case CoreWebView2WebErrorStatus.CertificateExpired:
                case CoreWebView2WebErrorStatus.CertificateIsInvalid:
                case CoreWebView2WebErrorStatus.ErrorHttpInvalidServerResponse:
                case CoreWebView2WebErrorStatus.UnexpectedError:
                    return true;
                default:
                    return false;
            }
        }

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

        static bool IsInternalUri(string uri)
        {
            if (string.IsNullOrEmpty(uri)) return true;
            return uri.StartsWith("data:", StringComparison.OrdinalIgnoreCase) ||
                   uri.StartsWith("about:", StringComparison.OrdinalIgnoreCase) ||
                   uri.StartsWith("chrome-error:", StringComparison.OrdinalIgnoreCase);
        }

        void ShowErrorPage(BrowserTab tab, string url, string details)
        {
            _ = ShowErrorPageAsync(tab, url, details, CoreWebView2WebErrorStatus.Unknown);
        }

        void ShowErrorPage(BrowserTab tab, string url, CoreWebView2WebErrorStatus status)
        {
            _ = ShowErrorPageAsync(tab, url, null, status);
        }

        static string SafeDisplayUrl(string url)
        {
            if (string.IsNullOrEmpty(url)) return "";
            try
            {
                var text = url;
                for (int i = 0; i < 2 && text.Contains("%"); i++)
                {
                    var next = Uri.UnescapeDataString(text);
                    if (next == text) break;
                    text = next;
                }
                return text.Length > 300 ? text.Substring(0, 300) + "…" : text;
            }
            catch { return url; }
        }

        static void ErrorCopy(CoreWebView2WebErrorStatus status, out string title, out string why)
        {
            switch (status)
            {
                case CoreWebView2WebErrorStatus.HostNameNotResolved:
                    title = "مش لاقيين الموقع"; why = "العنوان ده مش بيرد على أي سيرفر. اتأكد من الاسم، أو جرّب بعد شوية."; break;
                case CoreWebView2WebErrorStatus.CannotConnect:
                case CoreWebView2WebErrorStatus.ServerUnreachable:
                case CoreWebView2WebErrorStatus.Disconnected:
                    title = "الموقع مش بيرد"; why = "السيرفر مفتحش الاتصال. يمكن الموقع واقع، أو الشبكة عندك بتقطع."; break;
                case CoreWebView2WebErrorStatus.Timeout:
                    title = "الموقع اتأخر"; why = "استنينا ومجاش أي رد. جرّب تاني بعد لحظات."; break;
                case CoreWebView2WebErrorStatus.ConnectionAborted:
                case CoreWebView2WebErrorStatus.ConnectionReset:
                    title = "الاتصال اتقطع"; why = "بدأنا نحمّل الصفحة والاتصال اتقطع في النص. ده غالبًا مؤقت."; break;
                case CoreWebView2WebErrorStatus.CertificateCommonNameIsIncorrect:
                case CoreWebView2WebErrorStatus.CertificateExpired:
                case CoreWebView2WebErrorStatus.CertificateIsInvalid:
                case CoreWebView2WebErrorStatus.CertificateRevoked:
                case CoreWebView2WebErrorStatus.ClientCertificateContainsErrors:
                    title = "شهادة الأمان مش سليمة"; why = "الاتصال بالموقع مش آمن، فالمتصفح وقفه."; break;
                case CoreWebView2WebErrorStatus.OperationCanceled:
                    title = "التحميل اتلغى"; why = "التحميل اتوقف قبل ما يخلص."; break;
                case CoreWebView2WebErrorStatus.ErrorHttpInvalidServerResponse:
                case CoreWebView2WebErrorStatus.RedirectFailed:
                    title = "رد السيرفر غير مفهوم"; why = "السيرفر بعت رد مش سليم على الطلب."; break;
                default:
                    title = "الصفحة مش راضية تفتح"; why = "حصلت مشكلة وانت بتحمّل الصفحة. جرّب تاني."; break;
            }
        }

        async Task ShowErrorPageAsync(BrowserTab tab, string url, string details, CoreWebView2WebErrorStatus status)
        {
            try
            {
                var view = await EnsureViewAsync(tab);
                string title, why;
                ErrorCopy(status, out title, out why);
                var code = string.IsNullOrEmpty(details) ? status.ToString() : details;

                var html = new System.Text.StringBuilder();
                html.Append("<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\">");
                html.Append("<style>");
                html.Append("*{box-sizing:border-box}html,body{height:100%}");
                html.Append("body{margin:0;background:#FAF7F0;color:#12261F;");
                html.Append("font-family:'Segoe UI',Tahoma,Arial,sans-serif;display:flex;align-items:center;justify-content:center}");
                html.Append(".card{width:min(520px,calc(100% - 48px));background:#fff;border:1px solid #EDE6D6;border-radius:16px;");
                html.Append("padding:36px 32px 28px;text-align:center;box-shadow:0 1px 2px rgba(11,61,46,.05),0 18px 40px rgba(11,61,46,.10)}");
                html.Append(".ic{width:56px;height:56px;border-radius:16px;background:#EAF4EE;display:flex;align-items:center;justify-content:center;margin:0 auto 18px}");
                html.Append("h1{font-size:20px;margin:0 0 10px;font-weight:700}");
                html.Append("p{margin:0 0 18px;color:#5D6B64;font-size:13.5px;line-height:1.9}");
                html.Append(".u{direction:ltr;text-align:left;background:#F5F0E4;border:1px solid #EBE3D2;border-radius:10px;");
                html.Append("padding:10px 12px;font-size:12.5px;color:#3B4A44;word-break:break-all;margin-bottom:22px}");
                html.Append(".row{display:flex;gap:10px;justify-content:center}");
                html.Append("button{font-family:inherit;font-size:13px;font-weight:700;border-radius:10px;padding:11px 22px;cursor:pointer;border:1px solid transparent}");
                html.Append(".p{background:#0B7A48;color:#fff}.p:hover{background:#0A6B40}");
                html.Append(".s{background:#fff;color:#0B3D2E;border-color:#D9D2C0}.s:hover{background:#F5F0E4}");
                html.Append(".c{margin-top:20px;font-size:11px;color:#A7B0AA;direction:ltr}");
                html.Append("</style></head><body><div class=\"card\">");
                html.Append("<div class=\"ic\"><svg width=\"26\" height=\"26\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#0B7A48\" stroke-width=\"1.5\" stroke-linecap=\"round\" stroke-linejoin=\"round\">");
                html.Append("<path d=\"M12 4.5l8.5 15H3.5z\"/><path d=\"M12 10v4\"/><path d=\"M12 17h.01\"/></svg></div>");
                html.Append("<h1>").Append(System.Security.SecurityElement.Escape(title)).Append("</h1>");
                html.Append("<p>").Append(System.Security.SecurityElement.Escape(why)).Append("</p>");
                html.Append("<div class=\"u\">").Append(System.Security.SecurityElement.Escape(SafeDisplayUrl(url))).Append("</div>");
                html.Append("<div class=\"row\"><button class=\"p\" onclick=\"jb('retryError')\">جرّب تاني</button>");
                html.Append("<button class=\"s\" onclick=\"jb('goHome')\">الصفحة الرئيسية</button></div>");
                html.Append("<div class=\"c\">").Append(System.Security.SecurityElement.Escape(code)).Append("</div>");
                html.Append("</div><script>function jb(c){try{window.chrome.webview.postMessage({cmd:c});}catch(e){}}</script>");
                html.Append("</body></html>");

                tab.ShowingError = true;
                view.CoreWebView2.NavigateToString(html.ToString());
            }
            catch { }
        }
    }
}
