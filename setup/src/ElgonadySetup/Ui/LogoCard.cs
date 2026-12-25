using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace ElgonadySetup.Ui
{
    /// <summary>بطاقة بيضا مدوّرة فيها أيقونة التطبيق.</summary>
    public class LogoCard : Control
    {
        public Image Icon;
        public int Radius = 16;

        public LogoCard()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                     ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            BackColor = Theme.Bg;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.InterpolationMode = InterpolationMode.HighQualityBicubic;
            g.PixelOffsetMode = PixelOffsetMode.HighQuality;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            using (var path = Draw.Round(r, Radius))
            {
                using (var b = new SolidBrush(Color.White)) g.FillPath(b, path);
                using (var p = new Pen(Color.FromArgb(240, 236, 226))) g.DrawPath(p, path);
            }
            // الأيقونة بتترسم على ٤٨ بكسل بالظبط في نص البطاقة (مش متمددة من ٣٢).
            const int iconSize = 48;
            var inner = new Rectangle((Width - iconSize) / 2, (Height - iconSize) / 2, iconSize, iconSize);
            if (Icon != null)
            {
                g.DrawImage(Icon, inner);
            }
        }
    }
}
