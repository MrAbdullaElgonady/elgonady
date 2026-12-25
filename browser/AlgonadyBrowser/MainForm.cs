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
        public Panel Header;
        public Label TitleLabel;
        public Button CloseButton;
        public DateTime LastActive = DateTime.Now;
        public bool Suspended;
        public bool Navigating;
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

        FlowLayoutPanel tabStrip;
        TableLayoutPanel root;
        TableLayoutPanel toolbar;
        Panel contentHost;
        Panel addressHost;
        TextBox txtAddress;
        ListBox sugList;
        Button btnBack, btnFwd, btnReload, btnHome, btnStar, btnDownloads, btnMenu, btnNewTab;
        System.Windows.Forms.Timer freezeTimer;
        System.Windows.Forms.Timer suggestTimer;
        Label statusLabel;

        static readonly Font UiFont = new Font("Segoe UI", 9.5f);
        static readonly Font IconFont = new Font("Segoe MDL2 Assets", 10f);

        public MainForm(string startupUrl, bool incognito = false)
        {
            this.startupUrl = startupUrl;
            this.incognito = incognito;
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
            Font = UiFont;
            BackColor = Color.FromArgb(232, 236, 242);
            try { Icon = SystemIcons.Application; } catch { }

            root = new TableLayoutPanel
            {
                Dock = DockStyle.Fill,
                ColumnCount = 1,
                RowCount = 3,
                Margin = Padding.Empty,
                Padding = Padding.Empty
            };
            root.RowStyles.Add(new RowStyle(SizeType.Absolute, 38));
            root.RowStyles.Add(new RowStyle(SizeType.Absolute, 46));
            root.RowStyles.Add(new RowStyle(SizeType.Percent, 100));

            tabStrip = new FlowLayoutPanel
            {
                Dock = DockStyle.Fill,
                WrapContents = false,
                AutoScroll = true,
                FlowDirection = FlowDirection.RightToLeft,
                Padding = new Padding(4, 4, 4, 0),
                BackColor = Color.FromArgb(222, 227, 235),
                Margin = Padding.Empty
            };

            btnNewTab = MakeIconButton("\uE710", "تبويب جديد", 30);
            btnNewTab.Click += (s, e) => CreateTab(InternalPages.Host + "newtab");

            toolbar = new TableLayoutPanel
            {
                Dock = DockStyle.Fill,
                ColumnCount = 6,
                RowCount = 1,
                BackColor = Color.White,
                Margin = Padding.Empty,
                Padding = new Padding(6, 4, 6, 4)
            };
            toolbar.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute, 132));
            toolbar.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100));
            toolbar.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute, 34));
            toolbar.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute, 34));
            toolbar.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute, 34));
            toolbar.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute, 34));

            var navHost = new FlowLayoutPanel
            {
                Dock = DockStyle.Fill,
                WrapContents = false,
                FlowDirection = FlowDirection.RightToLeft,
                Margin = Padding.Empty
            };
            btnBack = MakeIconButton("\uE72B", "رجوع", 32);
            btnFwd = MakeIconButton("\uE72A", "تقدم", 32);
            btnReload = MakeIconButton("\uE72C", "إعادة تحميل", 32);
            btnHome = MakeIconButton("\uE80F", "الصفحة الرئيسية", 32);
            btnBack.Click += (s, e) => NavGoBack();
            btnFwd.Click += (s, e) => NavGoForward();
            btnReload.Click += (s, e) => ReloadOrStop();
            btnHome.Click += (s, e) => GoHome();
            navHost.Controls.Add(btnHome);
            navHost.Controls.Add(btnReload);
            navHost.Controls.Add(btnFwd);
            navHost.Controls.Add(btnBack);

            addressHost = new Panel { Dock = DockStyle.Fill, Margin = new Padding(4, 2, 4, 2), Padding = new Padding(0) };
            txtAddress = new TextBox
            {
                Dock = DockStyle.Fill,
                BorderStyle = BorderStyle.FixedSingle,
                Font = new Font("Segoe UI", 10.5f),
                RightToLeft = RightToLeft.No,
                Margin = Padding.Empty
            };
            txtAddress.KeyDown += AddressKeyDown;
            txtAddress.TextChanged += AddressTextChanged;
            txtAddress.Enter += (s, e) => txtAddress.SelectAll();
            addressHost.Controls.Add(txtAddress);

            btnStar = MakeIconButton("\uE734", "إضافة إلى الإشارات", 32);
            btnDownloads = MakeIconButton("\uE896", "التحميلات", 32);
            btnMenu = MakeIconButton("\uE700", "القائمة", 32);
            btnStar.Click += (s, e) => ToggleBookmark();
            btnDownloads.Click += (s, e) => NavigateActive(InternalPages.Host + "downloads");
            btnMenu.Click += (s, e) => ShowMainMenu();

            toolbar.Controls.Add(navHost, 0, 0);
            toolbar.Controls.Add(addressHost, 1, 0);
            toolbar.Controls.Add(btnStar, 2, 0);
            toolbar.Controls.Add(btnDownloads, 3, 0);
            toolbar.Controls.Add(btnMenu, 4, 0);
            toolbar.Controls.Add(btnNewTab, 5, 0);

            contentHost = new Panel { Dock = DockStyle.Fill, BackColor = Color.White, Margin = Padding.Empty };

            root.Controls.Add(tabStrip, 0, 0);
            root.Controls.Add(toolbar, 0, 1);
            root.Controls.Add(contentHost, 0, 2);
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

            suggestTimer = new System.Windows.Forms.Timer { Interval = 220 };
            suggestTimer.Tick += async (s, e) => { suggestTimer.Stop(); await RefreshSuggestionsAsync(); };
        }

        static Button MakeIconButton(string glyph, string tip, int size)
        {
            var b = new Button
            {
                Text = glyph,
                Font = IconFont,
                Width = size,
                Height = 30,
                FlatStyle = FlatStyle.Flat,
                TextAlign = ContentAlignment.MiddleCenter,
                Margin = new Padding(1, 2, 1, 2),
                TabStop = false
            };
            b.FlatAppearance.BorderSize = 0;
            b.FlatAppearance.MouseOverBackColor = Color.FromArgb(235, 238, 243);
            var tt = new ToolTip();
            tt.SetToolTip(b, tip);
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
                "--disable-features=msWebOOUI,msPdfOOUI,msSmartScreenProtection --disable-background-networking");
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

            MeasureAndLog("بدء التشغيل");
        }

        /* --------------------------------- التبويبات ------------------------------ */

        BrowserTab CreateTab(string url, bool activate = true)
        {
            var tab = new BrowserTab { Id = "tab-" + (++tabCounter) };
            tab.Header = BuildTabHeader(tab);
            tabs.Add(tab);
            tabStrip.Controls.Add(tab.Header);
            tabStrip.Controls.SetChildIndex(tab.Header, 0);

            if (activate) ActivateTab(tab);
            if (!string.IsNullOrEmpty(url)) NavigateTab(tab, url);
            return tab;
        }

        Panel BuildTabHeader(BrowserTab tab)
        {
            var p = new Panel
            {
                Width = 180,
                Height = 30,
                Margin = new Padding(2, 2, 2, 0),
                BackColor = Color.FromArgb(222, 227, 235),
                Cursor = Cursors.Hand
            };
            var lbl = new Label
            {
                Dock = DockStyle.Fill,
                Text = "تبويب جديد",
                TextAlign = ContentAlignment.MiddleRight,
                AutoEllipsis = true,
                Padding = new Padding(6, 0, 0, 0),
                Font = new Font("Segoe UI", 9f)
            };
            var btn = new Button
            {
                Text = "\uE711",
                Font = new Font("Segoe MDL2 Assets", 8f),
                Width = 22,
                Dock = DockStyle.Left,
                FlatStyle = FlatStyle.Flat,
                TabStop = false
            };
            btn.FlatAppearance.BorderSize = 0;
            btn.FlatAppearance.MouseOverBackColor = Color.FromArgb(205, 212, 222);
            btn.Click += (s, e) => CloseTab(tab);

            p.Controls.Add(lbl);
            p.Controls.Add(btn);
            p.Click += (s, e) => ActivateTab(tab);
            lbl.Click += (s, e) => ActivateTab(tab);

            tab.TitleLabel = lbl;
            tab.CloseButton = btn;
            return p;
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
                    t.Header.BackColor = ReferenceEquals(t, tab)
                        ? Color.White
                        : Color.FromArgb(222, 227, 235);
                }
            }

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
            try { tab.Header?.Dispose(); } catch { }
            try { tab.View?.Dispose(); } catch { }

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
            if (tab == null || tab.TitleLabel == null) return;
            var text = tab.Title ?? "تبويب جديد";
            if (text.Length > 40) text = text.Substring(0, 40) + "…";
            tab.TitleLabel.Text = tab.Navigating ? "… " + text : text;
            if (ReferenceEquals(tab, active)) Text = (tab.Title ?? "متصفح الجنيدي") + " — متصفح الجنيدي";
        }

        /* --------------------------------- التنقل -------------------------------- */

        string NormalizeInput(string input)
        {
            var t = (input ?? "").Trim();
            if (t.Length == 0) return InternalPages.Host + "newtab";
            if (t.StartsWith("http://") || t.StartsWith("https://") ||
                t.StartsWith("file://") || t.StartsWith("about:") || t.StartsWith("data:")) return t;
            if (t.StartsWith("jb://")) return InternalPages.Host + t.Substring(5).TrimStart('/');
            if (t.Contains(" ") || !t.Contains(".")) return SearchUrl(t);
            if (t.StartsWith("localhost")) return "http://" + t;
            return "https://" + t;
        }

        string SearchUrl(string q)
        {
            var engine = Store.Data.Settings.SearchEngine ?? "google";
            var encoded = Uri.EscapeDataString(q);
            switch (engine)
            {
                case "bing": return "https://www.bing.com/search?q=" + encoded;
                case "duckduckgo": return "https://duckduckgo.com/?q=" + encoded;
                default: return "https://www.google.com/search?q=" + encoded;
            }
        }

        async void NavigateTab(BrowserTab tab, string input)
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
                btnBack.Enabled = active?.View?.CoreWebView2?.CanGoBack == true;
                btnFwd.Enabled = active?.View?.CoreWebView2?.CanGoForward == true;
            }
            catch { }
        }

        void SyncAddressBar()
        {
            if (active == null) return;
            if (!txtAddress.Focused) txtAddress.Text = active.Url ?? "";
        }

        void SyncStarButton()
        {
            var saved = active != null && Store.IsBookmarked(active.Url);
            btnStar.Text = saved ? "\uE735" : "\uE734";
            btnStar.ForeColor = saved ? Color.FromArgb(26, 115, 232) : SystemColors.ControlText;
        }

        /* ----------------------------- شريط العنوان ------------------------------ */

        void AddressKeyDown(object sender, KeyEventArgs e)
        {
            if (e.KeyCode == Keys.Enter)
            {
                e.SuppressKeyPress = true;
                HideSuggestions();
                var text = txtAddress.Text;
                NavigateActive(text);
                contentHost.Focus();
            }
            else if (e.KeyCode == Keys.Escape)
            {
                HideSuggestions();
                SyncAddressBar();
                contentHost.Focus();
            }
        }

        void AddressTextChanged(object sender, EventArgs e)
        {
            suggestTimer.Stop();
            suggestTimer.Start();
        }

        async Task RefreshSuggestionsAsync()
        {
            if (!txtAddress.Focused) return;
            var q = txtAddress.Text.Trim();
            if (q.Length < 2) { HideSuggestions(); return; }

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
                using (var http = new HttpClient { Timeout = TimeSpan.FromSeconds(3) })
                {
                    var raw = await http.GetStringAsync(endpoint + Uri.EscapeDataString(q));
                    foreach (var s in ParseSuggestions(raw))
                    {
                        if (!items.Contains(s)) items.Add(s);
                        if (items.Count >= 8) break;
                    }
                }
            }
            catch { }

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
            foreach (var t in tabs.ToList())
            {
                try { t.View?.Dispose(); } catch { }
            }
            base.OnFormClosed(e);
        }
    }
}
