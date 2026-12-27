using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Net.Http;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace AlgonadyBrowser
{
    public class BrowserTab
    {
        public string Id;
        public string Url = "";
        public string Title = "تبويب جديد";
        public WebView2 View;
        public TabHeader Header;
        public Image FaviconImage;
        public DateTime LastActive = DateTime.Now;
        public bool Suspended;
        public bool Navigating;
        public bool ShowingError;
        public string RealUrl;
        public int RetryCount;
        public int CrashReloads;
        public Task<WebView2> ViewTask;
    }

    public partial class MainForm : Form
    {
        readonly string startupUrl;
        readonly bool incognito;
        readonly List<BrowserTab> tabs = new List<BrowserTab>();
        readonly Stack<string[]> closedTabs = new Stack<string[]>();
        BrowserTab active;
        CoreWebView2Environment env;
        string coreVersion = "";
        int tabCounter;

        TableLayoutPanel root;
        Panel contentHost;
        TextBox txtAddress;
        ListBox sugList;
        System.Windows.Forms.Timer freezeTimer;
        System.Windows.Forms.Timer suggestTimer;
        Label statusLabel;

        static readonly Font UiFont = new Font("Segoe UI", 9.5f);
        static readonly Font TabFontNormal = new Font("Segoe UI", 9.5f, FontStyle.Regular);
        static readonly Font TabFontBold = new Font("Segoe UI", 9.5f, FontStyle.Bold);
        static readonly ToolTip SharedToolTip = new ToolTip();
        static readonly Font IconFont = new Font("Segoe MDL2 Assets", 10f);

        public MainForm(string startupUrl, bool incognito = false)
        {
            this.startupUrl = startupUrl;
            this.incognito = incognito;
            Log.UrlProvider = () => active != null ? active.Url : "";
            BuildUi();
            Shown += async (s, e) => await StartAsync();
        }

        /* ------------------------------- بناء الواجهة ------------------------------ */

        void BuildUi()
        {
            Text = incognito ? "متصفح الجنيدي — تصفح خفي" : "متصفح الجنيدي — نسخة تجريبية";
            Width = 1280;
            Height = 830;
            MinimumSize = new Size(900, 560);
            StartPosition = FormStartPosition.CenterScreen;
            RightToLeft = RightToLeft.Yes;
            RightToLeftLayout = true;
            KeyPreview = true;
            FormBorderStyle = FormBorderStyle.None;
            Padding = new Padding(1);
            Font = UiFont;
            BackColor = Color.FromArgb(250, 247, 240);
            try { Icon = Icon.ExtractAssociatedIcon(Environment.ProcessPath ?? Application.ExecutablePath); } catch { }

            root = new TableLayoutPanel
            {
                Dock = DockStyle.Fill,
                ColumnCount = 1,
                RowCount = 2,
                Margin = Padding.Empty,
                Padding = Padding.Empty
            };
            root.RowStyles.Add(new RowStyle(SizeType.Absolute, BarH));
            root.RowStyles.Add(new RowStyle(SizeType.Percent, 100));

            contentHost = new Panel { Dock = DockStyle.Fill, BackColor = Color.FromArgb(250, 247, 240), Margin = Padding.Empty };

            BuildHeader();
            root.Controls.Add(header, 0, 0);
            root.Controls.Add(contentHost, 0, 1);
            Controls.Add(root);

            statusLabel = new Label
            {
                AutoSize = false,
                Height = 20,
                Width = 400,
                Visible = false,
                TextAlign = ContentAlignment.MiddleLeft,
                BackColor = Color.FromArgb(250, 250, 250),
                ForeColor = Color.FromArgb(90, 100, 115),
                Font = new Font("Segoe UI", 8.5f)
            };
            Controls.Add(statusLabel);
            statusLabel.BringToFront();

            sugList = new ListBox
            {
                Visible = false,
                IntegralHeight = false,
                Height = 160,
                Font = new Font("Segoe UI", 10f),
                BorderStyle = BorderStyle.FixedSingle
            };
            sugList.DoubleClick += (s, e) => CommitSuggestion();
            sugList.KeyDown += SuggestionKeyDown;
            Controls.Add(sugList);
            sugList.BringToFront();

            freezeTimer = new System.Windows.Forms.Timer { Interval = 60000 };
            freezeTimer.Tick += async (s, e) => await FreezeIdleTabsAsync();
            freezeTimer.Start();

            suggestTimer = new System.Windows.Forms.Timer { Interval = 400 };
            suggestTimer.Tick += async (s, e) => { suggestTimer.Stop(); await RefreshSuggestionsAsync(); };
        }

        static Button MakeIconButton(string icon, string tip, int size)
        {
            var b = new Button
            {
                Text = "",
                Image = Icons.Get(icon, 20),
                Width = size,
                Height = 30,
                FlatStyle = FlatStyle.Flat,
                TextAlign = ContentAlignment.MiddleCenter,
                Margin = new Padding(1, 2, 1, 2),
                TabStop = false,
                ForeColor = Color.FromArgb(11, 61, 46)
            };
            b.FlatAppearance.BorderSize = 0;
            b.FlatAppearance.MouseOverBackColor = Color.FromArgb(220, 240, 228);
            b.FlatAppearance.MouseDownBackColor = Color.FromArgb(206, 232, 216);
            SharedToolTip.SetToolTip(b, tip);
            return b;
        }

        /* ------------------------------- بدء التشغيل ------------------------------ */

        async Task StartAsync()
        {
            try
            {
                coreVersion = CoreWebView2Environment.GetAvailableBrowserVersionString();
            }
            catch
            {
                MessageBox.Show(
                    "المتصفح محتاج مكوّن «WebView2 Runtime» من مايكروسوفت، وهو مش متثبت على الجهاز.\n\n" +
                    "نزّله من الرابط ده وبعدين افتح المتصفح تاني:\nhttps://go.microsoft.com/fwlink/p/?LinkId=2124703",
                    "مكوّن ناقص", MessageBoxButtons.OK, MessageBoxIcon.Warning);
                Close();
                return;
            }

            var options = new CoreWebView2EnvironmentOptions(
                "--disable-features=msWebOOUI --disable-background-networking");
            if (!Store.Data.Settings.GpuEnabled)
            {
                options.AdditionalBrowserArguments += " --disable-gpu --disable-gpu-compositing";
            }

            try
            {
                env = await CoreWebView2Environment.CreateAsync(null,
                    Path.Combine(Store.Dir, incognito ? "WebView2-InPrivate-" + Guid.NewGuid().ToString("n").Substring(0, 6) : "WebView2"), options);
            }
            catch (Exception ex)
            {
                MessageBox.Show("تعذر تشغيل محرك العرض.\n\n" + ex.Message, "خطأ", MessageBoxButtons.OK, MessageBoxIcon.Error);
                Close();
                return;
            }

            if (!string.IsNullOrEmpty(startupUrl))
            {
                CreateTab(startupUrl);
            }
            else if (!string.IsNullOrWhiteSpace(Store.Data.Settings.HomePage))
            {
                CreateTab(NormalizeInput(Store.Data.Settings.HomePage));
            }
            else
            {
                CreateTab(InternalPages.Host + "newtab");
            }

            ApplyChromeTheme();
            MeasureAndLog("بدء التشغيل");
        }

        /* --------------------------------- التبويبات ------------------------------ */

        BrowserTab CreateTab(string url, bool activate = true)
        {
            var tab = new BrowserTab { Id = "tab-" + (++tabCounter) };
            tab.Header = BuildTabHeader(tab);
            tabs.Add(tab);
            ArrangeChrome();

            if (activate) ActivateTab(tab);
            if (!string.IsNullOrEmpty(url)) NavigateTab(tab, url);
            return tab;
        }

        TabHeader BuildTabHeader(BrowserTab tab)
        {
            var h = new TabHeader
            {
                Title = "تبويب جديد",
                GradTop = GradTop,
                GradBottom = GradBottom,
                Tag = tab
            };
            h.ActivateRequested += t =>
            {
                var target = t.Tag as BrowserTab;
                if (ReferenceEquals(target, active)) BeginAddressEdit();
                else ActivateTab(target);
            };
            h.CloseRequested += t => CloseTab(t.Tag as BrowserTab);
            h.StarRequested += t => ToggleBookmark();
            header.Controls.Add(h);
            return h;
        }

        void ActivateTab(BrowserTab tab)
        {
            if (tab == null) return;
            active = tab;
            tab.LastActive = DateTime.Now;

            foreach (var t in tabs)
            {
                if (t.View != null) t.View.Visible = ReferenceEquals(t, tab);
                if (t.Header != null)
                {
                    t.Header.Active = ReferenceEquals(t, tab);
                    t.Header.Starred = Store.IsBookmarked(t.Url);
                    t.Header.Invalidate();
                }
            }
            ArrangeChrome();

            if (tab.View != null)
            {
                tab.View.BringToFront();
                tab.View.Focus();
                try
                {
                    if (tab.Suspended)
                    {
                        tab.View.CoreWebView2.MemoryUsageTargetLevel = CoreWebView2MemoryUsageTargetLevel.Normal;
                        tab.Suspended = false;
                    }
                }
                catch { }
            }

            SyncAddressBar();
            SyncStarButton();
            SyncNavButtons();
        }

        void CloseTab(BrowserTab tab)
        {
            if (tab == null) return;
            if (!string.IsNullOrEmpty(tab.Url)) closedTabs.Push(new[] { tab.Url, tab.Title });
            if (closedTabs.Count > 25)
            {
                var keep = closedTabs.Take(25).Reverse().ToArray();
                closedTabs.Clear();
                foreach (var k in keep) closedTabs.Push(k);
            }

            tabs.Remove(tab);
            // الترتيب مهم: الهيدر يسيب مرجع الصورة الأول، وبعد ما يتقفل، الصورة تتعمل Dispose.
            try { if (tab.Header != null) { tab.Header.Favicon = null; tab.Header.Dispose(); } } catch { }
            try { if (tab.FaviconImage != null) { tab.FaviconImage.Dispose(); tab.FaviconImage = null; } } catch { }

            // مش بنعمل dispose للـWebView2 وهي لسه بتحمّل — ده بيوقع كراش أصلي.
            var view = tab.View;
            tab.View = null;
            if (view != null)
            {
                try { contentHost.Controls.Remove(view); } catch { }
                try { view.Visible = false; } catch { }
                try
                {
                    var t = new System.Windows.Forms.Timer { Interval = 800 };
                    t.Tick += (s2, e2) =>
                    {
                        t.Stop();
                        t.Dispose();
                        try { view.Dispose(); } catch { }
                    };
                    t.Start();
                }
                catch { try { view.Dispose(); } catch { } }
            }

            if (tabs.Count == 0)
            {
                CreateTab(InternalPages.Host + "newtab");
                return;
            }
            if (ReferenceEquals(active, tab))
            {
                ActivateTab(tabs[tabs.Count - 1]);
            }
        }

        void ReopenClosedTab()
        {
            if (closedTabs.Count == 0) return;
            var last = closedTabs.Pop();
            CreateTab(last[0]);
        }

        void UpdateTabHeader(BrowserTab tab)
        {
            if (tab == null || tab.Header == null) return;
            var text = tab.Title ?? "تبويب جديد";
            tab.Header.Title = text;
            tab.Header.Url = tab.Url ?? "";
            tab.Header.Secure = (tab.Url ?? "").StartsWith("https://", StringComparison.OrdinalIgnoreCase);
            tab.Header.Favicon = tab.FaviconImage;
            tab.Header.Invalidate();
            if (ReferenceEquals(tab, active))
            {
                Text = (tab.Title ?? "متصفح الجنيدي") + " — متصفح الجنيدي";
                PlaceAddressEditor();
            }
        }

        /* --------------------------------- التنقل -------------------------------- */

        static readonly string[] UiLabels = new[]
        {
            "ابحث في الويب أو اكتب عنوان", "نتائج البحث", "تبويب جديد", "متصفح الجنيدي"
        };

        string NormalizeInput(string input)
        {
            var t = (input ?? "").Trim();
            if (t.Length == 0) return InternalPages.Host + "newtab";
            if (t == "about:blank") return InternalPages.Host + "newtab";
            foreach (var label in UiLabels)
            {
                if (string.Equals(t, label, StringComparison.Ordinal))
                {
                    Log.Write("blocked-ui-query", "تم رفض بحث بنص واجهة: " + t);
                    return InternalPages.Host + "newtab";
                }
            }
            if (t.StartsWith("http://") || t.StartsWith("https://") ||
                t.StartsWith("file://") || t.StartsWith("about:") || t.StartsWith("data:")) return t;
            if (t.StartsWith("jb://")) return InternalPages.Host + t.Substring(5).TrimStart('/');
            if (t.Contains(" ") || !t.Contains(".")) return SearchUrl(t);
            if (t.StartsWith("localhost")) return "http://" + t;
            return "https://" + t;
        }

        static string EncodeQuery(string q)
        {
            var text = q ?? "";
            // لو النص جاي مشفّر أصلًا (%D9%92...) بنفكّه مرة قبل ما نشفّره،
            // عشان ميتحولش لـ%25D9%2592 (تشفير مزدوج) وتطلع نتايج غلط.
            if (System.Text.RegularExpressions.Regex.IsMatch(text, "%[0-9A-Fa-f]{2}"))
            {
                try { text = Uri.UnescapeDataString(text); } catch { }
            }
            return Uri.EscapeDataString(text);
        }

        string SearchUrl(string q)
        {
            var engine = Store.Data.Settings.SearchEngine ?? "google";
            var encoded = EncodeQuery(q);
            switch (engine)
            {
                case "bing": return "https://www.bing.com/search?q=" + encoded;
                case "duckduckgo": return "https://duckduckgo.com/?q=" + encoded;
                default: return "https://www.google.com/search?q=" + encoded;
            }
        }

        async void NavigateTab(BrowserTab tab, string input)
        {
            try
            {
                var target = NormalizeInput(input);
                if (target.IndexOf(".docx", StringComparison.OrdinalIgnoreCase) >= 0)
                {
                    new DocPreviewForm(target).Show();
                    return;
                }
            }
            catch { }
            try { await NavigateTabCore(tab, input); }
            catch (Exception ex) { Log.Crash("NavigateTab", input, ex); }
        }

        async Task NavigateTabCore(BrowserTab tab, string input)
        {
            if (tab == null) return;
            var url = NormalizeInput(input);
            tab.Url = url;
            try
            {
                var view = await EnsureViewAsync(tab);
                view.CoreWebView2.Navigate(url);
            }
            catch (Exception ex)
            {
                ShowErrorPage(tab, url, ex.Message);
            }
            SyncAddressBar();
        }

        void NavigateActive(string url)
        {
            if (active == null) CreateTab(url);
            else NavigateTab(active, url);
        }

        void NavGoBack()
        {
            try { if (active?.View?.CoreWebView2?.CanGoBack == true) active.View.CoreWebView2.GoBack(); } catch { }
        }

        void NavGoForward()
        {
            try { if (active?.View?.CoreWebView2?.CanGoForward == true) active.View.CoreWebView2.GoForward(); } catch { }
        }

        void ReloadOrStop()
        {
            try
            {
                if (active?.View?.CoreWebView2 == null) return;
                if (active.Navigating) active.View.CoreWebView2.Stop();
                else active.View.CoreWebView2.Reload();
            }
            catch { }
        }

        void GoHome()
        {
            var home = Store.Data.Settings.HomePage;
            NavigateActive(string.IsNullOrWhiteSpace(home) ? InternalPages.Host + "newtab" : NormalizeInput(home));
        }

        void SyncNavButtons()
        {
            try
            {
                btnBack.Dim = !(active?.View?.CoreWebView2?.CanGoBack == true);
                btnFwd.Dim = !(active?.View?.CoreWebView2?.CanGoForward == true);
                btnBack.Invalidate();
                btnFwd.Invalidate();
            }
            catch { }
        }

        bool addressEditing;

        void SyncAddressBar(bool force = false)
        {
            if (active == null) return;
            var url = active.Url ?? "";
            if (IsInternalUri(url)) url = "";
            if (active.Header != null) { active.Header.Url = url; active.Header.Invalidate(); }
            if (addressEditing && !force) return;
            if (txtAddress.Text != url) txtAddress.Text = url;
        }

        void BeginAddressEdit()
        {
            if (active == null) return;
            addressEditing = true;
            if (txtAddress.Text != (active.Url ?? "")) txtAddress.Text = active.Url ?? "";
            PlaceAddressEditor();
            txtAddress.Focus();
            txtAddress.SelectAll();
        }

        void SyncStarButton()
        {
            if (active?.Header == null) return;
            active.Header.Starred = Store.IsBookmarked(active.Url);
            active.Header.Invalidate();
        }

        /* ----------------------------- شريط العنوان ------------------------------ */

        void AddressKeyDown(object sender, KeyEventArgs e)
        {
            if (e.KeyCode == Keys.Enter)
            {
                e.SuppressKeyPress = true;
                HideSuggestions();
                addressEditing = false;
                txtAddress.Visible = false;
                var text = txtAddress.Text;
                Log.Write("search", text);
                NavigateActive(text);
                contentHost.Focus();
            }
            else if (e.KeyCode == Keys.Escape)
            {
                HideSuggestions();
                addressEditing = false;
                SyncAddressBar(true);
                contentHost.Focus();
            }
        }

        void AddressTextChanged(object sender, EventArgs e)
        {
            if (txtAddress.Focused) addressEditing = true;
            suggestTimer.Stop();
            suggestTimer.Start();
        }

        static DateTime lastSuggestAt = DateTime.MinValue;
        static bool suggestInFlight;

        async Task RefreshSuggestionsAsync()
        {
            if (!txtAddress.Focused) return;
            var q = txtAddress.Text.Trim();
            if (q.Length < 3) { HideSuggestions(); return; }

            var items = new List<string>();
            foreach (var h in Store.Data.History.Where(h =>
                         (h.Title + " " + h.Url).IndexOf(q, StringComparison.OrdinalIgnoreCase) >= 0).Take(4))
            {
                if (!items.Contains(h.Url)) items.Add(h.Url);
            }

            try
            {
                var engine = Store.Data.Settings.SearchEngine ?? "google";
                string endpoint = engine == "bing"
                    ? "https://api.bing.com/osjson.aspx?query="
                    : engine == "duckduckgo"
                        ? "https://duckduckgo.com/ac/?type=list&q="
                        : "https://suggestqueries.google.com/complete/search?client=firefox&hl=ar&q=";
                if (suggestInFlight) return;
                if ((DateTime.Now - lastSuggestAt).TotalMilliseconds < 900) return;
                suggestInFlight = true;
                lastSuggestAt = DateTime.Now;
                try
                {
                    using (var http = new HttpClient { Timeout = TimeSpan.FromSeconds(4) })
                {
                    var ua = active?.View?.CoreWebView2?.Settings?.UserAgent;
                    if (!string.IsNullOrEmpty(ua))
                    {
                        try { http.DefaultRequestHeaders.UserAgent.ParseAdd(ua); } catch { }
                    }
                    var raw = await http.GetStringAsync(endpoint + Uri.EscapeDataString(q));
                    foreach (var s in ParseSuggestions(raw))
                    {
                        if (!items.Contains(s)) items.Add(s);
                        if (items.Count >= 8) break;
                    }
                    }
                }
                finally { suggestInFlight = false; }
            }
            catch { suggestInFlight = false; }

            if (!txtAddress.Focused) return;
            if (items.Count == 0) { HideSuggestions(); return; }

            ShowSuggestions(items);
        }

        static IEnumerable<string> ParseSuggestions(string raw)
        {
            var result = new List<string>();
            try
            {
                using (var doc = System.Text.Json.JsonDocument.Parse(raw))
                {
                    var root = doc.RootElement;
                    if (root.ValueKind != System.Text.Json.JsonValueKind.Array || root.GetArrayLength() < 2) return result;
                    var second = root[1];
                    if (second.ValueKind != System.Text.Json.JsonValueKind.Array) return result;
                    foreach (var el in second.EnumerateArray())
                    {
                        if (el.ValueKind == System.Text.Json.JsonValueKind.String)
                            result.Add(el.GetString());
                    }
                }
            }
            catch { }
            return result;
        }

        void ShowSuggestions(List<string> items)
        {
            sugList.Items.Clear();
            foreach (var s in items) sugList.Items.Add(s);
            var pt = txtAddress.PointToScreen(new Point(0, txtAddress.Height));
            var local = PointToClient(pt);
            sugList.Left = local.X;
            sugList.Top = local.Y;
            sugList.Width = Math.Max(txtAddress.Width, 320);
            sugList.Height = Math.Min(200, 26 * items.Count + 6);
            sugList.Visible = true;
            sugList.BringToFront();
        }

        void HideSuggestions()
        {
            sugList.Visible = false;
        }

        void SuggestionKeyDown(object sender, KeyEventArgs e)
        {
            if (e.KeyCode == Keys.Enter) { e.SuppressKeyPress = true; CommitSuggestion(); }
            else if (e.KeyCode == Keys.Escape) { HideSuggestions(); txtAddress.Focus(); }
        }

        void CommitSuggestion()
        {
            if (sugList.SelectedItem == null) return;
            var value = sugList.SelectedItem.ToString();
            HideSuggestions();
            NavigateActive(value);
        }

        /* -------------------------------- التجميد -------------------------------- */

        async Task FreezeIdleTabsAsync()
        {
            foreach (var t in tabs.ToList())
            {
                if (ReferenceEquals(t, active)) continue;
                if (t.View?.CoreWebView2 == null || t.Suspended) continue;
                if (t.Navigating) continue; // مفيش تجميد وسط تحميل — ده اللي كان بيقطع الاتصال
                if ((DateTime.Now - t.LastActive).TotalMinutes < 5) continue;
                try
                {
                    t.View.CoreWebView2.MemoryUsageTargetLevel = CoreWebView2MemoryUsageTargetLevel.Low;
                    var ok = await t.View.CoreWebView2.TrySuspendAsync();
                    t.Suspended = ok;
                }
                catch { }
            }
        }

        protected override void OnFormClosed(FormClosedEventArgs e)
        {
            try { SaveSession(); } catch { }
            try { freezeTimer?.Stop(); } catch { }
            foreach (var m in new[] { mainMenu, overflowMenu, pageMenu })
            {
                try { if (m != null && m.Visible) m.Close(); } catch { }
                try { m?.Dispose(); } catch { }
            }
            foreach (var t in tabs.ToList())
            {
                try { t.View?.Dispose(); } catch { }
            }
            base.OnFormClosed(e);
        }
    }
}
