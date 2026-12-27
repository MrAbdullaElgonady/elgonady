using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace AlgonadyBrowser
{
    enum ChromeGlyph { None, Minimize, Maximize, Restore, Close }

    static class Rounded
    {
        public static GraphicsPath Path(Rectangle r, int radius)
        {
            var p = new GraphicsPath();
            if (r.Width <= 0 || r.Height <= 0) return p;
            if (radius <= 0) { p.AddRectangle(r); return p; }
            int d = radius * 2;
            if (d > r.Height) d = r.Height;
            if (d > r.Width) d = r.Width;
            p.AddArc(r.X, r.Y, d, d, 180, 90);
            p.AddArc(r.Right - d, r.Y, d, d, 270, 90);
            p.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
            p.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
            p.CloseFigure();
            return p;
        }
    }

    /// <summary>زر في شريط المتصفح: أيقونة بيضاء + مربع هوفر 6 بكسل.</summary>
    class ChromeButton : Control
    {
        public ChromeGlyph Glyph = ChromeGlyph.None;
        public Image Icon;
        public Image IconHover;
        public bool Danger;
        public bool Dim;
        public string Tip;

        bool hover;
        public event EventHandler Clicked;

        public ChromeButton()
        {
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer |
                     ControlStyles.UserPaint | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent;
            Cursor = Cursors.Hand;
            TabStop = false;
        }

        protected override void OnMouseEnter(EventArgs e) { hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hover = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseUp(MouseEventArgs e)
        {
            if (e.Button == MouseButtons.Left && ClientRectangle.Contains(e.Location))
            {
                var h = Clicked;
                if (h != null) h(this, EventArgs.Empty);
            }
            base.OnMouseUp(e);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            if (hover)
            {
                using (var path = Rounded.Path(r, 6))
                using (var b = new SolidBrush(Danger ? Color.FromArgb(192, 72, 58) : Color.FromArgb(31, 255, 255, 255)))
                    g.FillPath(b, path);
            }

            var color = (hover && Danger) ? Color.White : Color.FromArgb(hover ? 255 : 224, 255, 255, 255);
            if (Glyph != ChromeGlyph.None)
            {
                using (var pen = new Pen(color, 1.5f) { StartCap = LineCap.Round, EndCap = LineCap.Round })
                {
                    float cx = Width / 2f, cy = Height / 2f, s = 4.5f;
                    switch (Glyph)
                    {
                        case ChromeGlyph.Minimize:
                            g.DrawLine(pen, cx - s, cy + 0.5f, cx + s, cy + 0.5f);
                            break;
                        case ChromeGlyph.Maximize:
                            g.DrawRectangle(pen, cx - s + 0.5f, cy - s + 0.5f, s * 2 - 1, s * 2 - 1);
                            break;
                        case ChromeGlyph.Restore:
                            g.DrawRectangle(pen, cx - s + 0.5f, cy - s + 3f, s * 2 - 3, s * 2 - 3);
                            g.DrawLine(pen, cx - s + 3.5f, cy - s + 0.5f, cx + s - 0.5f, cy - s + 0.5f);
                            g.DrawLine(pen, cx + s - 0.5f, cy - s + 0.5f, cx + s - 0.5f, cy + s - 3.5f);
                            break;
                        case ChromeGlyph.Close:
                            g.DrawLine(pen, cx - s, cy - s, cx + s, cy + s);
                            g.DrawLine(pen, cx + s, cy - s, cx - s, cy + s);
                            break;
                    }
                }
            }
            else if (Icon == null && !string.IsNullOrEmpty(Text))
            {
                TextRenderer.DrawText(g, Text, Font, ClientRectangle, color,
                    TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter |
                    TextFormatFlags.NoPadding | TextFormatFlags.SingleLine);
            }
            else
            {
                var img = (hover && IconHover != null) ? IconHover : Icon;
                if (img != null)
                {
                    int w = img.Width, h = img.Height;
                    var dest = new Rectangle((Width - w) / 2, (Height - h) / 2, w, h);
                    if (Dim)
                    {
                        using (var attrs = new System.Drawing.Imaging.ImageAttributes())
                        {
                            var cm = new System.Drawing.Imaging.ColorMatrix(new float[][] {
                                new float[] {1,0,0,0,0}, new float[] {0,1,0,0,0}, new float[] {0,0,1,0,0},
                                new float[] {0,0,0,0.35f,0}, new float[] {0,0,0,0,1} });
                            attrs.SetColorMatrix(cm);
                            g.DrawImage(img, dest, 0, 0, img.Width, img.Height, GraphicsUnit.Pixel, attrs);
                        }
                    }
                    else g.DrawImage(img, dest);
                }
            }
        }
    }

    /// <summary>تاب مرسوم بالكامل: pill شبه شفاف فوق تدرّج الهيدر.</summary>
    public class TabHeader : Control
    {
        public string Title = "تبويب جديد";
        public string Url = "";
        public Image Favicon;
        public bool Active;
        public bool Hover;
        public bool CloseHover;
        public bool StarHover;
        public bool Starred;
        public bool Secure = true;
        public Color GradTop = Color.FromArgb(10, 56, 41);
        public Color GradBottom = Color.FromArgb(18, 81, 58);

        public event Action<TabHeader> ActivateRequested;
        public event Action<TabHeader> CloseRequested;
        public event Action<TabHeader> StarRequested;

        public Rectangle UrlRect = Rectangle.Empty;
        Rectangle closeRect = Rectangle.Empty, starRect = Rectangle.Empty;

        static readonly Font TabFont = new Font("Segoe UI", 8.5f);
        static readonly Font TabFontBold = new Font("Segoe UI", 8.5f, FontStyle.Bold);
        static readonly Font UrlFont = new Font("Segoe UI", 9.5f);
        static readonly Font UrlFontBold = new Font("Segoe UI", 9.5f, FontStyle.Bold);

        public TabHeader()
        {
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer |
                     ControlStyles.UserPaint | ControlStyles.SupportsTransparentBackColor |
                     ControlStyles.ResizeRedraw, true);
            BackColor = Color.Transparent;
            Cursor = Cursors.Hand;
        }

        public void Relayout() { LayoutRects(); }

        void LayoutRects()
        {
            if (Active)
            {
                closeRect = new Rectangle(7, (Height - 22) / 2, 22, 22);
                starRect = new Rectangle(31, (Height - 22) / 2, 22, 22);
                int right = Width - 11 - 17;
                UrlRect = new Rectangle(57, 0, Math.Max(0, right - 8 - 57), Height);
            }
            else
            {
                closeRect = new Rectangle(5, (Height - 18) / 2, 18, 18);
                int right = Width - 10 - 14;
                UrlRect = new Rectangle(26, 0, Math.Max(0, right - 6 - 26), Height);
            }
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            try { PaintTabBackground(e); }
            catch (Exception ex) { Log.Exception("tab-bg", ex); try { using (var b = new SolidBrush(Color.FromArgb(18, 81, 58))) e.Graphics.FillRectangle(b, ClientRectangle); } catch { } }
        }

        void PaintTabBackground(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            int parentH = Parent != null ? Parent.Height : 60;
            if (parentH < 8) parentH = 60;
            if (Width <= 0 || Height <= 0) return;
            using (var br = new LinearGradientBrush(new Rectangle(0, -Top, Math.Max(Width, 1), parentH), GradTop, GradBottom, 90f))
                g.FillRectangle(br, ClientRectangle);

            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            int radius = Active ? 12 : 10;
            int alpha = Active ? 44 : 23;
            using (var path = Rounded.Path(r, radius))
            {
                using (var fill = new SolidBrush(Color.FromArgb(alpha, 255, 255, 255)))
                    g.FillPath(fill, path);
                using (var pen = new Pen(Color.FromArgb(Active ? 46 : 26, 255, 255, 255)))
                    g.DrawPath(pen, path);
            }
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            try { PaintTab(e); }
            catch (Exception ex) { Log.Exception("tab-paint", ex); }
        }

        void PaintTab(PaintEventArgs e)
        {
            LayoutRects();
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.TextRenderingHint = System.Drawing.Text.TextRenderingHint.ClearTypeGridFit;

            var fav = Favicon ?? Icons.Get("globe", Active ? 14 : 12);
            if (fav != null)
            {
                int sz = Active ? 17 : 14;
                var chip = new Rectangle(Width - (Active ? 11 : 10) - sz, (Height - sz) / 2, sz, sz);
                using (var path = Rounded.Path(chip, 4))
                using (var b = new SolidBrush(Color.FromArgb(242, 255, 255, 255)))
                    g.FillPath(b, path);
                g.DrawImage(fav, new Rectangle(chip.X + 2, chip.Y + 2, sz - 4, sz - 4));
            }

            if (Active)
            {
                DrawUrl(g);
                DrawLock(g);
                DrawStar(g);
                DrawClose(g, true);
            }
            else
            {
                var rect = new Rectangle(UrlRect.X, 0, UrlRect.Width, Height);
                TextRenderer.DrawText(g, Title ?? "", TabFont, rect, Color.FromArgb(196, 250, 247, 240),
                    TextFormatFlags.Right | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis |
                    TextFormatFlags.NoPadding | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix);
                if (Hover) DrawClose(g, false);
            }
        }

        void DrawUrl(Graphics g)
        {
            var url = Url ?? "";
            if (url.StartsWith("data:", StringComparison.OrdinalIgnoreCase) ||
                url.StartsWith("about:", StringComparison.OrdinalIgnoreCase)) url = "";
            var rect = UrlRect;
            if (rect.Width <= 4) return;
            if (string.IsNullOrEmpty(url))
            {
                TextRenderer.DrawText(g, "ابحث أو اكتب عنوان", UrlFont, rect, Color.FromArgb(140, 250, 247, 240),
                    TextFormatFlags.Right | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPadding | TextFormatFlags.SingleLine);
                return;
            }
            int cut = url.IndexOf('/', url.IndexOf("://") + 3 > 2 ? url.IndexOf("://") + 3 : 0);
            string domain = cut > 0 ? url.Substring(0, cut) : url;
            string rest = cut > 0 ? url.Substring(cut) : "";
            var flags = TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPadding |
                        TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix;
            int dw = TextRenderer.MeasureText(g, domain, UrlFontBold, new Size(int.MaxValue, rect.Height),
                TextFormatFlags.NoPadding | TextFormatFlags.SingleLine).Width;
            if (dw >= rect.Width)
            {
                TextRenderer.DrawText(g, domain, UrlFontBold, rect, Color.White,
                    flags | TextFormatFlags.EndEllipsis);
                return;
            }
            TextRenderer.DrawText(g, domain, UrlFontBold, new Rectangle(rect.X, rect.Y, dw + 2, rect.Height), Color.White, flags);
            if (rest.Length > 0)
            {
                var rr = new Rectangle(rect.X + dw, rect.Y, rect.Width - dw, rect.Height);
                TextRenderer.DrawText(g, rest, UrlFont, rr, Color.FromArgb(158, 250, 247, 240), flags | TextFormatFlags.EndEllipsis);
            }
        }

        void DrawLock(Graphics g)
        {
            var c = new PointF(UrlRect.X - 12, Height / 2f);
            using (var pen = new Pen(Color.FromArgb(210, 250, 247, 240), 1.4f) { StartCap = LineCap.Round, EndCap = LineCap.Round })
            {
                if (Secure)
                {
                    g.DrawRectangle(pen, c.X - 4f, c.Y - 0.5f, 8f, 6.5f);
                    g.DrawArc(pen, c.X - 3f, c.Y - 6f, 6f, 8f, 180, 180);
                }
                else
                {
                    g.DrawEllipse(pen, c.X - 4.5f, c.Y - 4.5f, 9f, 9f);
                    g.DrawArc(pen, c.X - 4.5f, c.Y - 4.5f, 9f, 9f, -60, 120);
                }
            }
        }

        void DrawStar(Graphics g)
        {
            var img = Icons.GetTinted(Starred ? "starfill" : "star", 15, Color.White, StarHover ? 1f : 0.62f);
            if (img != null) g.DrawImage(img, starRect.X + 3, starRect.Y + 3, 15, 15);
        }

        void DrawClose(Graphics g, bool activeStyle)
        {
            var r = closeRect;
            if (activeStyle && (CloseHover || true))
            {
                using (var path = Rounded.Path(r, 7))
                using (var b = new SolidBrush(Color.FromArgb(CloseHover ? 48 : 26, 255, 255, 255)))
                    g.FillPath(b, path);
            }
            var col = Color.FromArgb(CloseHover ? 255 : 200, 250, 247, 240);
            using (var pen = new Pen(col, 1.4f) { StartCap = LineCap.Round, EndCap = LineCap.Round })
            {
                float cx = r.X + r.Width / 2f, cy = r.Y + r.Height / 2f, s = 3.5f;
                g.DrawLine(pen, cx - s, cy - s, cx + s, cy + s);
                g.DrawLine(pen, cx + s, cy - s, cx - s, cy + s);
            }
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            bool ch = closeRect.Contains(e.Location);
            bool sh = Active && starRect.Contains(e.Location);
            if (ch != CloseHover || sh != StarHover)
            {
                CloseHover = ch; StarHover = sh;
                Invalidate();
            }
            Cursor = (ch || sh) ? Cursors.Hand : Cursors.Default;
            base.OnMouseMove(e);
        }

        protected override void OnMouseLeave(EventArgs e)
        {
            Hover = false; CloseHover = false; StarHover = false;
            Invalidate();
            base.OnMouseLeave(e);
        }

        protected override void OnMouseEnter(EventArgs e)
        {
            Hover = true; Invalidate();
            base.OnMouseEnter(e);
        }

        protected override void OnMouseUp(MouseEventArgs e)
        {
            if (e.Button == MouseButtons.Left)
            {
                if (closeRect.Contains(e.Location)) { var h = CloseRequested; if (h != null) h(this); return; }
                if (Active && starRect.Contains(e.Location)) { var h = StarRequested; if (h != null) h(this); return; }
                var a = ActivateRequested; if (a != null) a(this);
            }
            base.OnMouseUp(e);
        }
    }
}
