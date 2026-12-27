using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace AlgonadyBrowser
{
    class BrandColorTable : ProfessionalColorTable
    {
        static readonly Color Cream = BrandMenuRenderer.Cream;
        static readonly Color Hover = BrandMenuRenderer.Hover;
        static readonly Color Line = BrandMenuRenderer.Line;

        public override Color ToolStripDropDownBackground { get { return Cream; } }
        public override Color ImageMarginGradientBegin { get { return Cream; } }
        public override Color ImageMarginGradientMiddle { get { return Cream; } }
        public override Color ImageMarginGradientEnd { get { return Cream; } }
        public override Color MenuBorder { get { return Line; } }
        public override Color MenuItemBorder { get { return Hover; } }
        public override Color MenuItemSelected { get { return Hover; } }
        public override Color MenuItemSelectedGradientBegin { get { return Hover; } }
        public override Color MenuItemSelectedGradientEnd { get { return Hover; } }
        public override Color SeparatorDark { get { return Line; } }
        public override Color SeparatorLight { get { return Cream; } }
    }

    /// <summary>بيانات إضافية لكل عنصر قائمة: الاختصار الحقيقي وهل هو إجراء خطر.</summary>
    class MenuMeta
    {
        public string Shortcut;
        public bool Danger;
    }

    class BrandMenuRenderer : ToolStripProfessionalRenderer
    {
        public static readonly Color Cream = Color.FromArgb(250, 247, 240);
        public static readonly Color Line = Color.FromArgb(237, 230, 214);
        public static readonly Color Hover = Color.FromArgb(220, 240, 228);
        public static readonly Color HoverDanger = Color.FromArgb(248, 229, 225);
        public static readonly Color Text = Color.FromArgb(18, 38, 31);
        public static readonly Color Muted = Color.FromArgb(150, 160, 153);
        public static readonly Color IconGray = Color.FromArgb(107, 122, 115);
        public static readonly Color Danger = Color.FromArgb(176, 58, 46);

        static readonly Font ShortFont = new Font("Segoe UI", 7.5f);

        public const int IconCol = 24, ShortCol = 64, PadX = 10;

        public BrandMenuRenderer() : base(new BrandColorTable()) { RoundedEdges = false; }

        protected override void OnRenderToolStripBackground(ToolStripRenderEventArgs e)
        {
            try { OnRenderToolStripBackgroundCore(e); }
            catch (Exception ex) { Log.Exception("menu-render:OnRenderToolStripBackground", ex); try { base.OnRenderToolStripBackground(e); } catch { } }
        }

        void OnRenderToolStripBackgroundCore(ToolStripRenderEventArgs e)
        {
            using (var b = new SolidBrush(Cream)) e.Graphics.FillRectangle(b, e.AffectedBounds);
        }

        protected override void OnRenderToolStripBorder(ToolStripRenderEventArgs e)
        {
            try { OnRenderToolStripBorderCore(e); }
            catch (Exception ex) { Log.Exception("menu-render:OnRenderToolStripBorder", ex); try { base.OnRenderToolStripBorder(e); } catch { } }
        }

        void OnRenderToolStripBorderCore(ToolStripRenderEventArgs e)
        {
            using (var p = new Pen(Line))
                e.Graphics.DrawRectangle(p, 0, 0, e.ToolStrip.Width - 1, e.ToolStrip.Height - 1);
        }

        protected override void OnRenderImageMargin(ToolStripRenderEventArgs e)
        {
            try { OnRenderImageMarginCore(e); }
            catch (Exception ex) { Log.Exception("menu-render:OnRenderImageMargin", ex); try { base.OnRenderImageMargin(e); } catch { } }
        }

        void OnRenderImageMarginCore(ToolStripRenderEventArgs e)
        {
            using (var b = new SolidBrush(Cream)) e.Graphics.FillRectangle(b, e.AffectedBounds);
        }

        protected override void OnRenderMenuItemBackground(ToolStripItemRenderEventArgs e)
        {
            try { OnRenderMenuItemBackgroundCore(e); }
            catch (Exception ex) { Log.Exception("menu-render:OnRenderMenuItemBackground", ex); try { base.OnRenderMenuItemBackground(e); } catch { } }
        }

        void OnRenderMenuItemBackgroundCore(ToolStripItemRenderEventArgs e)
        {
            var it = e.Item;
            if (!it.Selected || !it.Enabled) return;
            var meta = it.Tag as MenuMeta;
            bool danger = meta != null && meta.Danger;
            var r = new Rectangle(4, it.Bounds.Top + 2, Math.Max(0, it.Width - 8), Math.Max(0, it.Height - 4));
            if (r.Width <= 0 || r.Height <= 0) return;
            e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
            using (var path = Rounded.Path(r, 6))
            using (var b = new SolidBrush(danger ? HoverDanger : Hover))
                e.Graphics.FillPath(b, path);
        }

        protected override void OnRenderItemText(ToolStripItemTextRenderEventArgs e)
        {
            try { OnRenderItemTextCore(e); }
            catch (Exception ex) { Log.Exception("menu-render:OnRenderItemText", ex); try { base.OnRenderItemText(e); } catch { } }
        }

        void OnRenderItemTextCore(ToolStripItemTextRenderEventArgs e)
        {
            var g = e.Graphics;
            var meta = e.Item.Tag as MenuMeta;
            bool danger = meta != null && meta.Danger;
            var color = !e.Item.Enabled ? Color.FromArgb(176, 184, 178)
                      : danger ? (e.Item.Selected ? Danger : Color.FromArgb(93, 107, 100))
                      : Text;

            int w = e.Item.Width, h = e.Item.Height;
            int textLeft = PadX + ShortCol + 8;
            var textRect = new Rectangle(textLeft, 0, Math.Max(0, w - IconCol - PadX - 8 - textLeft), h);
            if (textRect.Width > 0)
            {
                TextRenderer.DrawText(g, e.Item.Text, e.Item.Font, textRect, color,
                    TextFormatFlags.Right | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis |
                    TextFormatFlags.NoPadding | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix);
            }

            if (meta != null && !string.IsNullOrEmpty(meta.Shortcut))
            {
                var sr = new Rectangle(PadX, 0, ShortCol, h);
                TextRenderer.DrawText(g, "\u200E" + meta.Shortcut, ShortFont, sr, Muted,
                    TextFormatFlags.Right | TextFormatFlags.VerticalCenter |
                    TextFormatFlags.NoPadding | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix);
            }
        }

        protected override void OnRenderItemImage(ToolStripItemImageRenderEventArgs e)
        {
            try { OnRenderItemImageCore(e); }
            catch (Exception ex) { Log.Exception("menu-render:OnRenderItemImage", ex); try { base.OnRenderItemImage(e); } catch { } }
        }

        void OnRenderItemImageCore(ToolStripItemImageRenderEventArgs e)
        {
            var img = e.Image;
            if (img == null) return;
            int sz = 18;
            var r = new Rectangle(e.Item.Width - PadX - sz + 2, (e.Item.Height - sz) / 2, sz, sz);
            e.Graphics.DrawImage(img, r);
        }

        protected override void OnRenderSeparator(ToolStripSeparatorRenderEventArgs e)
        {
            try { OnRenderSeparatorCore(e); }
            catch (Exception ex) { Log.Exception("menu-render:OnRenderSeparator", ex); try { base.OnRenderSeparator(e); } catch { } }
        }

        void OnRenderSeparatorCore(ToolStripSeparatorRenderEventArgs e)
        {
            int y = e.Item.Height / 2;
            using (var p = new Pen(Line))
                e.Graphics.DrawLine(p, 12, y, e.ToolStrip.Width - 12, y);
        }
    }

    static class BrandMenu
    {
        public const int W = 280, H = 28, Inner = W - 16;

        // 0.9.9 نسخة تشخيصية: قوايم افتراضية بالكامل.
        // مفيش renderer، مفيش رسم مخصص، مفيش Region، مفيش DropShadow،
        // مفيش حساب إحداثيات يدوي، ومفيش Dispose يدوي للقايمة.
        public static ContextMenuStrip Create()
        {
            Log.Step("menu:create");
            var m = new ContextMenuStrip
            {
                RightToLeft = RightToLeft.Yes,
                Font = new Font("Segoe UI", 9f),
                AutoClose = true,
                DropShadowEnabled = true
            };
            m.Closed += (s, e) => { LastClosed = DateTime.Now; Log.Step("menu:closed"); };
            return m;
        }

        /// <summary>
        /// قايمة واحدة دائمة لكل موضع: بتتفضّى وتتعاد تعبئتها في كل فتحة.
        /// بنفصل الصور قبل الحذف عشان كاش الأيقونات المشترك مايتعملهوش Dispose.
        /// </summary>
        public static ContextMenuStrip Reset(ref ContextMenuStrip slot)
        {
            if (slot == null || slot.IsDisposed)
            {
                slot = Create();
                return slot;
            }
            try
            {
                foreach (ToolStripItem it in slot.Items)
                {
                    try { it.Image = null; } catch { }
                    try { it.Dispose(); } catch { }
                }
                slot.Items.Clear();
            }
            catch (Exception ex)
            {
                Log.Exception("menu-reset", ex);
                try { slot.Dispose(); } catch { }
                slot = Create();
            }
            return slot;
        }

        public static ToolStripMenuItem Item(string text, string icon, Action action,
            string shortcut = null, bool danger = false)
        {
            var it = new ToolStripMenuItem(text);
            try
            {
                if (!string.IsNullOrEmpty(icon)) it.Image = Icons.Get(icon, 16);
                if (!string.IsNullOrEmpty(shortcut)) it.ShortcutKeyDisplayString = shortcut;
            }
            catch (Exception ex) { Log.Exception("menu-item", ex); }

            if (action != null)
            {
                it.Click += (s, e) =>
                {
                    var owner = it.Owner as ToolStripDropDown;
                    try { action(); }
                    catch (Exception ex) { Log.Exception("menu-click", ex); }
                    finally { CloseAfterClick(owner); }
                };
            }
            return it;
        }

        /// <summary>
        /// القايمة بقت instance دائم، فلازم نقفلها بنفسنا بعد تنفيذ الأمر.
        /// الإغلاق بيأجل للدورة التالية من رسايل الواجهة عشان ميتعارضش مع الـClick نفسه.
        /// </summary>
        static void CloseAfterClick(ToolStripDropDown menu)
        {
            if (menu == null) return;
            try
            {
                if (menu.IsHandleCreated)
                {
                    menu.BeginInvoke(new Action(() =>
                    {
                        try { if (menu.Visible) menu.Close(ToolStripDropDownCloseReason.ItemClicked); }
                        catch (Exception ex) { Log.Exception("menu-close", ex); }
                    }));
                    return;
                }
                if (menu.Visible) menu.Close(ToolStripDropDownCloseReason.ItemClicked);
            }
            catch (Exception ex) { Log.Exception("menu-close", ex); }
        }

        public static void Sep(ContextMenuStrip m)
        {
            try { m.Items.Add(new ToolStripSeparator()); } catch { }
        }

        public static DateTime LastClosed = DateTime.MinValue;

        /// <summary>فتح/قفل: نفس الزرار يفتح ويقفل. بيرجع true لو القايمة اتفتحت.</summary>
        public static bool Toggle(ContextMenuStrip m, Control anchor)
        {
            if (m != null && m.Visible)
            {
                try { m.Close(); } catch (Exception ex) { Log.Exception("menu-toggle-close", ex); }
                return false;
            }
            // لو القايمة لسه اتقفلت دلوقتي بسبب نفس الضغطة، منعملهاش فتح تاني
            if ((DateTime.Now - LastClosed).TotalMilliseconds < 250) return false;
            Show(m, anchor);
            return true;
        }

        public static void Show(ContextMenuStrip m, Control anchor)
        {
            if (m == null || anchor == null) return;
            try { m.Show(anchor, new Point(0, anchor.Height)); }
            catch (Exception ex) { Log.Exception("menu-show", ex); }
        }

        public static void ShowAt(ContextMenuStrip m, Point screenPoint, Control reference)
        {
            if (m == null) return;
            try { m.Show(screenPoint); }
            catch (Exception ex) { Log.Exception("menu-show-at", ex); }
        }
    }
}
