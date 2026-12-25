using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace ElgonadySetup.Ui
{
    /// <summary>زر إغلاق صغير للشريط العلوي.</summary>
    public class CloseButton : Control
    {
        bool _hover;

        public CloseButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw |
                     ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Theme.Bg;
            Cursor = Cursors.Hand;
            TabStop = false;
        }

        protected override void OnMouseEnter(EventArgs e) { _hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { _hover = false; Invalidate(); base.OnMouseLeave(e); }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            if (_hover)
            {
                using (var b = new SolidBrush(Color.FromArgb(238, 233, 222)))
                    g.FillEllipse(b, 0, 0, Width - 1, Height - 1);
            }
            using (var p = new Pen(Theme.Muted, 1.6f))
            {
                int pad = Width / 3;
                g.DrawLine(p, pad, pad, Width - pad - 1, Height - pad - 1);
                g.DrawLine(p, Width - pad - 1, pad, pad, Height - pad - 1);
            }
        }
    }
}
