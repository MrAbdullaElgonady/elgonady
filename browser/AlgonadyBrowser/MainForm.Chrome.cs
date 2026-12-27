using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Linq;
using System.Windows.Forms;

namespace AlgonadyBrowser
{
    /// <summary>الخلفية المتدرّجة لشريط المتصفح.</summary>
    class ChromeBar : Panel
    {
        public Color GradTop = Color.FromArgb(10, 56, 41);
        public Color GradBottom = Color.FromArgb(18, 81, 58);
        public Rectangle LogoRect = Rectangle.Empty;
        static readonly Font LogoFont = new Font("Segoe UI", 8.5f, FontStyle.Bold);

        public ChromeBar()
        {
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer |
                     ControlStyles.UserPaint | ControlStyles.ResizeRedraw |
                     ControlStyles.SupportsTransparentBackColor, true);
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            var g = e.Graphics;
            if (Width <= 0 || Height <= 0) return;
            using (var br = new LinearGradientBrush(ClientRectangle, GradTop, GradBottom, 90f))
                g.FillRectangle(br, ClientRectangle);
            using (var pen = new Pen(Color.FromArgb(22, 255, 255, 255)))
                g.DrawLine(pen, 0, 0, Width, 0);

            if (LogoRect.Width > 0)
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                using (var path = Rounded.Path(LogoRect, 7))
                using (var b = new SolidBrush(Color.FromArgb(242, 255, 255, 255)))
                    g.FillPath(b, path);
                TextRenderer.DrawText(g, "ج", LogoFont, LogoRect, Color.FromArgb(11, 61, 46),
                    TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPadding);
            }
        }
    }

    /// <summary>فاصل رفيع شبه شفاف.</summary>
    class ChromeSep : Control
    {
        public ChromeSep()
        {
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer |
                     ControlStyles.UserPaint | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            using (var pen = new Pen(Color.FromArgb(34, 255, 255, 255)))
                e.Graphics.DrawLine(pen, 0, 0, 0, Height);
        }
    }

    public partial class MainForm
    {
        ChromeBar header;
        ChromeButton btnMin, btnMax, btnClose;
        ChromeButton btnBack, btnFwd, btnReload, btnDownloads, btnMenu, btnNewTab, btnOverflow;
        ChromeSep sep1, sep2;

        bool darkHeader;
        bool isFullScreen;
        Rectangle savedBounds;
        FormWindowState savedState = FormWindowState.Normal;
        Rectangle savedMaximizedBounds;
        bool savedTopMost;

        const int BarH = 60;
        const int ChromePad = 12;
        const int ChromeBtn = 30;
        const int ChromeTool = 32;

        static readonly Color IconWhite = Color.White;

        Color GradTop { get { return darkHeader ? Color.FromArgb(8, 26, 20) : Color.FromArgb(10, 56, 41); } }
        Color GradBottom { get { return darkHeader ? Color.FromArgb(15, 42, 32) : Color.FromArgb(18, 81, 58); } }

        const int WM_NCHITTEST = 0x0084;
        const int HTCLIENT = 1, HTCAPTION = 2, HTLEFT = 10, HTRIGHT = 11, HTTOP = 12, HTTOPLEFT = 13,
            HTTOPRIGHT = 14, HTBOTTOM = 15, HTBOTTOMLEFT = 16, HTBOTTOMRIGHT = 17;

        void BuildHeader()
        {
            header = new ChromeBar
            {
                Dock = DockStyle.Fill,
                Margin = Padding.Empty,
                GradTop = GradTop,
                GradBottom = GradBottom,
                BackColor = GradTop
            };

            btnClose = MakeChromeButton(ChromeGlyph.Close, null, "إغلاق", true);
            btnMax = MakeChromeButton(ChromeGlyph.Maximize, null, "تكبير", false);
            btnMin = MakeChromeButton(ChromeGlyph.Minimize, null, "تصغير", false);
            btnBack = MakeChromeButton(ChromeGlyph.None, "forward", "رجوع", false);
            btnFwd = MakeChromeButton(ChromeGlyph.None, "back", "تقدّم", false);
            btnReload = MakeChromeButton(ChromeGlyph.None, "reload", "إعادة تحميل", false);
            btnDownloads = MakeChromeButton(ChromeGlyph.None, "download", "التحميلات", false);
            btnMenu = MakeChromeButton(ChromeGlyph.None, "menu", "القائمة", false);
            btnNewTab = MakeChromeButton(ChromeGlyph.None, "plus", "تبويب جديد", false);

            btnOverflow = new ChromeButton { Glyph = ChromeGlyph.None, Visible = false, Font = new Font("Segoe UI", 8f) };
            btnOverflow.Clicked += (s, e) => ShowTabsOverflowMenu();

            btnMin.Clicked += (s, e) => WindowState = FormWindowState.Minimized;
            btnMax.Clicked += (s, e) => ToggleMaximize();
            btnClose.Clicked += (s, e) => Close();
            btnBack.Clicked += (s, e) => NavGoBack();
            btnFwd.Clicked += (s, e) => NavGoForward();
            btnReload.Clicked += (s, e) => ReloadOrStop();
            btnDownloads.Clicked += (s, e) => NavigateActive(InternalPages.Host + "downloads");
            btnMenu.Clicked += (s, e) => ShowMainMenu();
            btnNewTab.Clicked += (s, e) => CreateTab(InternalPages.Host + "newtab");

            sep1 = new ChromeSep { Width = 1, Height = 16 };
            sep2 = new ChromeSep { Width = 1, Height = 16 };

            var all = new Control[] { sep1, sep2, btnBack, btnFwd, btnReload, btnDownloads, btnMenu,
                                      btnNewTab, btnOverflow, btnMin, btnMax, btnClose };
            foreach (var c in all) header.Controls.Add(c);

            txtAddress = new TextBox
            {
                BorderStyle = BorderStyle.None,
                Font = new Font("Segoe UI", 9.5f),
                ForeColor = Color.White,
                BackColor = Color.FromArgb(35, 74, 60),
                RightToLeft = RightToLeft.No,
                TextAlign = HorizontalAlignment.Left,
                Visible = false
            };
            txtAddress.KeyDown += AddressKeyDown;
            txtAddress.TextChanged += AddressTextChanged;
            txtAddress.Enter += (s, e) => txtAddress.SelectAll();
            txtAddress.Leave += (s, e) => { addressEditing = false; txtAddress.Visible = false; InvalidateChrome(); };
            header.Controls.Add(txtAddress);
        }

        ChromeButton MakeChromeButton(ChromeGlyph glyph, string icon, string tip, bool danger, int size = ChromeBtn)
        {
            var b = new ChromeButton
            {
                Glyph = glyph,
                Danger = danger,
                Width = size,
                Height = size,
                Tip = tip
            };
            if (icon != null)
            {
                b.Icon = Icons.GetTinted(icon, 17, IconWhite, 0.75f);
                b.IconHover = Icons.GetTinted(icon, 17, IconWhite, 1f);
            }
            if (!string.IsNullOrEmpty(tip)) SharedToolTip.SetToolTip(b, tip);
            return b;
        }

        ChromeButton MakeChromeTool(string icon, string tip)
        {
            return MakeChromeButton(ChromeGlyph.None, icon, tip, false, ChromeTool);
        }

        static void PlaceAt(Control c, int x, int y, int w, int h)
        {
            c.Bounds = new Rectangle(x, y, w, h);
            c.Visible = true;
        }

        void ArrangeChrome()
        {
            if (header == null || header.Width <= 0) return;
            int w = header.Width;
            int top = (BarH - ChromeBtn) / 2;
            int ttop = (BarH - ChromeTool) / 2;

            int x = ChromePad;
            PlaceAt(btnClose, x, top, ChromeBtn, ChromeBtn); x += ChromeBtn + 2;
            PlaceAt(btnMax, x, top, ChromeBtn, ChromeBtn); x += ChromeBtn + 2;
            PlaceAt(btnMin, x, top, ChromeBtn, ChromeBtn); x += ChromeBtn;

            x += 7;
            sep1.Bounds = new Rectangle(x, (BarH - 16) / 2, 1, 16); sep1.Visible = true;
            x += 8;

            PlaceAt(btnDownloads, x, ttop, ChromeTool, ChromeTool); x += ChromeTool + 2;
            PlaceAt(btnMenu, x, ttop, ChromeTool, ChromeTool); x += ChromeTool;

            x += 7;
            sep2.Bounds = new Rectangle(x, (BarH - 16) / 2, 1, 16); sep2.Visible = true;
            x += 8;

            PlaceAt(btnReload, x, ttop, ChromeTool, ChromeTool); x += ChromeTool + 2;
            PlaceAt(btnFwd, x, ttop, ChromeTool, ChromeTool); x += ChromeTool + 2;
            PlaceAt(btnBack, x, ttop, ChromeTool, ChromeTool); x += ChromeTool;

            int leftEnd = x;
            header.LogoRect = new Rectangle(w - ChromePad - 20, (BarH - 20) / 2, 20, 20);
            int tabsRight = w - ChromePad - 20 - 8;
            int tabsLeft = leftEnd + 12;
            ArrangeTabs(tabsLeft, tabsRight);
        }

        void ArrangeTabs(int left, int right)
        {
            if (tabs.Count == 0) return;
            int avail = Math.Max(0, right - left);
            const int gap = 4, newBtn = 30, chipW = 46;
            var others = tabs.Where(t => !ReferenceEquals(t, active)).ToList();
            int inactiveCount = others.Count;

            int visible = inactiveCount;
            int inactiveW = 150;
            int activeMin = 360;
            while (true)
            {
                int chip = visible < inactiveCount ? chipW + 8 : 0;
                int need = activeMin + 8 + (inactiveW + gap) * visible + chip + 8 + newBtn;
                if (need <= avail) break;
                if (inactiveW > 78) { inactiveW = Math.Max(78, inactiveW - 10); continue; }
                if (visible > 0) { visible--; continue; }
                break;
            }

            int chip2 = visible < inactiveCount ? chipW + 8 : 0;
            int used = (inactiveW + gap) * visible + chip2 + 8 + newBtn;
            int activeW = Math.Max(activeMin, Math.Min(620, avail - used - 8));
            if (activeW > avail) activeW = Math.Max(120, avail);

            int cursor = right;
            if (active != null && active.Header != null)
            {
                var h = active.Header;
                h.Bounds = new Rectangle(cursor - activeW, (BarH - 36) / 2, activeW, 36);
                h.Active = true;
                h.Visible = true;
                h.Relayout();
                cursor -= activeW + gap;
            }

            for (int i = 0; i < visible; i++)
            {
                var h = others[i].Header;
                h.Bounds = new Rectangle(cursor - inactiveW, (BarH - 30) / 2, inactiveW, 30);
                h.Active = false;
                h.Visible = true;
                cursor -= inactiveW + gap;
            }
            for (int i = visible; i < inactiveCount; i++) others[i].Header.Visible = false;

            btnOverflow.Visible = visible < inactiveCount;
            if (btnOverflow.Visible)
            {
                btnOverflow.Text = "‎+" + (inactiveCount - visible);
                btnOverflow.Bounds = new Rectangle(cursor - chipW + 8, (BarH - 30) / 2, chipW - 8, 30);
                cursor -= chipW;
            }

            PlaceAt(btnNewTab, cursor - newBtn, (BarH - 30) / 2, newBtn, 30);

            PlaceAddressEditor();
        }

        void PlaceAddressEditor()
        {
            if (txtAddress == null || active == null || active.Header == null) return;
            var h = active.Header;
            h.Relayout();
            var r = h.UrlRect;
            if (r.Width <= 0) { txtAddress.Visible = false; return; }
            if (!addressEditing)
            {
                txtAddress.Visible = false;
                return;
            }
            var bounds = new Rectangle(h.Left + r.X, h.Top + 8, Math.Max(60, r.Width), h.Height - 16);
            txtAddress.Bounds = bounds;
            txtAddress.Visible = true;
            txtAddress.BringToFront();
        }

        void InvalidateChrome()
        {
            if (header == null) return;
            foreach (Control c in header.Controls) c.Invalidate();
        }

        void ToggleMaximize()
        {
            if (WindowState == FormWindowState.Maximized) WindowState = FormWindowState.Normal;
            else
            {
                MaximizedBounds = Screen.FromControl(this).WorkingArea;
                WindowState = FormWindowState.Maximized;
            }
            btnMax.Glyph = WindowState == FormWindowState.Maximized ? ChromeGlyph.Restore : ChromeGlyph.Maximize;
            btnMax.Invalidate();
            ArrangeChrome();
        }

        void ApplyChromeTheme()
        {
            darkHeader = Store.Data.Settings.DarkMode;
            if (header != null)
            {
                header.GradTop = GradTop;
                header.GradBottom = GradBottom;
                header.BackColor = GradTop;
                header.Invalidate();
            }
            InvalidateChrome();
        }

        void HideChrome(bool hide)
        {
            if (header != null) header.Visible = !hide;
            if (root != null && root.RowStyles.Count > 0)
                root.RowStyles[0] = new RowStyle(SizeType.Absolute, hide ? 0 : BarH);
        }

        void SetFullScreen(bool on)
        {
            if (on == isFullScreen) return;
            if (on)
            {
                savedState = WindowState;
                savedBounds = Bounds;
                savedMaximizedBounds = MaximizedBounds;
                savedTopMost = TopMost;
                WindowState = FormWindowState.Normal;
                var screen = Screen.FromControl(this).Bounds;
                MaximizedBounds = screen;
                Bounds = screen;
                TopMost = true;
                HideChrome(true);
                isFullScreen = true;
            }
            else
            {
                HideChrome(false);
                TopMost = savedTopMost;
                MaximizedBounds = savedMaximizedBounds;
                WindowState = FormWindowState.Normal;
                Bounds = savedBounds;
                if (savedState == FormWindowState.Maximized)
                {
                    MaximizedBounds = savedMaximizedBounds;
                    WindowState = FormWindowState.Maximized;
                }
                isFullScreen = false;
                ArrangeChrome();
            }
        }

        bool IsOverInteractive(Point clientPoint)
        {
            foreach (Control c in header.Controls)
            {
                if (!c.Visible) continue;
                if (c.Bounds.Contains(clientPoint)) return true;
            }
            return false;
        }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            if (header != null) { ArrangeChrome(); InvalidateChrome(); }
        }

        protected override void WndProc(ref Message m)
        {
            if (m.Msg == WM_NCHITTEST)
            {
                var l = m.LParam.ToInt64();
                var screenPoint = new Point(unchecked((short)(l & 0xFFFF)), unchecked((short)((l >> 16) & 0xFFFF)));
                var pt = PointToClient(screenPoint);

                if (WindowState == FormWindowState.Normal && !isFullScreen)
                {
                    const int grip = 6;
                    bool left = pt.X <= grip;
                    bool right = pt.X >= ClientSize.Width - grip;
                    bool top = pt.Y <= grip;
                    bool bottom = pt.Y >= ClientSize.Height - grip;

                    if (top && left) { m.Result = (IntPtr)HTTOPLEFT; return; }
                    if (top && right) { m.Result = (IntPtr)HTTOPRIGHT; return; }
                    if (bottom && left) { m.Result = (IntPtr)HTBOTTOMLEFT; return; }
                    if (bottom && right) { m.Result = (IntPtr)HTBOTTOMRIGHT; return; }
                    if (top) { m.Result = (IntPtr)HTTOP; return; }
                    if (bottom) { m.Result = (IntPtr)HTBOTTOM; return; }
                    if (left) { m.Result = (IntPtr)HTLEFT; return; }
                    if (right) { m.Result = (IntPtr)HTRIGHT; return; }
                }

                if (header != null && header.Visible && pt.Y < header.Height && !IsOverInteractive(pt))
                {
                    m.Result = (IntPtr)HTCAPTION;
                    return;
                }

                m.Result = (IntPtr)HTCLIENT;
                return;
            }

            base.WndProc(ref m);
        }
    }
}
