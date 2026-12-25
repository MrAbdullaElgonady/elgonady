using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace ElgonadySetup.Ui
{
    /// <summary>زر بحواف مدوّرة، مرسوم بالكامل.</summary>
    public class RoundButton : Control
    {
        public int Radius = 10;
        public Color Fill = Theme.Secondary;
        public Color FillHover = Theme.SecondaryHover;
        public Color FillDown = Theme.SecondaryHover;
        public Color BorderColor = Color.Empty;
        public Color TextColor = Theme.Ink;
        public float FontSize = 11f;
        bool _hover, _down;

        public RoundButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw |
                     ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Theme.Bg;
            Cursor = Cursors.Hand;
            Font = Theme.Font(FontSize, FontStyle.Bold);
            TabStop = true;
        }

        public void MakePrimary()
        {
            Fill = Theme.Primary; FillHover = Theme.PrimaryHover; FillDown = Theme.PrimaryDown;
            BorderColor = Color.Empty; TextColor = Color.White;
        }

        public void MakeSecondary()
        {
            Fill = Theme.Secondary; FillHover = Theme.SecondaryHover; FillDown = Theme.SecondaryHover;
            BorderColor = Theme.Line; TextColor = Theme.Ink;
        }

        protected override void OnMouseEnter(EventArgs e) { _hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { _hover = false; _down = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { if (e.Button == MouseButtons.Left) { _down = true; Invalidate(); } base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { _down = false; Invalidate(); base.OnMouseUp(e); }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            if (r.Width <= 0 || r.Height <= 0) return;

            Color fill = !Enabled ? Color.FromArgb(238, 234, 224) : (_down ? FillDown : (_hover ? FillHover : Fill));
            using (var path = Draw.Round(r, Radius))
            {
                using (var b = new SolidBrush(fill)) g.FillPath(b, path);
                if (BorderColor != Color.Empty)
                {
                    using (var p = new Pen(BorderColor)) g.DrawPath(p, path);
                }
            }

            var color = Enabled ? TextColor : Theme.Muted;
            TextRenderer.DrawText(g, Text, Font, r, color,
                TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter |
                TextFormatFlags.SingleLine | TextFormatFlags.NoPadding | TextFormatFlags.RightToLeft);
        }
    }
}
